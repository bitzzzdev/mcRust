package dev.bitzz.mcrust.mixin;

import dev.bitzz.mcrust.optimization.FrameEntityCuller;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks the vanilla entity extraction loop so the native batched culling
 * engine runs on the full entity set once per frame, and lets individual
 * entities skip vanilla culling only when the native verdict is a certain
 * vanilla "outside" verdict.
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private LevelRenderer levelRenderer;

    @Shadow
    private ClientLevel level;

    @Inject(method = "extractVisibleEntities", at = @At("HEAD"))
    private void mcRust$buildBatch(Camera camera, Frustum frustum, DeltaTracker deltaTracker,
                                   LevelRenderState levelRenderState, CallbackInfo ci) {
        try {
            FrameEntityCuller.buildBatch(level, frustum, deltaTracker,
                    this.levelRenderer.entityRenderDispatcher());
        } catch (Throwable ignored) {
            // Native pre-pass must never break vanilla extraction.
        }
    }

    @Inject(method = "isEntityVisible(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDFJ)Z",
            at = @At("HEAD"), cancellable = true)
    private void mcRust$batchCull(Entity entity, Frustum frustum, double dx, double dy, double dz,
                                  float partialTick, long fadeInMillis, CallbackInfoReturnable<Boolean> cir) {
        try {
            if (FrameEntityCuller.isDefinitelyOutside(entity, frustum, this.minecraft, partialTick)) {
                cir.setReturnValue(false);
            }
        } catch (Throwable ignored) {
            // Fall through to vanilla on any unexpected state.
        }
    }
}
