package dev.bitzz.mcrust.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes the protected culling hooks of {@link EntityRenderer} so the native
 * batched culling pre-pass can replicate the exact vanilla per-entity test:
 * which entities bypass culling and which box the vanilla frustum test uses.
 */
@Mixin(EntityRenderer.class)
public interface EntityRendererInvoker {

    @Invoker("affectedByCulling")
    boolean mcRust$affectedByCulling(Entity entity);

    @Invoker("getBoundingBoxForCulling")
    AABB mcRust$getBoundingBoxForCulling(Entity entity, float partialTick);
}
