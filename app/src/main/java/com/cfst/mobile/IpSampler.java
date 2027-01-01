package com.cfst.mobile;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ports task/ip.go: one random host per IPv4 /24 (or every host if testAll).
 * IPv6 uses the same last-two-octet shuffle as CFST.
 */
public final class IpSampler {
    /** Hard cap so a huge extra CIDR / testAll cannot blow up memory (issue 12). */
    static final int MAX_SAMPLES = 20000;
    private final Random rng;
    private final boolean testAll;

    public IpSampler(boolean testAll) {
        this(testAll, ThreadLocalRandom.current());
    }

    public IpSampler(boolean testAll, Random rng) {
        this.testAll = testAll;
        this.rng = rng;
    }

    public List<String> load(Iterable<String> lines) {
        List<String> ips = new ArrayList<>();
        for (String raw : lines) {
            if (raw == null) continue;
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            for (String part : line.split("[,\\s]+")) {
                if (part.isEmpty()) continue;
                try {
                    if (isV4(part)) chooseV4(part, ips);
                    else chooseV6(part, ips);
                } catch (IllegalArgumentException ignored) {
                    // skip bad CIDR
                }
            }
        }
        // Overlapping CIDRs (bundled list has nested 172.64.*) must not yield
        // duplicate IPs that get pinged twice (issue 2).
        return new ArrayList<>(new LinkedHashSet<>(ips));
    }

    static boolean isV4(String ip) {
        return ip.indexOf('.') >= 0;
    }

    private int randEnd(int num) {
        if (num == 0) return 0;
        return rng.nextInt(num);
    }

    private void chooseV4(String cidr, List<String> out) {
        Cidr4 c = Cidr4.parse(cidr);
        if (c.prefix == 32) {
            out.add(c.first.toString());
            return;
        }
        int minIp = c.first.o4 & c.mask4;
        int hosts = c.hostsInLastOctet();
        int[] ip = {c.first.o1, c.first.o2, c.first.o3, c.first.o4};
        while (c.contains(ip) && out.size() < MAX_SAMPLES) {
            if (testAll) {
                for (int i = 0; i <= hosts && out.size() < MAX_SAMPLES; i++) {
                    out.add(v4(ip[0], ip[1], ip[2], (minIp + i) & 0xff));
                }
            } else {
                out.add(v4(ip[0], ip[1], ip[2], (minIp + randEnd(hosts)) & 0xff));
            }
            ip[2] = (ip[2] + 1) & 0xff;
            if (ip[2] == 0) {
                ip[1] = (ip[1] + 1) & 0xff;
                if (ip[1] == 0) ip[0] = (ip[0] + 1) & 0xff;
            }
        }
    }

    private void chooseV6(String cidr, List<String> out) {
        Cidr6 c = Cidr6.parse(cidr);
        if (c.prefix == 128) {
            out.add(c.format(c.first));
            return;
        }
        byte[] ip = c.first.clone();
        int guard = 0;
        while (c.contains(ip) && guard++ < 4096 && out.size() < MAX_SAMPLES) {
            ip[15] = (byte) randEnd(255);
            ip[14] = (byte) randEnd(255);
            out.add(c.format(ip));
            for (int i = 13; i >= 0; i--) {
                int temp = ip[i] & 0xff;
                ip[i] = (byte) ((temp + randEnd(255)) & 0xff);
                if ((ip[i] & 0xff) >= temp) break;
            }
        }
    }

    private static String v4(int a, int b, int c, int d) {
        return (a & 0xff) + "." + (b & 0xff) + "." + (c & 0xff) + "." + (d & 0xff);
    }

    static final class Octet4 {
        final int o1, o2, o3, o4;
        Octet4(int o1, int o2, int o3, int o4) {
            this.o1 = o1; this.o2 = o2; this.o3 = o3; this.o4 = o4;
        }
        @Override public String toString() { return v4(o1, o2, o3, o4); }
    }

    static final class Cidr4 {
        final Octet4 first;
        final int prefix;
        final int mask4; // last-octet mask 0-255

        Cidr4(Octet4 first, int prefix, int mask4) {
            this.first = first;
            this.prefix = prefix;
            this.mask4 = mask4;
        }

        static Cidr4 parse(String raw) {
            String ip = raw;
            int prefix = 32;
            int slash = raw.indexOf('/');
            if (slash >= 0) {
                ip = raw.substring(0, slash);
                prefix = Integer.parseInt(raw.substring(slash + 1));
            }
            String[] p = ip.split("\\.");
            if (p.length != 4) throw new IllegalArgumentException(raw);
            Octet4 o = new Octet4(b(p[0]), b(p[1]), b(p[2]), b(p[3]));
            int mask = prefixToLastMask(prefix);
            return new Cidr4(o, prefix, mask);
        }

        boolean contains(int[] ip) {
            long addr = pack(ip[0], ip[1], ip[2], ip[3]);
            long base = pack(first.o1, first.o2, first.o3, first.o4);
            long m = prefix == 0 ? 0 : 0xffffffffL << (32 - prefix);
            return (addr & m) == (base & m);
        }

        int hostsInLastOctet() {
            int hostBits = Math.max(0, 32 - prefix);
            if (hostBits >= 8) return 255;
            int total = (1 << hostBits) - 1;
            return total;
        }

        static int prefixToLastMask(int prefix) {
            if (prefix >= 32) return 255;
            if (prefix <= 24) return 0;
            int host = 32 - prefix;
            return (0xff << host) & 0xff;
        }
    }

    static final class Cidr6 {
        final byte[] first;
        final int prefix;

        Cidr6(byte[] first, int prefix) {
            this.first = first;
            this.prefix = prefix;
        }

        static Cidr6 parse(String raw) {
            String ip = raw;
            int prefix = 128;
            int slash = raw.indexOf('/');
            if (slash >= 0) {
                ip = raw.substring(0, slash);
                prefix = Integer.parseInt(raw.substring(slash + 1));
            }
            try {
                InetAddress a = InetAddress.getByName(ip);
                byte[] b = a.getAddress();
                if (b.length != 16) throw new IllegalArgumentException(raw);
                return new Cidr6(b, prefix);
            } catch (UnknownHostException e) {
                throw new IllegalArgumentException(raw);
            }
        }

        boolean contains(byte[] ip) {
            int full = prefix / 8;
            int rem = prefix % 8;
            for (int i = 0; i < full; i++) if (ip[i] != first[i]) return false;
            if (rem == 0) return true;
            int mask = (0xff << (8 - rem)) & 0xff;
            return (ip[full] & mask) == (first[full] & mask);
        }

        String format(byte[] ip) {
            try {
                return InetAddress.getByAddress(ip.clone()).getHostAddress();
            } catch (UnknownHostException e) {
                return "";
            }
        }
    }

    private static int b(String s) { return Integer.parseInt(s) & 0xff; }

    private static long pack(int a, int b, int c, int d) {
        return ((a & 0xffL) << 24) | ((b & 0xffL) << 16) | ((c & 0xffL) << 8) | (d & 0xffL);
    }
}
