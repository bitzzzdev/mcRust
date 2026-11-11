package dev.bitzz.mcrust.mixin;

import dev.bitzz.mcrust.optimization.FrustumCullingBridge;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Frustum.class)
public abstract class FrustumIntersectionMixin {

    @Inject(method = "<init>*", at = @At("RETURN"))
    private void onInit(CallbackInfo ci) {
        if (FrustumCullingBridge.isAvailable()) {
            // Hook verified for Frustum under Minecraft 26.3
        }
    }
}
