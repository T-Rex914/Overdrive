package com.drxstudios.overdrive.mixin;

import com.drxstudios.overdrive.Hooks;
import com.drxstudios.overdrive.OverdriveClient;
import com.drxstudios.overdrive.culling.CullingManager;
import com.drxstudios.overdrive.util.SafeHook;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Entity tick culling: mobs nobody has seen for a few frames get a minimal client tick that keeps
 * their position and timers correct but skips animation, AI-side effects and model state updates.
 * The server is unaffected; this only saves client CPU.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void overdrive$tickCull(Entity entity, CallbackInfo ci) {
        Hooks.Feature.TICK_CULLING.markSeen();
        CullingManager culling = OverdriveClient.culling();
        boolean skip;
        try {
            skip = culling.shouldSkipTick(entity);
        } catch (RuntimeException e) {
            SafeHook.report("tick culling", e);
            skip = false;
        }
        culling.stats().countTick(skip);
        if (!skip) {
            return;
        }

        try {
            entity.setOldPosAndRot();
            var interpolation = entity.getInterpolation();
            if (interpolation != null) {
                interpolation.interpolate();
            }
            entity.tickCount++;
            if (entity instanceof LivingEntity living && living.hurtTime > 0) {
                living.hurtTime--;
            }
            ci.cancel();
        } catch (RuntimeException e) {
            // Let the normal tick run if the minimal one ever fails.
            SafeHook.report("tick culling", e);
        }
    }
}
