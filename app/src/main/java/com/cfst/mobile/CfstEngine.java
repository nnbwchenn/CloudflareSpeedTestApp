package com.cfst.mobile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * CFST pipeline: sample IPs → TCPing/HTTPing → filter → download top-N → sort by speed.
 */
public final class CfstEngine {
    public interface Listener {
        void onPhase(String phase, int done, int total, int usable);
        void onPing(SpeedResult row);
        void onDownload(SpeedResult row);
        void onDone(List<SpeedResult> ranked, SpeedResult best);
        void onError(String message);
    }

    private static final Pattern IATA = Pattern.compile("[A-Z]{3}");
    private static final Pattern CC = Pattern.compile("[A-Z]{2}");
    private static final Pattern GCORE = Pattern.compile("^[a-z]{2}");
    private static final String UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_12_6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/98.0.4758.80 Safari/537.36";

    private final CfstConfig cfg;
    private volatile boolean cancelled;
    /** Last download failure reason, for UI display. */
    public volatile String lastDownloadError = "";

    public CfstEngine(CfstConfig cfg) {
        this.cfg = cfg;
    }

    public void cancel() { cancelled = true; }

    public List<String> sampleIps(List<String> cidrLines) {
        List<String> lines = new ArrayList<>(cidrLines);
        if (cfg.extraCidrs != null && !cfg.extraCidrs.trim().isEmpty()) {
            Collections.addAll(lines, cfg.extraCidrs.split("[,\\n]"));
        }
        List<String> ips = new IpSampler(cfg.testAll).load(lines);
        if (cfg.ipv4Only) ips.removeIf(s -> s.contains(":"));
        if (cfg.maxIps > 0 && ips.size() > cfg.maxIps) {
            Collections.shuffle(ips);
            ips = new ArrayList<>(ips.subList(0, cfg.maxIps));
        }
        return ips;
    }

