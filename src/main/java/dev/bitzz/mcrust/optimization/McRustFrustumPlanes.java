package dev.bitzz.mcrust.optimization;

/**
 * Duck interface implemented on {@code net.minecraft.client.renderer.culling.Frustum}
 * through {@code FrustumIntersectionMixin}. It exposes the six normalized frustum
 * planes extracted from the combined view-projection matrix so that native batched
 * culling can run on exactly the same plane data vanilla uses.
 *
 * <p>Plane layout matches {@link FrustumCullingBridge#cullAabbs}: six planes of
 * four floats each (nx, ny, nz, d), stored world space with the camera at the
 * origin. Callers convert axis-aligned boxes to camera-relative coordinates
 * before testing.
 */
public interface McRustFrustumPlanes {

    /**
     * Returns true when the cached plane set is valid for the current
     * combined matrix.
     */
    boolean mcRust$hasValidPlanes();

    /**
     * Returns the cached plane array, 24 floats total, or a zero-filled array
     * when {@link #mcRust$hasValidPlanes()} is false.
     */
    float[] mcRust$getPlanes();
}
