package com.drxstudios.overdrive.mixin;

import com.drxstudios.overdrive.Hooks;
import com.drxstudios.overdrive.power.BackgroundFpsLimiter;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Background FPS limit: lowers vanilla's frame cap while the window is unfocused or hidden. */
@Mixin(FramerateLimitTracker.class)
public abstract class FramerateLimitTrackerMixin {
    @ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"))
    private int overdrive$backgroundLimit(int original) {
        Hooks.Feature.BACKGROUND_FPS.markSeen();
        return BackgroundFpsLimiter.adjust(original);
    }
}
