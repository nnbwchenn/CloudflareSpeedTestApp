package com.cfst.mobile;

import java.util.Locale;

/** One CFST row: ping + optional download. */
public final class SpeedResult {
    public final String ip;
    public final int sent;
    public final int received;
    public final long delayMs;
    public String colo;
    public double downloadBps;

    public SpeedResult(String ip, int sent, int received, long delayMs, String colo) {
        this.ip = ip;
        this.sent = sent;
        this.received = received;
        this.delayMs = delayMs;
        this.colo = colo == null ? "" : colo;
    }

    public float lossRate() {
        if (sent <= 0) return 1f;
        return (sent - received) / (float) sent;
    }

    public double downloadMBps() {
        return downloadBps / 1024d / 1024d;
    }

    public String coloOrNa() {
        return colo.isEmpty() ? "N/A" : colo;
    }

    /** 「香港 HKG」，未知码返回原样，无 colo 返回 N/A。 */
    public String location() {
        if (colo.isEmpty()) return "N/A";
        String n = ColoNames.nameOf(colo);
        return n.isEmpty() ? colo : n + "·" + colo;
    }

    public String summary() {
        return String.format(Locale.US, "%s  %dms  %.2f MB/s  %s",
                ip, delayMs, downloadMBps(), coloOrNa());
    }
}
