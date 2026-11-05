package com.drxstudios.overdrive.compat;

import net.fabricmc.loader.api.FabricLoader;

import java.util.ArrayList;
import java.util.List;

/**
 * Detects mods that already do one of Overdrive's jobs. When one is found, Overdrive steps back
 * from that single feature instead of doing the work twice or fighting over the same code.
 */
public final class ModCompat {
    public static final boolean ENTITY_CULLING = loaded("entityculling");
    public static final boolean MORE_CULLING = loaded("moreculling");
    public static final boolean CULL_LEAVES = loaded("cullleaves") || loaded("cull-less-leaves");
    public static final boolean DYNAMIC_FPS = loaded("dynamic_fps");
    public static final boolean IRIS = loaded("iris");
    public static final boolean DISTANT_HORIZONS = loaded("distanthorizons");
    public static final boolean IMMEDIATELY_FAST = loaded("immediatelyfast");
    public static final boolean SODIUM_EXTRA = loaded("sodium-extra");

    private ModCompat() {
    }

    private static boolean loaded(String id) {
        return FabricLoader.getInstance().isModLoaded(id);
    }

    /** Overdrive's own occlusion and tick culling step aside when EntityCulling is installed. */
    public static boolean occlusionHandledElsewhere() {
        return ENTITY_CULLING;
    }

    public static boolean leafCullingHandledElsewhere() {
        return MORE_CULLING || CULL_LEAVES;
    }

    public static boolean signTextHandledElsewhere() {
        return MORE_CULLING;
    }

    public static boolean backgroundFpsHandledElsewhere() {
        return DYNAMIC_FPS;
    }

    /** Human-readable lines for the dashboard's compatibility panel. */
    public static List<String> describe() {
        List<String> lines = new ArrayList<>();
        if (IRIS) lines.add("overdrive.compat.iris");
        if (ENTITY_CULLING) lines.add("overdrive.compat.entityculling");
        if (MORE_CULLING) lines.add("overdrive.compat.moreculling");
        if (CULL_LEAVES) lines.add("overdrive.compat.cullleaves");
        if (DYNAMIC_FPS) lines.add("overdrive.compat.dynamic_fps");
        if (DISTANT_HORIZONS) lines.add("overdrive.compat.distanthorizons");
        if (IMMEDIATELY_FAST) lines.add("overdrive.compat.immediatelyfast");
        if (SODIUM_EXTRA) lines.add("overdrive.compat.sodium_extra");
        return lines;
    }
}
