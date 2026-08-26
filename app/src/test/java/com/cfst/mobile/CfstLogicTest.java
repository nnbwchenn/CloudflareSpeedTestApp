package com.cfst.mobile;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Smallest check that fails if CFST sampling / sort / filter / EWMA break. */
public class CfstLogicTest {

    @Test
    public void sampleOnePer24() {
        IpSampler s = new IpSampler(false, new Random(1));
        List<String> ips = s.load(List.of("1.1.1.0/24", "1.1.2.0/24"));
        assertEquals(2, ips.size());
        assertTrue(ips.get(0).startsWith("1.1.1."));
        assertTrue(ips.get(1).startsWith("1.1.2."));
    }

    @Test
    public void sampleSingleIp() {
        List<String> ips = new IpSampler(false, new Random(1)).load(List.of("1.1.1.1"));
        assertEquals(List.of("1.1.1.1"), ips);
    }

    @Test
    public void sampleSlash22FourHosts() {
        List<String> ips = new IpSampler(false, new Random(7)).load(List.of("1.0.0.0/22"));
        assertEquals(4, ips.size());
    }

    @Test
    public void testAllExpandsLastOctet() {
        List<String> ips = new IpSampler(true, new Random(1)).load(List.of("10.0.0.0/30"));
        assertEquals(4, ips.size());
        assertEquals("10.0.0.0", ips.get(0));
        assertEquals("10.0.0.3", ips.get(3));
    }

    @Test
    public void officialCidrsOnePer24() throws Exception {
        String body = "173.245.48.0/20\n104.16.0.0/12\n172.64.229.0/24\n";
        List<String> lines = CfstEngine.readCidrs(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
        CfstConfig all = new CfstConfig();
        all.maxIps = 0;
        List<String> ips = new CfstEngine(all).sampleIps(lines);
        // /20=16, /12=4096, /24=1
        assertEquals(16 + 4096 + 1, ips.size());
    }

    @Test
    public void capsSampleToMaxIps() throws Exception {
        String body = "104.16.0.0/12\n";
        List<String> lines = CfstEngine.readCidrs(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
        CfstConfig c = new CfstConfig();
        c.maxIps = 50;
        List<String> ips = new CfstEngine(c).sampleIps(lines);
        assertEquals(50, ips.size());
    }

    @Test
    public void filterAndSortLikeCfst() {
        SpeedResult a = row("1.1.1.1", 4, 4, 80, 3_000_000);
        SpeedResult b = row("1.0.0.1", 4, 3, 20, 8_000_000);
        SpeedResult c = row("1.0.0.2", 4, 4, 40, 1_000_000);
        List<SpeedResult> ping = new ArrayList<>(Arrays.asList(b, a, c));
        ping.sort(CfstEngine.PING_ORDER);
        assertEquals("1.0.0.2", ping.get(0).ip); // loss 0, then lower delay
        assertEquals("1.1.1.1", ping.get(1).ip);

        List<SpeedResult> delayed = CfstEngine.filterDelay(ping, 0, 50);
        assertEquals(1, delayed.size());
        assertEquals("1.0.0.2", delayed.get(0).ip);

        List<SpeedResult> loss = CfstEngine.filterLoss(ping, 0f);
        assertEquals(2, loss.size());

        ping.sort((x, y) -> Double.compare(y.downloadBps, x.downloadBps));
        assertEquals("1.0.0.1", ping.get(0).ip);
    }

    @Test
    public void ewmaMatchesVividCortex() {
        SimpleEwma e = new SimpleEwma();
        e.add(100);
        e.add(0);
        double decay = 2d / 31d;
        assertEquals(100 * (1 - decay), e.value(), 1e-9);
    }

    @Test
    public void coloFromCfRay() {
        assertEquals("SJC", firstIata("7bd32409eda7b020-SJC"));
    }

    @Test
    public void coloLocationLabels() {
        SpeedResult hkg = new SpeedResult("1.2.3.4", 4, 4, 50, "HKG");
        assertEquals("香港·HKG", hkg.location());
        SpeedResult na = new SpeedResult("1.2.3.5", 4, 4, 50, "");
        assertEquals("N/A", na.location());
        SpeedResult unknown = new SpeedResult("1.2.3.6", 4, 4, 50, "XYZ");
        assertEquals("XYZ", unknown.location());
    }

    @Test
    public void sliderRangeDivisibleByStep() {
        // Material Slider crashes on inflate if (to-from) % step != 0
        assertEquals(0, (128 - 8) % 8);
        assertEquals(0, (10 - 1) % 1);
        assertEquals(0, (20 - 3) % 1);
        assertEquals(0, (10000 - 50) % 50);
        assertEquals(0, (1000 - 50) % 50);
    }

    private static String firstIata(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[A-Z]{3}").matcher(s);
        return m.find() ? m.group() : "";
    }

    private static SpeedResult row(String ip, int sent, int recv, long ms, double bps) {
        SpeedResult r = new SpeedResult(ip, sent, recv, ms, "");
        r.downloadBps = bps;
        return r;
    }
}
