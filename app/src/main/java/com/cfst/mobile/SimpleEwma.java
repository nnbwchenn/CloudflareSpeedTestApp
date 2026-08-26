package com.cfst.mobile;

/** VividCortex SimpleEWMA used by CFST download.go. */
public final class SimpleEwma {
    static final double DECAY = 2d / (30d + 1d);
    private double value;

    public void add(double sample) {
        if (value == 0) value = sample;
        else value = sample * DECAY + value * (1 - DECAY);
    }

    public double value() {
        return value;
    }
}
