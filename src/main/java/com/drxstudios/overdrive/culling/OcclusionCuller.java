package com.drxstudios.overdrive.culling;

import com.drxstudios.overdrive.OverdriveClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.LockSupport;

/**
 * Background worker that decides whether boxes can be seen from the camera.
 *
 * <p>For every queued object it casts rays from the camera to the centre and the eight corners of
 * the object's box, walking block by block (3D DDA). If any ray reaches the box without passing
 * through a fully opaque block, the object is visible. All of this runs off the render thread, so
 * the only per-frame cost on the render thread is a couple of field reads per object.</p>
 */
public final class OcclusionCuller implements Runnable {
    private static final Logger LOGGER = LoggerFactory.getLogger("Overdrive");
    private static final long CACHE_LIFETIME_NANOS = 250_000_000L;
    private static final double INSET = 0.05;

    /** Immutable camera snapshot, published by the render thread once per frame. */
    record Camera(ClientLevel level, double x, double y, double z) {
    }

    private final ConcurrentLinkedQueue<CullState> queue = new ConcurrentLinkedQueue<>();
    private final OpacityCache cache = new OpacityCache();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    private volatile Camera camera;
    private volatile boolean running = true;
    private volatile Thread thread;

    // Worker-only state.
    private ClientLevel cachedLevel;
    private long cacheBornNanos;
    private int cacheCamBlockX = Integer.MIN_VALUE, cacheCamBlockY, cacheCamBlockZ;

    // Stats, written by the worker and read by the dashboard.
    private volatile long lastBatchNanos;
    private volatile int lastBatchSize;
    private volatile long testsPerSecond;
    private long testsThisSecond;
    private long secondStartNanos;

    public void start() {
        Thread t = new Thread(this, "Overdrive Occlusion Culler");
        t.setDaemon(true);
        t.setPriority(Math.max(Thread.MIN_PRIORITY, Thread.NORM_PRIORITY - 2));
        this.thread = t;
        t.start();
    }

    public void stop() {
        this.running = false;
        Thread t = this.thread;
        if (t != null) {
            LockSupport.unpark(t);
        }
    }

    void setCamera(Camera camera) {
        this.camera = camera;
    }

    void submit(CullState state) {
        this.queue.offer(state);
    }

    /** Wakes the worker; called once per frame after new work was queued. */
    void wake() {
        Thread t = this.thread;
        if (t != null) {
            LockSupport.unpark(t);
        }
    }

    public long lastBatchMicros() {
        return this.lastBatchNanos / 1000L;
    }

    public int lastBatchSize() {
        return this.lastBatchSize;
    }

    public long testsPerSecond() {
        return this.testsPerSecond;
    }

    @Override
    public void run() {
        while (this.running) {
            try {
                if (!this.processBatch()) {
                    LockSupport.parkNanos(5_000_000L);
                }
            } catch (Throwable t) {
                // Never let the worker die; a failed batch just means everything stays visible.
                LOGGER.warn("Occlusion culling batch failed", t);
                LockSupport.parkNanos(50_000_000L);
            }
        }
    }

    /** @return true if any work was done */
    private boolean processBatch() {
        Camera cam = this.camera;
        if (cam == null || cam.level() == null || this.queue.isEmpty()) {
            return false;
        }

        long start = System.nanoTime();
        this.refreshCache(cam, start);

        boolean cameraInsideOpaque = this.isOpaque(cam.level(), floor(cam.x()), floor(cam.y()), floor(cam.z()));
        double maxDistance = OverdriveClient.config().traceDistance;
        double maxDistanceSq = maxDistance * maxDistance;

        int processed = 0;
        CullState state;
        while ((state = this.queue.poll()) != null && this.running) {
            boolean visible;
            try {
                visible = cameraInsideOpaque || this.isBoxVisible(cam, state, maxDistanceSq);
            } catch (RuntimeException e) {
                // Chunk data can change under us while we read it; treat the object as visible.
                visible = true;
            }
            state.publish(visible, cam.x(), cam.y(), cam.z());
            processed++;
        }

        long now = System.nanoTime();
        this.lastBatchNanos = now - start;
        this.lastBatchSize = processed;
        this.testsThisSecond += processed;
        if (now - this.secondStartNanos >= 1_000_000_000L) {
            this.testsPerSecond = this.testsThisSecond;
            this.testsThisSecond = 0;
            this.secondStartNanos = now;
        }
        return processed > 0;
    }

    private void refreshCache(Camera cam, long now) {
        int bx = floor(cam.x()), by = floor(cam.y()), bz = floor(cam.z());
        boolean moved = bx != this.cacheCamBlockX || by != this.cacheCamBlockY || bz != this.cacheCamBlockZ;
        if (cam.level() != this.cachedLevel || now - this.cacheBornNanos > CACHE_LIFETIME_NANOS
                || (moved && now - this.cacheBornNanos > CACHE_LIFETIME_NANOS / 4)) {
            this.cache.clear();
            this.cachedLevel = cam.level();
            this.cacheBornNanos = now;
            this.cacheCamBlockX = bx;
            this.cacheCamBlockY = by;
            this.cacheCamBlockZ = bz;
        }
    }

