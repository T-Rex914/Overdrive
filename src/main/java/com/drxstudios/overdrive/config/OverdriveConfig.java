package com.drxstudios.overdrive.config;

/**
 * All user-facing settings. Values that are read off the render thread (by the culling worker or
 * Sodium's chunk meshing threads) are volatile so changes become visible immediately.
 */
public final class OverdriveConfig {
    // Slider limits. The top value of a distance slider means "leave it to vanilla / the shader pack".
    public static final int ENTITY_DISTANCE_MIN = 16, ENTITY_DISTANCE_MAX = 256, ENTITY_DISTANCE_STEP = 16;
    public static final int BLOCK_ENTITY_DISTANCE_MIN = 8, BLOCK_ENTITY_DISTANCE_MAX = 64, BLOCK_ENTITY_DISTANCE_STEP = 4;
    public static final int SIGN_TEXT_DISTANCE_MIN = 4, SIGN_TEXT_DISTANCE_MAX = 64, SIGN_TEXT_DISTANCE_STEP = 4;
    public static final int PARTICLE_DISTANCE_MIN = 8, PARTICLE_DISTANCE_MAX = 128, PARTICLE_DISTANCE_STEP = 8;
    public static final int SHADOW_DISTANCE_MIN = 16, SHADOW_DISTANCE_MAX = 256, SHADOW_DISTANCE_STEP = 16;
    public static final int TRACE_DISTANCE_MIN = 32, TRACE_DISTANCE_MAX = 256, TRACE_DISTANCE_STEP = 16;
    public static final int UNFOCUSED_FPS_MAX = 60, UNFOCUSED_FPS_STEP = 5;
    public static final int MINIMIZED_FPS_MAX = 20;

    // ---- Occlusion culling ----
    public volatile boolean entityOcclusionCulling = true;
    public volatile boolean blockEntityOcclusionCulling = true;
    public volatile boolean cullPlayers = false;
    public volatile boolean leavesBlockVision = false;
    public volatile int traceDistance = 128;
    public volatile CullRate cullRate = CullRate.BALANCED;

    // ---- Geometry ----
    public volatile LeafCulling leafCulling = LeafCulling.VERTICAL;

    // ---- Render distances ----
    public volatile int itemFrameDistance = 96;
    public volatile int armorStandDistance = 96;
    public volatile int droppedItemDistance = 64;
    public volatile int containerDistance = 64;
    public volatile int bannerDistance = 64;
    public volatile int headDistance = 48;
    public volatile int otherBlockEntityDistance = 64;
    public volatile int signTextDistance = 32;
    public volatile int particleDistance = 64;
    public volatile boolean particleBehindCameraCulling = true;

    // ---- Shaders (Iris) ----
    public volatile int shadowEntityDistance = 96;
    public volatile int shadowBlockEntityDistance = 64;
    public volatile boolean tickCullingWithShaders = false;

    // ---- CPU / power ----
    public volatile boolean entityTickCulling = true;
    public volatile int unfocusedFpsLimit = 30;
    public volatile int minimizedFpsLimit = 5;

    // ---- Remembered UI state ----
    public volatile Preset lastPreset = Preset.BALANCED;

    public static boolean isVanillaEntityDistance(int value) {
        return value >= ENTITY_DISTANCE_MAX;
    }

    public static boolean isVanillaBlockEntityDistance(int value) {
        return value >= BLOCK_ENTITY_DISTANCE_MAX;
    }

