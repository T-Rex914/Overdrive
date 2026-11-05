package com.drxstudios.overdrive.config;

/** How often each entity / block entity is re-tested by the background occlusion worker. */
public enum CullRate {
    RESPONSIVE(16),
    BALANCED(40),
    EFFICIENT(90);

    private final int intervalMillis;

    CullRate(int intervalMillis) {
        this.intervalMillis = intervalMillis;
    }

    public long intervalNanos() {
        return this.intervalMillis * 1_000_000L;
    }

    public int intervalMillis() {
        return this.intervalMillis;
    }

    public String translationKey() {
        return "overdrive.cull_rate." + this.name().toLowerCase(java.util.Locale.ROOT);
    }
}
