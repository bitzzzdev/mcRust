package dev.bitzz.mcrust.optimization;

import dev.bitzz.mcrust.nativebridge.NativeBridge;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

public class FrustumCullingBridge {
    private static final int PLANE_SIZE_BYTES = 16; // 3 floats normal + 1 float distance
    private static final int AABB_SIZE_BYTES = 24;  // 6 floats

    public static boolean isAvailable() {
        return NativeBridge.isAvailable();
    }

    public static int cullAabbs(float[] planes, float[] boxes, byte[] visibilityOut) {
        if (!NativeBridge.isAvailable() || boxes.length == 0) {
            return -1;
        }

        int count = boxes.length / 6;
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment planesSeg = arena.allocate(6 * PLANE_SIZE_BYTES);
            for (int i = 0; i < 6; i++) {
                long offset = (long) i * PLANE_SIZE_BYTES;
                planesSeg.set(ValueLayout.JAVA_FLOAT, offset, planes[i * 4]);
                planesSeg.set(ValueLayout.JAVA_FLOAT, offset + 4, planes[i * 4 + 1]);
                planesSeg.set(ValueLayout.JAVA_FLOAT, offset + 8, planes[i * 4 + 2]);
                planesSeg.set(ValueLayout.JAVA_FLOAT, offset + 12, planes[i * 4 + 3]);
            }

            MemorySegment boxesSeg = arena.allocate((long) count * AABB_SIZE_BYTES);
            for (int i = 0; i < count; i++) {
                long offset = (long) i * AABB_SIZE_BYTES;
                for (int j = 0; j < 6; j++) {
                    boxesSeg.set(ValueLayout.JAVA_FLOAT, offset + ((long) j * 4), boxes[i * 6 + j]);
                }
            }

            int visLen = (count + 7) / 8;
            MemorySegment visSeg = arena.allocate(visLen);

            int visible = NativeBridge.cullAabbBatch(planesSeg, boxesSeg, count, visSeg);
            if (visible >= 0) {
                MemorySegment.copy(visSeg, ValueLayout.JAVA_BYTE, 0, visibilityOut, 0, Math.min(visLen, visibilityOut.length));
            }
            return visible;
        }
    }
}
