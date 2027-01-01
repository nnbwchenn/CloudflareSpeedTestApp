package com.cfst.mobile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fetches Cloudflare's published IP ranges from the official, unauthenticated
 * API (https://api.cloudflare.com/client/v4/ips) so the sampling list stays
 * current instead of relying only on the bundled snapshot.
 *
 * Pure JVM (no Android / org.json) so parsing and fallback are unit-testable.
 */
public final class IpListUpdater {
    public static final String API_URL = "https://api.cloudflare.com/client/v4/ips";
    static final int CONNECT_TIMEOUT_MS = 5000;
    static final int READ_TIMEOUT_MS = 8000;
    private static final int MAX_BODY_BYTES = 256 * 1024;

    public enum Source { ONLINE, CACHE, BUNDLED }

    public static final class IpList {
        public final List<String> cidrs;      // validated, de-duplicated (v4 then v6)
        public final Source source;
        public final long fetchedAtMs;        // 0 for bundled
        public IpList(List<String> cidrs, Source source, long fetchedAtMs) {
            this.cidrs = cidrs;
            this.source = source;
            this.fetchedAtMs = fetchedAtMs;
        }
        public int ipv4Count() {
            int n = 0;
            for (String c : cidrs) if (c.indexOf(':') < 0) n++;
            return n;
        }
        public int ipv6Count() { return cidrs.size() - ipv4Count(); }
    }

    /** Network fetch; throws on HTTP error, timeout, or unusable payload. */
    public IpList fetchOnline() throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(API_URL).openConnection();
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("User-Agent", "CloudflareSpeedTestApp");
        try {
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("Cloudflare IP API HTTP " + code);
            }
            String body = readBody(conn.getInputStream());
            List<String> cidrs = parseApiResponse(body);
            if (cidrs.isEmpty()) throw new IOException("Cloudflare IP API returned no valid CIDRs");
            return new IpList(cidrs, Source.ONLINE, System.currentTimeMillis());
        } finally {
            conn.disconnect();
        }
    }

    private static String readBody(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[4096];
            int n;
            while ((n = br.read(buf)) > 0) {
                sb.append(buf, 0, n);
                if (sb.length() > MAX_BODY_BYTES) throw new IOException("IP API response too large");
            }
        }
        return sb.toString();
    }

    /**
     * Extract ipv4_cidrs + ipv6_cidrs from the API JSON, keeping only strictly
     * valid CIDRs, de-duplicated in first-seen order. Returns empty when the
     * payload is not a success response or holds nothing usable.
     */
    public static List<String> parseApiResponse(String json) {
        List<String> out = new ArrayList<>();
        if (json == null) return out;
        if (!Pattern.compile("\"success\"\\s*:\\s*true").matcher(json).find()) return out;
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        for (String key : new String[]{"ipv4_cidrs", "ipv6_cidrs"}) {
            Matcher arr = Pattern.compile("\"" + key + "\"\\s*:\\s*\\[(.*?)]", Pattern.DOTALL).matcher(json);
            if (!arr.find()) continue;
            Matcher str = Pattern.compile("\"([^\"]+)\"").matcher(arr.group(1));
            while (str.find()) {
                String cidr = str.group(1).trim();
                if (isValidCidr(cidr) && seen.add(cidr)) out.add(cidr);
            }
        }
        // Require at least one IPv4 range: that is what the sampler tests.
        boolean hasV4 = false;
        for (String c : out) if (c.indexOf(':') < 0) { hasV4 = true; break; }
        return hasV4 ? out : new ArrayList<>();
    }

    /** Strict CIDR check: no hostnames, octets 0-255, sane prefix length. */
    public static boolean isValidCidr(String cidr) {
        if (cidr == null) return false;
        int slash = cidr.lastIndexOf('/');
        if (slash <= 0 || slash == cidr.length() - 1) return false;
        String addr = cidr.substring(0, slash);
        int prefix;
        try {
            prefix = Integer.parseInt(cidr.substring(slash + 1));
        } catch (NumberFormatException e) {
            return false;
        }
        if (addr.indexOf(':') >= 0) {
            if (prefix < 0 || prefix > 128) return false;
            // Only hex digits, colons and dots: never let InetAddress do DNS.
            if (!addr.matches("[0-9a-fA-F:.]+")) return false;
            try {
                return InetAddress.getByName(addr).getAddress().length == 16;
            } catch (Exception e) {
                return false;
            }
        }
        if (prefix < 0 || prefix > 32) return false;
        String[] parts = addr.split("\\.", -1);
        if (parts.length != 4) return false;
        for (String p : parts) {
            if (p.isEmpty() || p.length() > 3) return false;
            for (int i = 0; i < p.length(); i++) if (!Character.isDigit(p.charAt(i))) return false;
            if (Integer.parseInt(p) > 255) return false;
        }
        return true;
    }

    /** Validate + de-duplicate a cached list; empty when nothing usable. */
    public static List<String> sanitize(List<String> raw) {
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        if (raw != null) {
            for (String c : raw) {
                if (c != null && isValidCidr(c.trim())) seen.add(c.trim());
            }
        }
        List<String> out = new ArrayList<>(seen);
        for (String c : out) if (c.indexOf(':') < 0) return out;
        return new ArrayList<>();
    }

    /**
     * Fallback chain: online result wins, then cache, then bundled snapshot.
     * Any argument may be null/empty.
     */
    public static IpList choose(IpList online, IpList cache, List<String> bundled) {
        if (online != null && !online.cidrs.isEmpty()) return online;
        if (cache != null && !cache.cidrs.isEmpty()) return cache;
        return new IpList(bundled == null ? new ArrayList<>() : new ArrayList<>(bundled),
                Source.BUNDLED, 0L);
    }
}
