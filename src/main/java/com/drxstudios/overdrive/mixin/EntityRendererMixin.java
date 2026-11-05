package com.drxstudios.overdrive.mixin;

import com.drxstudios.overdrive.Hooks;
import com.drxstudios.overdrive.OverdriveClient;
import com.drxstudios.overdrive.util.SafeHook;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Entity culling. Runs after vanilla's own frustum/distance check (and composes with Sodium's
 * wrapper on the same method), so only entities that would otherwise be drawn are examined.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
    @Shadow
    abstract AABB getBoundingBoxForCulling(T entity, float partialTicks);

    @Shadow
    abstract boolean affectedByCulling(T entity);

    @WrapMethod(method = "shouldRender")
    private boolean overdrive$cullEntity(T entity, Frustum frustum, double camX, double camY, double camZ,
                                         float partialTicks, Operation<Boolean> original) {
        if (!original.call(entity, frustum, camX, camY, camZ, partialTicks)) {
            return false;
        }
        Hooks.Feature.ENTITY_CULLING.markSeen();
        try {
            AABB box = this.getBoundingBoxForCulling(entity, partialTicks);
            return !OverdriveClient.culling().shouldHideEntity(entity, box, camX, camY, camZ, this.affectedByCulling(entity));
        } catch (RuntimeException e) {
            SafeHook.report("entity culling", e);
            return true;
        }
    }
}
