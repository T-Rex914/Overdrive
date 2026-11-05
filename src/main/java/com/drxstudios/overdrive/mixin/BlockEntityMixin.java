package com.drxstudios.overdrive.mixin;

import com.drxstudios.overdrive.culling.CullState;
import com.drxstudios.overdrive.culling.CullableHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockEntity.class)
public abstract class BlockEntityMixin implements CullableHolder {
    @Unique
    private @Nullable CullState overdrive$cullState;

    @Override
    public CullState overdrive$cullState() {
        CullState state = this.overdrive$cullState;
        if (state == null) {
            state = new CullState();
            this.overdrive$cullState = state;
        }
        return state;
    }

    @Override
    public @Nullable CullState overdrive$peekCullState() {
        return this.overdrive$cullState;
    }
}
