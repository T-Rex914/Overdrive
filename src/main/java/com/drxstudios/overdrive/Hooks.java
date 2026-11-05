package com.drxstudios.overdrive;

import com.drxstudios.overdrive.mixin.OverdriveMixinPlugin;

/**
 * Records which hooks have actually run at least once. Together with the mixin plugin's list of
 * applied mixins this tells the dashboard whether each feature is live, waiting, or unavailable.
 */
public final class Hooks {
    public enum Feature {
        ENTITY_CULLING("EntityRendererMixin"),
        BLOCK_ENTITY_CULLING("BlockEntityRenderDispatcherMixin"),
        TICK_CULLING("ClientLevelMixin"),
        LEAF_CULLING("LeavesBlockMixin"),
        SIGN_TEXT("AbstractSignRendererMixin"),
        PARTICLES("SingleQuadParticleMixin"),
        BACKGROUND_FPS("FramerateLimitTrackerMixin");

        private final String mixin;
        private volatile boolean seen;

        Feature(String mixin) {
            this.mixin = mixin;
        }

        public void markSeen() {
            if (!this.seen) {
                this.seen = true;
            }
        }

        public boolean seen() {
            return this.seen;
        }

        public boolean applied() {
            return OverdriveMixinPlugin.isApplied(this.mixin);
        }

        public String translationKey() {
            return "overdrive.feature." + this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private Hooks() {
    }
}
