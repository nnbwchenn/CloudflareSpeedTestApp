package com.cfst.mobile;

/** CFST flags, phone-safe defaults. Desktop uses n=200; phones choke on that. */
public final class CfstConfig {
    public int routines = 32;          // -n  (desktop 200, max 1000)
    public int pingTimes = 4;          // -t
    public int downloadCount = 10;     // -dn
    public int downloadSeconds = 10;   // -dt
    public int port = 443;             // -tp
    public String url = "https://speed.cloudflare.com/__down?bytes=50000000"; // ponytail: __down 对 bytes>50M 返 403，实测阈值在 50M~100M 之间
    public boolean httping = false;
    public int httpingCode = 0;        // 0 → 200/301/302
    public String cfcolo = "";
    public int maxDelayMs = 9999;      // -tl
    public int minDelayMs = 0;         // -tll
    public float maxLossRate = 1f;     // -tlr
    public double minSpeedMBps = 0;    // -sl
    public boolean disableDownload = false;
    public boolean testAll = false;    // -allip
    public String extraCidrs = "";     // extra -ip lines, comma/newline
    public boolean ipv4Only = true;
    public int maxIps = 200;           // 0 = all ~5955; phone default 200

    public CfstConfig copy() {
        CfstConfig c = new CfstConfig();
        c.routines = routines;
        c.pingTimes = pingTimes;
        c.downloadCount = downloadCount;
        c.downloadSeconds = downloadSeconds;
        c.port = port;
        c.url = url;
        c.httping = httping;
        c.httpingCode = httpingCode;
        c.cfcolo = cfcolo;
        c.maxDelayMs = maxDelayMs;
        c.minDelayMs = minDelayMs;
        c.maxLossRate = maxLossRate;
        c.minSpeedMBps = minSpeedMBps;
        c.disableDownload = disableDownload;
        c.testAll = testAll;
        c.extraCidrs = extraCidrs;
        c.ipv4Only = ipv4Only;
        c.maxIps = maxIps;
        return c;
    }
}
