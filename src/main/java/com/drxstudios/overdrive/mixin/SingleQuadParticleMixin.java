package com.drxstudios.overdrive.mixin;

import com.drxstudios.overdrive.Hooks;
import com.drxstudios.overdrive.OverdriveClient;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Particle culling at draw time. Particles keep ticking (so nothing is lost or desynced); only the
 * quads of far-away particles and of particles well behind the camera are not built.
 */
@Mixin(SingleQuadParticle.class)
public abstract class SingleQuadParticleMixin {
    @Inject(
            method = "extractRotatedQuad(Lnet/minecraft/client/renderer/state/level/QuadParticleRenderState;Lorg/joml/Quaternionf;FFFF)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void overdrive$cullParticle(QuadParticleRenderState state, Quaternionf rotation,
                                        float x, float y, float z, float partialTicks, CallbackInfo ci) {
        Hooks.Feature.PARTICLES.markSeen();
        if (OverdriveClient.culling().shouldHideParticle(x, y, z)) {
            ci.cancel();
        }
    }
}