    public static List<String> readCidrs(InputStream in) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) lines.add(line);
        }
        return lines;
    }

    public void run(List<String> cidrLines, Listener listener) {
        cancelled = false;
        try {
            List<String> ips = sampleIps(cidrLines);
            listener.onPhase("采样完成，共 " + ips.size() + " 个 IP", 0, ips.size(), 0);
            List<SpeedResult> pinged = pingAll(ips, listener);
            pinged = filterDelay(pinged, cfg.minDelayMs, cfg.maxDelayMs);
            pinged = filterLoss(pinged, cfg.maxLossRate);
            List<SpeedResult> ranked;
            if (cfg.disableDownload) {
                ranked = new ArrayList<>(pinged);
            } else {
                ranked = downloadTop(pinged, listener);
            }
            if (!cfg.disableDownload) {
                ranked.sort(Comparator.comparingDouble((SpeedResult r) -> r.downloadBps).reversed());
            }
            SpeedResult best = ranked.isEmpty() ? null : ranked.get(0);
            listener.onDone(ranked, best);
        } catch (Exception e) {
            listener.onError(e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    List<SpeedResult> pingAll(List<String> ips, Listener listener) throws InterruptedException {
        List<SpeedResult> out = Collections.synchronizedList(new ArrayList<>());
        int n = Math.max(1, Math.min(cfg.routines, 1000));
        ExecutorService pool = Executors.newFixedThreadPool(n);
        AtomicInteger done = new AtomicInteger();
        AtomicInteger usable = new AtomicInteger();
        int total = ips.size();
        for (String ip : ips) {
            pool.execute(() -> {
                if (cancelled) return;
                SpeedResult row = cfg.httping ? httping(ip) : tcping(ip);
                int d = done.incrementAndGet();
                if (row != null) {
                    usable.incrementAndGet();
                    out.add(row);
                    listener.onPing(row);
                }
                listener.onPhase(cfg.httping ? "HTTPing" : "TCPing", d, total, usable.get());
            });
        }
        pool.shutdown();
        while (!pool.awaitTermination(200, TimeUnit.MILLISECONDS)) {
            if (cancelled) {
                pool.shutdownNow();
                break;
            }
        }
        List<SpeedResult> copy = new ArrayList<>(out);
        copy.sort(PING_ORDER);
        return copy;
    }

    static final Comparator<SpeedResult> PING_ORDER = (a, b) -> {
        int c = Float.compare(a.lossRate(), b.lossRate());
        if (c != 0) return c;
        return Long.compare(a.delayMs, b.delayMs);
    };

    static List<SpeedResult> filterDelay(List<SpeedResult> src, int minMs, int maxMs) {
        if (maxMs > 9999 || minMs < 0) return src;
        if (maxMs == 9999 && minMs == 0) return src;
        List<SpeedResult> out = new ArrayList<>();
        for (SpeedResult v : src) {
            if (v.delayMs > maxMs) break;
            if (v.delayMs < minMs) continue;
            out.add(v);
        }
        return out;
    }

    static List<SpeedResult> filterLoss(List<SpeedResult> src, float maxLoss) {
        if (maxLoss >= 1f) return src;
        List<SpeedResult> out = new ArrayList<>();
        for (SpeedResult v : src) {
            if (v.lossRate() > maxLoss) break;
            out.add(v);
        }
        return out;
    }

    List<SpeedResult> downloadTop(List<SpeedResult> pinged, Listener listener) {
        if (pinged.isEmpty()) return pinged;
        int want = Math.max(1, cfg.downloadCount);
        int queue = (pinged.size() < want || cfg.minSpeedMBps > 0) ? pinged.size() : want;
        if (queue < want) want = queue;
        List<SpeedResult> passed = new ArrayList<>();
        listener.onPhase("下载测速", 0, want, pinged.size());
        for (int i = 0; i < queue && !cancelled; i++) {
            SpeedResult row = pinged.get(i);
            DownloadSample sample = download(row.ip);
            row.downloadBps = sample.bps;
            if (row.colo.isEmpty()) row.colo = sample.colo;
            listener.onDownload(row);
            if (row.downloadBps >= cfg.minSpeedMBps * 1024 * 1024) {
                passed.add(row);
                listener.onPhase("下载测速", passed.size(), want, pinged.size());
                if (passed.size() == want) break;
            }
        }
        if (cfg.minSpeedMBps == 0) return new ArrayList<>(pinged);
        return passed;
    }

    SpeedResult tcping(String ip) {
        int recv = 0;
        long total = 0;
        for (int i = 0; i < cfg.pingTimes && !cancelled; i++) {
            long d = tcpOnce(ip);
            if (d < 0) {
                if (i == 0) return null; // first miss → dead, skip remaining pings
                continue;
            }
            recv++;
            total += d;
        }
        if (recv == 0) return null;
        return new SpeedResult(ip, cfg.pingTimes, recv, total / recv, "");
    }

    long tcpOnce(String ip) {
        long t0 = System.nanoTime();
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(ip, cfg.port), 1000);
            return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0);
        } catch (IOException e) {
            return -1;
        }
    }

    SpeedResult httping(String ip) {
        String colo = "";
        HttpURLConnection first = null;
        try {
            first = open(ip, "HEAD", 2000, false);
            int code = first.getResponseCode();
            if (!okHttpCode(code)) return null;
            colo = headerColo(first);
            if (cfg.cfcolo != null && !cfg.cfcolo.trim().isEmpty()) {
                colo = matchColo(colo);
                if (colo.isEmpty()) return null;
            }
            drain(first);
        } catch (Exception e) {
            return null;
        } finally {
            if (first != null) first.disconnect();
        }
        int ok = 0;
        long delay = 0;
        for (int i = 0; i < cfg.pingTimes && !cancelled; i++) {
            HttpURLConnection c = null;
            try {
                long t0 = System.nanoTime();
                c = open(ip, "HEAD", 2000, false);
                if (i == cfg.pingTimes - 1) c.setRequestProperty("Connection", "close");
                c.getResponseCode();
                drain(c);
                ok++;
                delay += TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0);
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.disconnect();
            }
        }
        if (ok == 0) return null;
        return new SpeedResult(ip, cfg.pingTimes, ok, delay / ok, colo);
    }

    private boolean okHttpCode(int code) {
        if (cfg.httpingCode < 100 || cfg.httpingCode > 599) {
            return code == 200 || code == 301 || code == 302;
        }
        return code == cfg.httpingCode;
    }

    private String matchColo(String colo) {
        if (colo == null || colo.isEmpty()) return "";
        Set<String> want = new HashSet<>();
        for (String p : cfg.cfcolo.toUpperCase(Locale.US).split(",")) {
            if (!p.trim().isEmpty()) want.add(p.trim());
        }
        return want.contains(colo.toUpperCase(Locale.US)) ? colo : "";
    }

    static String headerColo(HttpURLConnection c) {
        String server = header(c, "server");
        if (server != null) {
            if ("cloudflare".equalsIgnoreCase(server)) {
                String ray = header(c, "cf-ray");
                if (ray != null) return first(IATA, ray);
            }
            if ("CDN77-Turbo".equalsIgnoreCase(server)) {
                String pop = header(c, "x-77-pop");
                if (pop != null) return first(CC, pop);
            }
            if (server.contains("BunnyCDN-")) {
                return first(CC, server.substring("BunnyCDN-".length()));
            }
        }
        String amz = header(c, "x-amz-cf-pop");
        if (amz != null && !amz.isEmpty()) return first(IATA, amz);
        String served = header(c, "x-served-by");
        if (served != null && !served.isEmpty()) {
            Matcher m = IATA.matcher(served);
            String last = "";
            while (m.find()) last = m.group();
            if (!last.isEmpty()) return last;
        }
        String g = header(c, "x-id-fe");
        if (g != null && !g.isEmpty()) {
            Matcher m = GCORE.matcher(g);
            if (m.find()) return m.group().toUpperCase(Locale.US);
        }
        return "";
    }

    private static String header(HttpURLConnection c, String name) {
        String v = c.getHeaderField(name);
        return v == null ? c.getHeaderField(capitalize(name)) : v;
    }

    private static String capitalize(String n) {
        String[] p = n.split("-");
        StringBuilder sb = new StringBuilder();
        for (String s : p) {
            if (sb.length() > 0) sb.append('-');
            if (!s.isEmpty()) sb.append(Character.toUpperCase(s.charAt(0))).append(s.substring(1));
        }
        return sb.toString();
    }

    private static String first(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group() : "";
    }

    DownloadSample download(String ip) {
        HttpURLConnection conn = null;
        try {
            conn = open(ip, "GET", cfg.downloadSeconds * 1000 + 2000, true);
            if (conn.getResponseCode() != 200) return DownloadSample.zero();
            String colo = headerColo(conn);
            long timeoutNs = TimeUnit.SECONDS.toNanos(cfg.downloadSeconds);
            long start = System.nanoTime();
            long end = start + timeoutNs;
            long slice = timeoutNs / 100;
            int timeCounter = 1;
            long next = start + slice * timeCounter;
            long contentRead = 0;
            long lastContentRead = 0;
            SimpleEwma e = new SimpleEwma();
            byte[] buf = new byte[1024];
            InputStream in = conn.getInputStream();
            long contentLength = conn.getContentLengthLong();
            boolean endedEarly = false; // 文件在超时前就下完了（或大小未知下完）
            while (contentLength != contentRead) {
                long now = System.nanoTime();
                if (now > next) {
                    timeCounter++;
                    next = start + slice * timeCounter;
                    e.add(contentRead - lastContentRead);
                    lastContentRead = contentRead;
                }
                if (now > end) break;
                int n;
                try {
                    n = in.read(buf);
                } catch (IOException ex) {
                    break;
                }
                if (n < 0) {
                    if (contentLength == -1) endedEarly = true;
                    else endedEarly = true;
                    break;
                }
                contentRead += n;
            }
            if (contentLength >= 0 && contentRead >= contentLength && contentLength > 0) endedEarly = true;
            double seconds = cfg.downloadSeconds;
            double bps;
            double elapsed = (System.nanoTime() - start) / 1e9;
            if (endedEarly && elapsed > 0.2 && contentRead > 0) {
                // 提前下完：EWMA 按 10s 换算会失真，直接用平均速度
                bps = contentRead / elapsed;
            } else {
                bps = e.value() / (seconds / 120d);
                if (bps <= 0 && contentRead > 0 && elapsed > 0) bps = contentRead / elapsed;
            }
            return new DownloadSample(bps, colo);
        } catch (Exception e) {
            StringBuilder sb = new StringBuilder(e.toString());
            StackTraceElement[] st = e.getStackTrace();
            if (st.length > 0) sb.append(" @ ").append(st[0]);
            Throwable cause = e.getCause();
            if (cause != null) sb.append(" <- ").append(cause);
            lastDownloadError = ip + ": " + sb;
            return DownloadSample.zero();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private HttpURLConnection open(String ip, String method, int timeoutMs, boolean follow) throws Exception {
        URL url = new URL(cfg.url);
        String host = url.getHost();
        boolean httpsUrl = "https".equalsIgnoreCase(url.getProtocol());
        URL target = httpsUrl ? url : rewriteHttp(url, ip);
        HttpURLConnection conn = (HttpURLConnection) target.openConnection();
        conn.setConnectTimeout(timeoutMs);
        conn.setReadTimeout(timeoutMs);
        conn.setInstanceFollowRedirects(follow);
        conn.setRequestMethod(method);
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Host", host);
        if (conn instanceof HttpsURLConnection https) {
            https.setSSLSocketFactory(new PinnedFactory(ip, host, cfg.port, timeoutMs));
            https.setHostnameVerifier(forHost(host));
        }
        return conn;
    }

    /** Plain HTTP has no DialContext hook — point the URL at the candidate IP, keep Host. */
    private URL rewriteHttp(URL url, String ip) throws Exception {
        String file = url.getFile();
        if (file == null || file.isEmpty()) file = "/";
        String host = ip.indexOf(':') >= 0 ? "[" + ip + "]" : ip;
        return new URL("http://" + host + ":" + cfg.port + file);
    }

    private static HostnameVerifier forHost(String host) {
        return (h, session) -> host.equalsIgnoreCase(h) || host.equalsIgnoreCase(session.getPeerHost());
    }

    private static void drain(HttpURLConnection c) {
        try {
            InputStream in = c.getInputStream();
            if (in != null) discard(in);
        } catch (Exception ignored) {
            try {
                InputStream err = c.getErrorStream();
                if (err != null) discard(err);
            } catch (Exception ignored2) { }
        }
    }

    private static void discard(InputStream in) throws IOException {
        byte[] buf = new byte[1024];
        while (in.read(buf) >= 0) { /* drop */ }
        in.close();
    }

    static final class DownloadSample {
        final double bps;
        final String colo;
        DownloadSample(double bps, String colo) {
            this.bps = bps;
            this.colo = colo == null ? "" : colo;
        }
        static DownloadSample zero() { return new DownloadSample(0, ""); }
    }

    /** TLS handshake to Host SNI, TCP to the candidate IP:port — same as CFST DialContext. */
    static final class PinnedFactory extends SSLSocketFactory {
        private final String ip;
        private final int port;
        private final int timeoutMs;
        private final SSLSocketFactory delegate;

        private final String sniHost;

        PinnedFactory(String ip, String sniHost, int port, int timeoutMs) throws Exception {
            this.ip = ip;
            this.sniHost = sniHost;
            this.port = port;
            this.timeoutMs = timeoutMs;
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, null, new SecureRandom());
            this.delegate = ctx.getSocketFactory();
        }

        private Socket connectRaw() throws IOException {
            Socket raw = new Socket();
            raw.connect(new InetSocketAddress(InetAddress.getByName(ip), port), timeoutMs);
            return raw;
        }

        @Override public String[] getDefaultCipherSuites() { return delegate.getDefaultCipherSuites(); }
        @Override public String[] getSupportedCipherSuites() { return delegate.getSupportedCipherSuites(); }

        @Override public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
            Socket raw = connectRaw();
            if (autoClose) try { s.close(); } catch (Exception ignored) { }
            SSLSocket ssl = (SSLSocket) delegate.createSocket(raw, sniHost, this.port, true);
            ssl.setEnabledProtocols(ssl.getSupportedProtocols());
            return ssl;
        }

        @Override public Socket createSocket(String host, int port) throws IOException {
            return createSocket(new Socket(), host, port, false);
        }

        @Override public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
            return createSocket(host, port);
        }

        @Override public Socket createSocket(InetAddress host, int port) throws IOException {
            return createSocket(host.getHostAddress(), port);
        }

        @Override public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
            return createSocket(address, port);
        }
    }
}
