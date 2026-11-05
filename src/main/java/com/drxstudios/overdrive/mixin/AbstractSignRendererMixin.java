package com.drxstudios.overdrive.mixin;

import com.drxstudios.overdrive.Hooks;
import com.drxstudios.overdrive.OverdriveClient;
import com.drxstudios.overdrive.util.SafeHook;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sign text culling: beyond the configured distance the board is still drawn but its text (dozens
 * of glyph quads per sign) is skipped, which is a big saving on servers full of signs.
 */
@Mixin(AbstractSignRenderer.class)
public abstract class AbstractSignRendererMixin {
    @WrapOperation(
            method = "extractRenderState(Lnet/minecraft/world/level/block/entity/SignBlockEntity;"
                    + "Lnet/minecraft/client/renderer/blockentity/state/SignRenderState;"
                    + "FLnet/minecraft/world/phys/Vec3;"
                    + "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/entity/SignBlockEntity;"
                            + "getText(Lnet/minecraft/world/level/block/entity/SignTextSlot;)"
                            + "Lnet/minecraft/world/level/block/entity/SignText;"
            )
    )
    private SignText overdrive$cullSignText(SignBlockEntity sign, SignTextSlot slot, Operation<SignText> original) {
        SignText text = original.call(sign, slot);
        Hooks.Feature.SIGN_TEXT.markSeen();
        try {
            if (OverdriveClient.culling().shouldHideSignText(sign.getBlockPos())) {
                return null;
            }
        } catch (RuntimeException e) {
            SafeHook.report("sign text culling", e);
        }
        return text;
    }
}
