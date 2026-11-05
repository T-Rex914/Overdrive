package com.drxstudios.overdrive.culling;

import org.jspecify.annotations.Nullable;

/** Added to {@code Entity} and {@code BlockEntity} by mixins so each one carries its own cull state. */
public interface CullableHolder {
    /** Returns the state, creating it on first use. Render thread only. */
    CullState overdrive$cullState();

    /** Returns the state if one exists, without creating it. */
    @Nullable
    CullState overdrive$peekCullState();
}
