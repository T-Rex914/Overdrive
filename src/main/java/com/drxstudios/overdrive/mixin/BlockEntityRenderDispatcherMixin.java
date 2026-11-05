package com.drxstudios.overdrive.mixin;

import com.drxstudios.overdrive.Hooks;
import com.drxstudios.overdrive.OverdriveClient;
import com.drxstudios.overdrive.util.SafeHook;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Block entity culling. Both Sodium's world renderer and Iris' shadow renderer extract block
 * entities through this method, so a single hook covers the normal view and the shadow map.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    @Shadow
    @SuppressWarnings("rawtypes")
    public abstract <E extends BlockEntity> @Nullable BlockEntityRenderer getRenderer(E blockEntity);

    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private void overdrive$cullBlockEntity(BlockEntity blockEntity, float partialTicks,
                                           ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay,
                                           boolean global,
                                           CallbackInfoReturnable<BlockEntityRenderState> cir) {
        if (blockEntity == null) {
            return;
        }
        Hooks.Feature.BLOCK_ENTITY_CULLING.markSeen();
        try {
            @SuppressWarnings("rawtypes")
            BlockEntityRenderer renderer = this.getRenderer(blockEntity);
            if (renderer == null) {
                return; // nothing to draw anyway
            }
            if (OverdriveClient.culling().shouldHideBlockEntity(blockEntity, global, renderer.shouldRenderOffScreen())) {
                cir.setReturnValue(null);
            }
        } catch (RuntimeException e) {
            SafeHook.report("block entity culling", e);
        }
    }
}
