package dev.bitzz.mcrust.optimization;

import dev.bitzz.mcrust.nativebridge.NativeBridge;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

public class ChunkMesherBridge {
    public static final int SECTION_BLOCKS = 4096;
    public static final int VERTEX_STRIDE_BYTES = 12; // 3 pos + 1 norm + 4 uv + 2 block + 2 light
    public static final int MAX_SECTION_VERTICES = 4096 * 6 * 6; // Max theoretical vertices

    private static final ThreadLocal<Arena> THREAD_ARENA = ThreadLocal.withInitial(Arena::ofConfined);

    public static boolean isAvailable() {
        return NativeBridge.isAvailable();
    }

    public static int meshSection(byte[] voxelGrid, byte[] outVertices) {
        if (!NativeBridge.isAvailable()) {
            return -1;
        }

        Arena arena = THREAD_ARENA.get();
        MemorySegment inSegment = arena.allocate(SECTION_BLOCKS);
        MemorySegment.copy(voxelGrid, 0, inSegment, ValueLayout.JAVA_BYTE, 0, SECTION_BLOCKS);

        MemorySegment outSegment = arena.allocate(outVertices.length);
        int vertexCount = NativeBridge.meshChunkSection(inSegment, outSegment, outVertices.length / VERTEX_STRIDE_BYTES);

        if (vertexCount > 0) {
            int bytesToCopy = Math.min(vertexCount * VERTEX_STRIDE_BYTES, outVertices.length);
            MemorySegment.copy(outSegment, ValueLayout.JAVA_BYTE, 0, outVertices, 0, bytesToCopy);
        }

        return vertexCount;
    }
}
