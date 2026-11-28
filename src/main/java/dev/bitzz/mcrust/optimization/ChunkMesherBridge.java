package dev.bitzz.mcrust.optimization;

import dev.bitzz.mcrust.nativebridge.NativeBridge;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.HashSet;
import java.util.Set;

public class ChunkMesherBridge {
    public static final int SECTION_BLOCKS = 4096;
    public static final int VERTEX_STRIDE_BYTES = 12; // 3 pos + 1 norm + 4 uv + 2 block + 2 light
    public static final int MAX_SECTION_VERTICES = 4096 * 6 * 6; // Max theoretical vertices
    public static final int LEAF_MASK_BYTES = 32; // 256-bit mask, one bit per block id

    /** Block ids known to be leaf blocks. Populated by the mod during initialization. */
    private static final Set<Byte> LEAF_BLOCK_IDS = new HashSet<>();

    /** Persistent output segment reused across section meshing calls (Horizon-style vertex arena). */
    private static final MemorySegment OUT_SEGMENT;

    static {
        OUT_SEGMENT = Arena.global().allocate((long) MAX_SECTION_VERTICES * VERTEX_STRIDE_BYTES);
    }

    /** Register a block id as a leaf so the native mesher can cull faces between leaves. */
    public static void registerLeafBlockId(byte blockId) {
        LEAF_BLOCK_IDS.add(blockId);
    }

    public static boolean isAvailable() {
        return NativeBridge.isAvailable();
    }

    /**
     * Builds a 256-bit leaf mask from the voxel grid: bit {@code blockId} is set
     * when that id appears in the grid and is registered as a leaf. Block ids that
     * never appear in this section contribute no bits, keeping the mask sparse and
     * cheap to compute.
     */
    private static byte[] computeLeafMask(byte[] voxelGrid) {
        if (LEAF_BLOCK_IDS.isEmpty()) {
            return new byte[LEAF_MASK_BYTES];
        }
        byte[] mask = new byte[LEAF_MASK_BYTES];
        for (int i = 0; i < voxelGrid.length; i++) {
            byte id = voxelGrid[i];
            if (LEAF_BLOCK_IDS.contains(id)) {
                mask[id >> 3] |= (byte) (1 << (id & 7));
            }
        }
        return mask;
    }

    public static int meshSection(byte[] voxelGrid, byte[] outVertices) {
        if (!NativeBridge.isAvailable()) {
            return -1;
        }

        byte[] leafMask = computeLeafMask(voxelGrid);

        try (Arena arena = Arena.ofConfined()) {
            MemorySegment inSegment = arena.allocate(SECTION_BLOCKS);
            MemorySegment.copy(voxelGrid, 0, inSegment, ValueLayout.JAVA_BYTE, 0, SECTION_BLOCKS);

            MemorySegment maskSegment = arena.allocate(LEAF_MASK_BYTES);
            MemorySegment.copy(leafMask, 0, maskSegment, ValueLayout.JAVA_BYTE, 0, LEAF_MASK_BYTES);

            int vertexCount = NativeBridge.meshChunkSection(
                    inSegment, maskSegment, OUT_SEGMENT, outVertices.length / VERTEX_STRIDE_BYTES);

            if (vertexCount > 0) {
                int bytesToCopy = Math.min(vertexCount * VERTEX_STRIDE_BYTES, outVertices.length);
                MemorySegment.copy(OUT_SEGMENT, ValueLayout.JAVA_BYTE, 0, outVertices, 0, bytesToCopy);
            }

            return vertexCount;
        }
    }
}
