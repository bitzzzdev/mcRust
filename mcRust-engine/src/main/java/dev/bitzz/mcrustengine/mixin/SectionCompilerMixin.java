package dev.bitzz.mcrustengine.mixin;

import dev.bitzz.mcrustengine.optimization.ChunkMesherBridge;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void onInit(CallbackInfo ci) {
        if (ChunkMesherBridge.isAvailable()) {
            // Native chunk mesher bridge active for section compilation
        }
    }
}
