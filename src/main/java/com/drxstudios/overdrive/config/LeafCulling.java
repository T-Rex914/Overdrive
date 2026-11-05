package com.drxstudios.overdrive.config;

/**
 * Which faces between two touching leaf blocks are skipped when chunks are meshed.
 * Only matters with transparent ("cutout") leaves; opaque leaves are already culled by vanilla.
 */
public enum LeafCulling {
    /** Vanilla behaviour: every inner face is drawn. */
    OFF,
    /** Skip the top and bottom faces between leaves. Hard to notice, trims a lot of overdraw. */
    VERTICAL,
    /** Skip every face between leaves. Trees keep their fancy outer look but are hollow inside. */
    FULL;

    public String translationKey() {
        return "overdrive.leaf_culling." + this.name().toLowerCase(java.util.Locale.ROOT);
    }
}
