package dev.bitzz.mcrust.mixin;

import dev.bitzz.mcrust.nativebridge.NativeBridge;
import dev.bitzz.mcrust.optimization.McRustFrustumPlanes;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Frustum.class)
public abstract class FrustumIntersectionMixin implements McRustFrustumPlanes {

    @Shadow
    private double camX;
    @Shadow
    private double camY;
    @Shadow
    private double camZ;
    @Shadow
    private Matrix4f matrix;

    @Unique
    private final float[] mcRust$planes = new float[24]; // 6 planes * 4 components (nx, ny, nz, d)
    @Unique
    private boolean mcRust$hasPlanes = false;

    @Inject(method = "<init>(Lorg/joml/Matrix4fc;Lorg/joml/Matrix4f;)V", at = @At("RETURN"))
    private void onInit(Matrix4fc projection, Matrix4f view, CallbackInfo ci) {
        mcRust$extractPlanes();
    }

    @Inject(method = "<init>(Lnet/minecraft/client/renderer/culling/Frustum;)V", at = @At("RETURN"))
    private void onInitCopy(Frustum other, CallbackInfo ci) {
        mcRust$extractPlanes();
    }

    @Inject(method = "calculateFrustum(Lorg/joml/Matrix4fc;Lorg/joml/Matrix4f;)V", at = @At("RETURN"))
    private void onCalculateFrustum(Matrix4fc projection, Matrix4f view, CallbackInfo ci) {
        mcRust$extractPlanes();
    }

    @Inject(method = "set(Lnet/minecraft/client/renderer/culling/Frustum;)V", at = @At("RETURN"))
    private void onSet(Frustum other, CallbackInfo ci) {
        mcRust$extractPlanes();
    }

    @Unique
    private void mcRust$extractPlanes() {
        try {
            if (this.matrix == null) {
                return;
            }

            Matrix4f m = this.matrix;

            // Extract 6 frustum planes directly from combined matrix
            // Left: row 4 + row 1
            mcRust$setPlane(0, m.m03() + m.m00(), m.m13() + m.m10(), m.m23() + m.m20(), m.m33() + m.m30());
            // Right: row 4 - row 1
            mcRust$setPlane(1, m.m03() - m.m00(), m.m13() - m.m10(), m.m23() - m.m20(), m.m33() - m.m30());
            // Bottom: row 4 + row 2
            mcRust$setPlane(2, m.m03() + m.m01(), m.m13() + m.m11(), m.m23() + m.m21(), m.m33() + m.m31());
            // Top: row 4 - row 2
            mcRust$setPlane(3, m.m03() - m.m01(), m.m13() - m.m11(), m.m23() - m.m21(), m.m33() - m.m31());
            // Near: row 4 + row 3
            mcRust$setPlane(4, m.m03() + m.m02(), m.m13() + m.m12(), m.m23() + m.m22(), m.m33() + m.m32());
            // Far: row 4 - row 3
            mcRust$setPlane(5, m.m03() - m.m02(), m.m13() - m.m12(), m.m23() - m.m22(), m.m33() - m.m32());

            mcRust$hasPlanes = true;
        } catch (Throwable ignored) {
            mcRust$hasPlanes = false;
        }
    }

    @Unique
    private void mcRust$setPlane(int index, float x, float y, float z, float w) {
        float lenSq = x * x + y * y + z * z;
        if (lenSq > 1e-8f) {
            float invLen = (float) (1.0 / Math.sqrt(lenSq));
            int offset = index * 4;
            this.mcRust$planes[offset] = x * invLen;
            this.mcRust$planes[offset + 1] = y * invLen;
            this.mcRust$planes[offset + 2] = z * invLen;
            this.mcRust$planes[offset + 3] = w * invLen;
        }
    }

    @Override
    public boolean mcRust$hasValidPlanes() {
        return this.mcRust$hasPlanes;
    }

    @Override
    public float[] mcRust$getPlanes() {
        return this.mcRust$planes;
    }

    @Inject(method = "isVisible(Lnet/minecraft/world/phys/AABB;)Z", at = @At("HEAD"), cancellable = true)
    private void onIsVisible(AABB aabb, CallbackInfoReturnable<Boolean> cir) {
        if (!mcRust$hasPlanes) {
            return; // Safe fallback to vanilla
        }

        try {
            float minX = (float) (aabb.minX - this.camX);
            float minY = (float) (aabb.minY - this.camY);
            float minZ = (float) (aabb.minZ - this.camZ);
            float maxX = (float) (aabb.maxX - this.camX);
            float maxY = (float) (aabb.maxY - this.camY);
            float maxZ = (float) (aabb.maxZ - this.camZ);

            // Fast-reject test: if the bounding box is outside any plane, cull immediately
            for (int i = 0; i < 6; i++) {
                int off = i * 4;
                float nx = this.mcRust$planes[off];
                float ny = this.mcRust$planes[off + 1];
                float nz = this.mcRust$planes[off + 2];
                float d = this.mcRust$planes[off + 3];

                float px = (nx > 0.0f) ? maxX : minX;
                float py = (ny > 0.0f) ? maxY : minY;
                float pz = (nz > 0.0f) ? maxZ : minZ;

                if (nx * px + ny * py + nz * pz + d < 0.0f) {
                    cir.setReturnValue(false);
                    return;
                }
            }

            // Visible
            cir.setReturnValue(true);
        } catch (Throwable t) {
            // Graceful fallback: do not cancel, allow vanilla to proceed
        }
    }
}
