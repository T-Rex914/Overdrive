package com.drxstudios.overdrive.config;

import java.util.Locale;

/** One-click profiles shown on the dashboard. Each one writes a full set of values. */
public enum Preset {
    QUALITY,
    BALANCED,
    PERFORMANCE,
    POTATO,
    CUSTOM;

    public String translationKey() {
        return "overdrive.preset." + this.name().toLowerCase(Locale.ROOT);
    }

    public String descriptionKey() {
        return this.translationKey() + ".desc";
    }

    /** Accent color used for the preset card on the dashboard. */
    public int accent() {
        return switch (this) {
            case QUALITY -> 0xFF4FC3F7;
            case BALANCED -> 0xFF7CE38B;
            case PERFORMANCE -> 0xFFFFB547;
            case POTATO -> 0xFFFF6B5B;
            case CUSTOM -> 0xFFB0B7C3;
        };
    }

    public void applyTo(OverdriveConfig c) {
        switch (this) {
            case QUALITY -> {
                c.entityOcclusionCulling = true;
                c.blockEntityOcclusionCulling = true;
                c.leavesBlockVision = false;
                c.traceDistance = 160;
                c.cullRate = CullRate.RESPONSIVE;
                c.leafCulling = LeafCulling.OFF;
                c.itemFrameDistance = OverdriveConfig.ENTITY_DISTANCE_MAX;
                c.armorStandDistance = OverdriveConfig.ENTITY_DISTANCE_MAX;
                c.droppedItemDistance = OverdriveConfig.ENTITY_DISTANCE_MAX;
                c.containerDistance = OverdriveConfig.BLOCK_ENTITY_DISTANCE_MAX;
                c.bannerDistance = OverdriveConfig.BLOCK_ENTITY_DISTANCE_MAX;
                c.headDistance = OverdriveConfig.BLOCK_ENTITY_DISTANCE_MAX;
                c.otherBlockEntityDistance = OverdriveConfig.BLOCK_ENTITY_DISTANCE_MAX;
                c.signTextDistance = OverdriveConfig.SIGN_TEXT_DISTANCE_MAX;
                c.particleDistance = OverdriveConfig.PARTICLE_DISTANCE_MAX;
                c.particleBehindCameraCulling = true;
                c.shadowEntityDistance = OverdriveConfig.SHADOW_DISTANCE_MAX;
                c.shadowBlockEntityDistance = OverdriveConfig.SHADOW_DISTANCE_MAX;
                c.entityTickCulling = true;
                c.tickCullingWithShaders = false;
                c.unfocusedFpsLimit = 60;
                c.minimizedFpsLimit = 10;
            }
            case BALANCED -> {
                c.entityOcclusionCulling = true;
                c.blockEntityOcclusionCulling = true;
                c.leavesBlockVision = false;
                c.traceDistance = 128;
                c.cullRate = CullRate.BALANCED;
                c.leafCulling = LeafCulling.VERTICAL;
                c.itemFrameDistance = 96;
                c.armorStandDistance = 96;
                c.droppedItemDistance = 64;
                c.containerDistance = 64;
                c.bannerDistance = 64;
                c.headDistance = 48;
                c.otherBlockEntityDistance = 64;
                c.signTextDistance = 32;
                c.particleDistance = 64;
                c.particleBehindCameraCulling = true;
                c.shadowEntityDistance = 96;
                c.shadowBlockEntityDistance = 64;
                c.entityTickCulling = true;
                c.tickCullingWithShaders = false;
                c.unfocusedFpsLimit = 30;
                c.minimizedFpsLimit = 5;
            }
            case PERFORMANCE -> {
                c.entityOcclusionCulling = true;
                c.blockEntityOcclusionCulling = true;
                c.leavesBlockVision = false;
                c.traceDistance = 112;
                c.cullRate = CullRate.BALANCED;
                c.leafCulling = LeafCulling.FULL;
                c.itemFrameDistance = 48;
                c.armorStandDistance = 48;
                c.droppedItemDistance = 32;
                c.containerDistance = 40;
                c.bannerDistance = 40;
                c.headDistance = 32;
                c.otherBlockEntityDistance = 40;
                c.signTextDistance = 16;
                c.particleDistance = 32;
                c.particleBehindCameraCulling = true;
                c.shadowEntityDistance = 48;
                c.shadowBlockEntityDistance = 32;
                c.entityTickCulling = true;
                c.tickCullingWithShaders = true;
                c.unfocusedFpsLimit = 15;
                c.minimizedFpsLimit = 2;
            }
            case POTATO -> {
                c.entityOcclusionCulling = true;
                c.blockEntityOcclusionCulling = true;
                c.leavesBlockVision = true;
                c.traceDistance = 96;
                c.cullRate = CullRate.EFFICIENT;
                c.leafCulling = LeafCulling.FULL;
                c.itemFrameDistance = 32;
                c.armorStandDistance = 32;
                c.droppedItemDistance = 16;
                c.containerDistance = 24;
                c.bannerDistance = 24;
                c.headDistance = 16;
                c.otherBlockEntityDistance = 24;
                c.signTextDistance = 8;
                c.particleDistance = 16;
                c.particleBehindCameraCulling = true;
                c.shadowEntityDistance = 32;
                c.shadowBlockEntityDistance = 16;
                c.entityTickCulling = true;
                c.tickCullingWithShaders = true;
                c.unfocusedFpsLimit = 10;
                c.minimizedFpsLimit = 1;
            }
            case CUSTOM -> {
                // Leaves everything as it is.
            }
        }
        c.lastPreset = this;
    }
}
