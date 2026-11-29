package dev.bitzz.mcrustengine.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityRenderer.class)
public interface EntityRendererInvoker {

    @Invoker("affectedByCulling")
    boolean mcRust$affectedByCulling(Entity entity);

    @Invoker("getBoundingBoxForCulling")
    AABB mcRust$getBoundingBoxForCulling(Entity entity, float partialTick);
}