    public void copyFrom(OverdriveConfig other) {
        this.entityOcclusionCulling = other.entityOcclusionCulling;
        this.blockEntityOcclusionCulling = other.blockEntityOcclusionCulling;
        this.cullPlayers = other.cullPlayers;
        this.leavesBlockVision = other.leavesBlockVision;
        this.traceDistance = other.traceDistance;
        this.cullRate = other.cullRate;
        this.leafCulling = other.leafCulling;
        this.itemFrameDistance = other.itemFrameDistance;
        this.armorStandDistance = other.armorStandDistance;
        this.droppedItemDistance = other.droppedItemDistance;
        this.containerDistance = other.containerDistance;
        this.bannerDistance = other.bannerDistance;
        this.headDistance = other.headDistance;
        this.otherBlockEntityDistance = other.otherBlockEntityDistance;
        this.signTextDistance = other.signTextDistance;
        this.particleDistance = other.particleDistance;
        this.particleBehindCameraCulling = other.particleBehindCameraCulling;
        this.shadowEntityDistance = other.shadowEntityDistance;
        this.shadowBlockEntityDistance = other.shadowBlockEntityDistance;
        this.tickCullingWithShaders = other.tickCullingWithShaders;
        this.entityTickCulling = other.entityTickCulling;
        this.unfocusedFpsLimit = other.unfocusedFpsLimit;
        this.minimizedFpsLimit = other.minimizedFpsLimit;
        this.lastPreset = other.lastPreset;
    }

    /** Clamps every value into its slider range and snaps it onto the slider's step. */
    public void sanitize() {
        this.traceDistance = snap(this.traceDistance, TRACE_DISTANCE_MIN, TRACE_DISTANCE_MAX, TRACE_DISTANCE_STEP);
        this.itemFrameDistance = snap(this.itemFrameDistance, ENTITY_DISTANCE_MIN, ENTITY_DISTANCE_MAX, ENTITY_DISTANCE_STEP);
        this.armorStandDistance = snap(this.armorStandDistance, ENTITY_DISTANCE_MIN, ENTITY_DISTANCE_MAX, ENTITY_DISTANCE_STEP);
        this.droppedItemDistance = snap(this.droppedItemDistance, ENTITY_DISTANCE_MIN, ENTITY_DISTANCE_MAX, ENTITY_DISTANCE_STEP);
        this.containerDistance = snap(this.containerDistance, BLOCK_ENTITY_DISTANCE_MIN, BLOCK_ENTITY_DISTANCE_MAX, BLOCK_ENTITY_DISTANCE_STEP);
        this.bannerDistance = snap(this.bannerDistance, BLOCK_ENTITY_DISTANCE_MIN, BLOCK_ENTITY_DISTANCE_MAX, BLOCK_ENTITY_DISTANCE_STEP);
        this.headDistance = snap(this.headDistance, BLOCK_ENTITY_DISTANCE_MIN, BLOCK_ENTITY_DISTANCE_MAX, BLOCK_ENTITY_DISTANCE_STEP);
        this.otherBlockEntityDistance = snap(this.otherBlockEntityDistance, BLOCK_ENTITY_DISTANCE_MIN, BLOCK_ENTITY_DISTANCE_MAX, BLOCK_ENTITY_DISTANCE_STEP);
        this.signTextDistance = snap(this.signTextDistance, SIGN_TEXT_DISTANCE_MIN, SIGN_TEXT_DISTANCE_MAX, SIGN_TEXT_DISTANCE_STEP);
        this.particleDistance = snap(this.particleDistance, PARTICLE_DISTANCE_MIN, PARTICLE_DISTANCE_MAX, PARTICLE_DISTANCE_STEP);
        this.shadowEntityDistance = snap(this.shadowEntityDistance, SHADOW_DISTANCE_MIN, SHADOW_DISTANCE_MAX, SHADOW_DISTANCE_STEP);
        this.shadowBlockEntityDistance = snap(this.shadowBlockEntityDistance, SHADOW_DISTANCE_MIN, SHADOW_DISTANCE_MAX, SHADOW_DISTANCE_STEP);
        this.unfocusedFpsLimit = snap(this.unfocusedFpsLimit, 0, UNFOCUSED_FPS_MAX, UNFOCUSED_FPS_STEP);
        this.minimizedFpsLimit = snap(this.minimizedFpsLimit, 0, MINIMIZED_FPS_MAX, 1);
        if (this.cullRate == null) this.cullRate = CullRate.BALANCED;
        if (this.leafCulling == null) this.leafCulling = LeafCulling.VERTICAL;
        if (this.lastPreset == null) this.lastPreset = Preset.CUSTOM;
    }

    private static int snap(int value, int min, int max, int step) {
        int clamped = Math.max(min, Math.min(max, value));
        int steps = Math.round((clamped - min) / (float) step);
        return Math.min(max, min + steps * step);
    }
}