    private boolean isBoxVisible(Camera cam, CullState s, double maxDistanceSq) {
        double cx = cam.x(), cy = cam.y(), cz = cam.z();

        // Camera inside (or touching) the box: always visible.
        if (cx >= s.minX - 0.5 && cx <= s.maxX + 0.5 && cy >= s.minY - 0.5 && cy <= s.maxY + 0.5
                && cz >= s.minZ - 0.5 && cz <= s.maxZ + 0.5) {
            return true;
        }

        double midX = (s.minX + s.maxX) * 0.5, midY = (s.minY + s.maxY) * 0.5, midZ = (s.minZ + s.maxZ) * 0.5;
        double dx = midX - cx, dy = midY - cy, dz = midZ - cz;
        if (dx * dx + dy * dy + dz * dz > maxDistanceSq) {
            // Too far to trace cheaply; leave it to normal distance culling.
            return true;
        }

        ClientLevel level = cam.level();

        // Centre first: it is the most likely point to be visible.
        if (this.traceIfUsable(level, cx, cy, cz, midX, midY, midZ)) {
            return true;
        }

        double x0 = s.minX + INSET, x1 = s.maxX - INSET;
        double y0 = s.minY + INSET, y1 = s.maxY - INSET;
        double z0 = s.minZ + INSET, z1 = s.maxZ - INSET;
        if (x1 < x0) { x0 = x1 = midX; }
        if (y1 < y0) { y0 = y1 = midY; }
        if (z1 < z0) { z0 = z1 = midZ; }

        for (int i = 0; i < 8; i++) {
            double px = (i & 1) == 0 ? x0 : x1;
            double py = (i & 2) == 0 ? y0 : y1;
            double pz = (i & 4) == 0 ? z0 : z1;
            if (this.traceIfUsable(level, cx, cy, cz, px, py, pz)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Traces to a target point unless that point sits inside an opaque block (in which case it can
     * never be seen and is skipped).
     */
    private boolean traceIfUsable(ClientLevel level, double cx, double cy, double cz, double tx, double ty, double tz) {
        int ex = floor(tx), ey = floor(ty), ez = floor(tz);
        if (this.isOpaque(level, ex, ey, ez)) {
            return false;
        }
        return this.rayIsClear(level, cx, cy, cz, tx, ty, tz, ex, ey, ez);
    }

    /** Amanatides &amp; Woo voxel traversal from the camera to the target block. */
    private boolean rayIsClear(ClientLevel level, double cx, double cy, double cz,
                               double tx, double ty, double tz, int ex, int ey, int ez) {
        int x = floor(cx), y = floor(cy), z = floor(cz);
        double dx = tx - cx, dy = ty - cy, dz = tz - cz;

        int stepX = dx > 0 ? 1 : (dx < 0 ? -1 : 0);
        int stepY = dy > 0 ? 1 : (dy < 0 ? -1 : 0);
        int stepZ = dz > 0 ? 1 : (dz < 0 ? -1 : 0);

        double tDeltaX = stepX != 0 ? 1.0 / Math.abs(dx) : Double.POSITIVE_INFINITY;
        double tDeltaY = stepY != 0 ? 1.0 / Math.abs(dy) : Double.POSITIVE_INFINITY;
        double tDeltaZ = stepZ != 0 ? 1.0 / Math.abs(dz) : Double.POSITIVE_INFINITY;

        double tMaxX = stepX > 0 ? (x + 1 - cx) * tDeltaX : (stepX < 0 ? (cx - x) * tDeltaX : Double.POSITIVE_INFINITY);
        double tMaxY = stepY > 0 ? (y + 1 - cy) * tDeltaY : (stepY < 0 ? (cy - y) * tDeltaY : Double.POSITIVE_INFINITY);
        double tMaxZ = stepZ > 0 ? (z + 1 - cz) * tDeltaZ : (stepZ < 0 ? (cz - z) * tDeltaZ : Double.POSITIVE_INFINITY);

        int steps = Math.abs(ex - x) + Math.abs(ey - y) + Math.abs(ez - z);
        for (int i = 0; i < steps; i++) {
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    x += stepX;
                    tMaxX += tDeltaX;
                } else {
                    z += stepZ;
                    tMaxZ += tDeltaZ;
                }
            } else if (tMaxY < tMaxZ) {
                y += stepY;
                tMaxY += tDeltaY;
            } else {
                z += stepZ;
                tMaxZ += tDeltaZ;
            }

            if (x == ex && y == ey && z == ez) {
                return true;
            }
            if (this.isOpaque(level, x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean isOpaque(ClientLevel level, int x, int y, int z) {
        if (y < level.getMinY() || y > level.getMaxY()) {
            return false;
        }

        long key = OpacityCache.pack(x, y, z);
        byte cached = this.cache.get(key);
        if (cached != OpacityCache.UNKNOWN) {
            return cached == OpacityCache.OPAQUE;
        }

        BlockState state = level.getBlockState(this.cursor.set(x, y, z));
        boolean opaque = state.isSolidRender()
                || (OverdriveClient.config().leavesBlockVision && state.getBlock() instanceof LeavesBlock);
        this.cache.put(key, opaque ? OpacityCache.OPAQUE : OpacityCache.CLEAR);
        return opaque;
    }

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}
