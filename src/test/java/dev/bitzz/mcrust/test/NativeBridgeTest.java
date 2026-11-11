package dev.bitzz.mcrust.test;

import dev.bitzz.mcrust.nativebridge.NativeBridge;
import dev.bitzz.mcrust.nativebridge.NativeLoader;
import dev.bitzz.mcrust.optimization.ChunkMesherBridge;
import dev.bitzz.mcrust.optimization.FrustumCullingBridge;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class NativeBridgeTest {

    @BeforeAll
    public static void setup() {
        boolean loaded = NativeLoader.loadLibrary();
        assertTrue(loaded, "Native library must load successfully");
        NativeBridge.initialize();
        assertTrue(NativeBridge.isAvailable(), "NativeBridge symbols must link via Panama FFM");
    }

    @Test
    public void testApiVersion() {
        assertEquals(100, NativeBridge.getApiVersion(), "API version must match 100");
    }

    @Test
    public void testVec3Dot() {
        float dot = NativeBridge.vec3Dot(1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f);
        assertEquals(32.0f, dot, 1e-4f, "vec3Dot must compute correct dot product");
    }

    @Test
    public void testMeshChunkSection() {
        byte[] voxelGrid = new byte[ChunkMesherBridge.SECTION_BLOCKS];
        voxelGrid[1 * 256 + 1 * 16 + 1] = 1; // 1 solid block in section
        byte[] outVertices = new byte[4096];
        int vertices = ChunkMesherBridge.meshSection(voxelGrid, outVertices);
        assertEquals(36, vertices, "Single isolated block must produce 36 vertices (6 quads)");
    }

    @Test
    public void testFrustumCullingBatch() {
        float[] planes = new float[24];
        planes[0] = 1.0f; planes[3] = 10.0f;
        planes[4] = -1.0f; planes[7] = 10.0f;
        planes[9] = 1.0f; planes[11] = 10.0f;
        planes[13] = -1.0f; planes[15] = 10.0f;
        planes[18] = 1.0f; planes[19] = 10.0f;
        planes[22] = -1.0f; planes[23] = 10.0f;

        float[] boxes = new float[]{
                -1.0f, -1.0f, -1.0f, 1.0f, 1.0f, 1.0f, // inside frustum
                20.0f, 20.0f, 20.0f, 22.0f, 22.0f, 22.0f // outside frustum
        };
        byte[] visibility = new byte[1];
        int visible = FrustumCullingBridge.cullAabbs(planes, boxes, visibility);
        assertEquals(1, visible, "Only 1 box should be visible inside frustum");
        assertEquals(1, visibility[0] & 1, "First box bit must be set to 1");
    }
}
