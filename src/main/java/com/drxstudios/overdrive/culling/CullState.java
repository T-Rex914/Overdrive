package com.drxstudios.overdrive.culling;

/**
 * Per-object occlusion state shared between the render thread and the culling worker.
 *
 * <p>The render thread writes the test box and then hands the object to the worker through a
 * concurrent queue (which publishes the box safely). The worker writes the result fields first and
 * the volatile {@link #culled} flag last, so a reader that sees the flag also sees the camera
 * position the result was computed from.</p>
 */
public final class CullState {
    // Test box, written by the render thread before queueing.
    double minX, minY, minZ, maxX, maxY, maxZ;

    // Render-thread bookkeeping.
    long lastQueuedNanos;
    int lastVisibleFrame = Integer.MIN_VALUE / 2;

    // Set by the render thread when queued, cleared by the worker when done.
    volatile boolean queued;

    // Worker results.
    int occludedStreak;
    double resultCamX, resultCamY, resultCamZ;
    volatile boolean culled;

    void setBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    void publish(boolean visible, double camX, double camY, double camZ) {
        if (visible) {
            this.occludedStreak = 0;
        } else if (this.occludedStreak < 1000) {
            this.occludedStreak++;
        }
        this.resultCamX = camX;
        this.resultCamY = camY;
        this.resultCamZ = camZ;
        // Require two occluded results in a row before hiding anything, so a single unlucky test
        // never makes an object blink out.
        this.culled = !visible && this.occludedStreak >= 2;
        this.queued = false;
    }

    /** Forgets any previous result, e.g. after a dimension change. */
    void reset() {
        this.occludedStreak = 0;
        this.culled = false;
        this.queued = false;
    }

    public boolean isCulled() {
        return this.culled;
    }

    public int lastVisibleFrame() {
        return this.lastVisibleFrame;
    }
}
