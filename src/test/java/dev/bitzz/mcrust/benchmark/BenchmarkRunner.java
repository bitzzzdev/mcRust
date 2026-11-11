package dev.bitzz.mcrust.benchmark;

import dev.bitzz.mcrust.nativebridge.NativeBridge;
import dev.bitzz.mcrust.nativebridge.NativeLoader;
import dev.bitzz.mcrust.optimization.ChunkMesherBridge;
import dev.bitzz.mcrust.optimization.FrustumCullingBridge;

import java.util.Random;

public class BenchmarkRunner {

    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println("            mcRust Performance Benchmark         ");
        System.out.println("=================================================");

        boolean loaded = NativeLoader.loadLibrary();
        if (!loaded) {
            System.err.println("Native library failed to load. Aborting benchmark.");
            return;
        }
        NativeBridge.initialize();

        System.out.println("Operating System: " + System.getProperty("os.name") + " (" + System.getProperty("os.arch") + ")");
        System.out.println("Java Runtime: " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
        System.out.println("Native Engine Version: " + NativeBridge.getApiVersion());
        System.out.println();

        runMathBenchmark();
        runCullingBenchmark();
        runChunkMesherBenchmark();

        System.out.println("=================================================");
        System.out.println("        Benchmark Run Completed Successfully     ");
        System.out.println("=================================================");
    }

    private static void runMathBenchmark() {
        System.out.println("--- 1. Vector Math & Panama FFM Call Latency ---");
        int iterations = 1_000_000;

        // Warmup
        float sum = 0.0f;
        for (int i = 0; i < 50_000; i++) {
            sum += NativeBridge.vec3Dot((float) i, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f);
        }

        long start = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            sum += NativeBridge.vec3Dot((float) i, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f);
        }
        long durationNs = System.nanoTime() - start;
        double avgNs = (double) durationNs / iterations;

        System.out.printf("Executed %,d calls in %.2f ms%n", iterations, durationNs / 1_000_000.0);
        System.out.printf("Average Call Latency: %.2f ns/call%n", avgNs);
        System.out.println();
    }

    private static void runCullingBenchmark() {
        System.out.println("--- 2. Batched Frustum Culling Benchmark ---");
        int entityCount = 10_000;
        int batches = 500;

        float[] planes = new float[24];
        // Standard perspective frustum planes (normalized)
        planes[0] = 1.0f; planes[3] = 50.0f;
        planes[4] = -1.0f; planes[7] = 50.0f;
        planes[9] = 1.0f; planes[11] = 50.0f;
        planes[13] = -1.0f; planes[15] = 50.0f;
        planes[18] = 1.0f; planes[19] = 100.0f;
        planes[22] = -1.0f; planes[23] = 100.0f;

        float[] boxes = new float[entityCount * 6];
        Random rng = new Random(42);
        for (int i = 0; i < entityCount; i++) {
            float x = (rng.nextFloat() - 0.5f) * 120.0f;
            float y = (rng.nextFloat() - 0.5f) * 120.0f;
            float z = (rng.nextFloat() - 0.5f) * 120.0f;
            boxes[i * 6] = x - 0.5f;
            boxes[i * 6 + 1] = y;
            boxes[i * 6 + 2] = z - 0.5f;
            boxes[i * 6 + 3] = x + 0.5f;
            boxes[i * 6 + 4] = y + 1.8f;
            boxes[i * 6 + 5] = z + 0.5f;
        }

        byte[] visibility = new byte[(entityCount + 7) / 8];

        // Warmup
        for (int b = 0; b < 50; b++) {
            FrustumCullingBridge.cullAabbs(planes, boxes, visibility);
        }

        long start = System.nanoTime();
        int totalVisible = 0;
        for (int b = 0; b < batches; b++) {
            totalVisible += FrustumCullingBridge.cullAabbs(planes, boxes, visibility);
        }
        long durationNs = System.nanoTime() - start;

        long totalEntitiesTested = (long) entityCount * batches;
        double throughputMillionsPerSec = ((double) totalEntitiesTested / (durationNs / 1_000_000_000.0)) / 1_000_000.0;
        double avgBatchTimeMs = (durationNs / 1_000_000.0) / batches;

        System.out.printf("Tested %,d entities across %d batches in %.2f ms%n", totalEntitiesTested, batches, durationNs / 1_000_000.0);
        System.out.printf("Time per 10,000 Entity Batch: %.2f ms%n", avgBatchTimeMs);
        System.out.printf("Culling Throughput: %.2f million bounding boxes/sec%n", throughputMillionsPerSec);
        System.out.println();
    }

    private static void runChunkMesherBenchmark() {
        System.out.println("--- 3. SIMD Greedy Chunk Mesher Benchmark ---");
        int iterations = 1_000;
        byte[] voxelGrid = new byte[ChunkMesherBridge.SECTION_BLOCKS];

        // Generate synthetic terrain chunk section with caves and stone layers
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int idx = y * 256 + z * 16 + x;
                    if (y < 8 && ((x + z) % 3 != 0)) {
                        voxelGrid[idx] = (byte) 1; // Stone
                    } else if (y == 8) {
                        voxelGrid[idx] = (byte) 2; // Grass
                    } else {
                        voxelGrid[idx] = (byte) 0; // Air
                    }
                }
            }
        }

        byte[] outVertices = new byte[ChunkMesherBridge.MAX_SECTION_VERTICES * ChunkMesherBridge.VERTEX_STRIDE_BYTES];

        // Warmup
        for (int i = 0; i < 50; i++) {
            ChunkMesherBridge.meshSection(voxelGrid, outVertices);
        }

        long start = System.nanoTime();
        int verticesGenerated = 0;
        for (int i = 0; i < iterations; i++) {
            verticesGenerated = ChunkMesherBridge.meshSection(voxelGrid, outVertices);
        }
        long durationNs = System.nanoTime() - start;

        double avgMs = (durationNs / 1_000_000.0) / iterations;
        double throughputSectionsPerSec = (double) iterations / (durationNs / 1_000_000_000.0);

        System.out.printf("Meshed %,d chunk sections in %.2f ms%n", iterations, durationNs / 1_000_000.0);
        System.out.printf("Average Time per 16x16x16 Section: %.3f ms%n", avgMs);
        System.out.printf("Meshing Throughput: %,.0f sections/sec%n", throughputSectionsPerSec);
        System.out.printf("Vertices Generated per Section: %,d%n", verticesGenerated);
        System.out.println();
    }
}
