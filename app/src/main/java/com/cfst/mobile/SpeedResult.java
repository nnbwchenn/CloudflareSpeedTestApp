package com.cfst.mobile;

import java.util.Locale;

/** One CFST row: ping + optional download. */
public final class SpeedResult {
    public final String ip;
    public final int sent;
    public final int received;
    /** Average delay in ms, sub-ms precision kept for sorting; display rounds. */
    public final double delayMs;
    public String colo;
    public double downloadBps;
    /** True once a download test was attempted for this row (bps may still be 0). */
    public boolean downloadTested;

    public SpeedResult(String ip, int sent, int received, double delayMs, String colo) {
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
        return String.format(Locale.US, "%s  %.0fms  %.2f MB/s  %s",
                ip, delayMs, downloadMBps(), coloOrNa());
    }
}
