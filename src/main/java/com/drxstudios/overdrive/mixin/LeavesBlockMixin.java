package com.drxstudios.overdrive.mixin;

import com.drxstudios.overdrive.Hooks;
import com.drxstudios.overdrive.OverdriveClient;
import com.drxstudios.overdrive.config.LeafCulling;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Leaf culling: skips faces between two touching leaf blocks while chunks are meshed. Runs on
 * Sodium's meshing threads; it only reads one volatile config value.
 */
@Mixin(LeavesBlock.class)
public abstract class LeavesBlockMixin {
    @Inject(method = "skipRendering", at = @At("HEAD"), cancellable = true)
    private void overdrive$cullLeaves(BlockState state, BlockState neighbor, Direction direction,
                                      CallbackInfoReturnable<Boolean> cir) {
        LeafCulling mode = OverdriveClient.config().leafCulling;
        if (mode == LeafCulling.OFF) {
            return;
        }
        Hooks.Feature.LEAF_CULLING.markSeen();
        if (neighbor.getBlock() instanceof LeavesBlock
                && (mode == LeafCulling.FULL || direction.getAxis() == Direction.Axis.Y)) {
            cir.setReturnValue(true);
        }
    }
}
