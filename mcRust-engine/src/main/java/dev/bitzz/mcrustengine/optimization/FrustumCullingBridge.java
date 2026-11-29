package dev.bitzz.mcrustengine.optimization;

import dev.bitzz.mcrustengine.nativebridge.NativeBridge;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

public class FrustumCullingBridge {
    private static final int PLANE_SIZE_BYTES = 16;
    private static final int AABB_SIZE_BYTES = 24;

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
            MemorySegment.copy(planes, 0, planesSeg, ValueLayout.JAVA_FLOAT, 0, 6 * 4);

            MemorySegment boxesSeg = arena.allocate((long) count * AABB_SIZE_BYTES);
            MemorySegment.copy(boxes, 0, boxesSeg, ValueLayout.JAVA_FLOAT, 0, boxes.length);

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
