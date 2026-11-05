package com.drxstudios.overdrive.culling;

/**
 * Counters collected on the render thread during a frame, plus the published copy of the last
 * finished frame that the dashboard reads. Also tracks frame times for the FPS graph.
 */
public final class FrameStats {
    public static final int HISTORY = 240;

    // Live counters for the frame in progress (render thread only).
    int entitiesConsidered;
    int entitiesDistanceCulled;
    int entitiesOcclusionCulled;
    int blockEntitiesConsidered;
    int blockEntitiesDistanceCulled;
    int blockEntitiesOcclusionCulled;
    int shadowEntitiesCulled;
    int shadowBlockEntitiesCulled;
    int signTextsCulled;
    int particlesCulled;
    int ticksSkippedThisSecond;
    int ticksRunThisSecond;

    // Published values from the last complete frame.
    public int lastEntities, lastEntitiesDistance, lastEntitiesOcclusion;
    public int lastBlockEntities, lastBlockEntitiesDistance, lastBlockEntitiesOcclusion;
    public int lastShadowEntities, lastShadowBlockEntities;
    public int lastSignTexts, lastParticles;
    public int ticksSkippedPerSecond, ticksRunPerSecond;
    public int fps;

    private final float[] frameMillis = new float[HISTORY];
    private int historyHead;
    private long lastFrameNanos;
    private long secondStartNanos;
    private int framesThisSecond;

    void endFrame() {
        this.lastEntities = this.entitiesConsidered;
        this.lastEntitiesDistance = this.entitiesDistanceCulled;
        this.lastEntitiesOcclusion = this.entitiesOcclusionCulled;
        this.lastBlockEntities = this.blockEntitiesConsidered;
        this.lastBlockEntitiesDistance = this.blockEntitiesDistanceCulled;
        this.lastBlockEntitiesOcclusion = this.blockEntitiesOcclusionCulled;
        this.lastShadowEntities = this.shadowEntitiesCulled;
        this.lastShadowBlockEntities = this.shadowBlockEntitiesCulled;
        this.lastSignTexts = this.signTextsCulled;
        this.lastParticles = this.particlesCulled;

        this.entitiesConsidered = 0;
        this.entitiesDistanceCulled = 0;
        this.entitiesOcclusionCulled = 0;
        this.blockEntitiesConsidered = 0;
        this.blockEntitiesDistanceCulled = 0;
        this.blockEntitiesOcclusionCulled = 0;
        this.shadowEntitiesCulled = 0;
        this.shadowBlockEntitiesCulled = 0;
        this.signTextsCulled = 0;
        this.particlesCulled = 0;

        long now = System.nanoTime();
        if (this.lastFrameNanos != 0) {
            this.frameMillis[this.historyHead] = (now - this.lastFrameNanos) / 1_000_000f;
            this.historyHead = (this.historyHead + 1) % HISTORY;
        }
        this.lastFrameNanos = now;

        this.framesThisSecond++;
        if (now - this.secondStartNanos >= 1_000_000_000L) {
            this.fps = this.framesThisSecond;
            this.framesThisSecond = 0;
            this.secondStartNanos = now;
            this.ticksSkippedPerSecond = this.ticksSkippedThisSecond;
            this.ticksRunPerSecond = this.ticksRunThisSecond;
            this.ticksSkippedThisSecond = 0;
            this.ticksRunThisSecond = 0;
        }
    }

    public void countTick(boolean skipped) {
        if (skipped) {
            this.ticksSkippedThisSecond++;
        } else {
            this.ticksRunThisSecond++;
        }
    }

    /** Frame time in milliseconds, {@code age} frames ago (0 = most recent). */
    public float frameMillis(int age) {
        int index = Math.floorMod(this.historyHead - 1 - age, HISTORY);
        return this.frameMillis[index];
    }

    /** Average of the slowest 1% of recent frames, shown as "1% low" FPS. */
    public int onePercentLowFps() {
        float[] copy = this.frameMillis.clone();
        java.util.Arrays.sort(copy);
        int worst = Math.max(2, Math.round(HISTORY / 100f));
        float sum = 0;
        int counted = 0;
        for (int i = HISTORY - 1; i >= HISTORY - worst; i--) {
            if (copy[i] > 0) {
                sum += copy[i];
                counted++;
            }
        }
        if (counted == 0 || sum <= 0) {
            return 0;
        }
        return Math.round(1000f / (sum / counted));
    }
}
