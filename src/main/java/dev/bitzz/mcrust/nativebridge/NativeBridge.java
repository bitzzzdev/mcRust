package dev.bitzz.mcrust.nativebridge;

import dev.bitzz.mcrust.McRust;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.Optional;

public class NativeBridge {
    private static boolean available = false;
    private static int apiVersion = 0;

    private static MethodHandle handleGetVersion;
    private static MethodHandle handleInit;
    private static MethodHandle handleMeshChunkSection;
    private static MethodHandle handleCullAabbBatch;
    private static MethodHandle handleVec3Dot;

    public static synchronized void initialize() {
        if (!NativeLoader.isLoaded()) {
            available = false;
            return;
        }

        try {
            Linker linker = Linker.nativeLinker();
            SymbolLookup lookup;
            if (NativeLoader.getLoadedLibraryPath() != null) {
                lookup = SymbolLookup.libraryLookup(NativeLoader.getLoadedLibraryPath().toPath(), java.lang.foreign.Arena.global());
            } else {
                lookup = SymbolLookup.loaderLookup();
            }

            Optional<MemorySegment> getVersionSym = lookup.find("mcrust_get_version");
            Optional<MemorySegment> initSym = lookup.find("mcrust_init");
            Optional<MemorySegment> meshSym = lookup.find("mcrust_mesh_chunk_section");
            Optional<MemorySegment> cullSym = lookup.find("mcrust_cull_aabb_batch");
            Optional<MemorySegment> dotSym = lookup.find("mcrust_vec3_dot");

            if (getVersionSym.isPresent() && meshSym.isPresent()) {
                handleGetVersion = linker.downcallHandle(
                        getVersionSym.get(),
                        FunctionDescriptor.of(ValueLayout.JAVA_INT)
                );

                if (initSym.isPresent()) {
                    handleInit = linker.downcallHandle(
                            initSym.get(),
                            FunctionDescriptor.of(ValueLayout.JAVA_INT)
                    );
                    int initRes = (int) handleInit.invokeExact();
                }

                handleMeshChunkSection = linker.downcallHandle(
                        meshSym.get(),
                        FunctionDescriptor.of(
                                ValueLayout.JAVA_INT,
                                ValueLayout.ADDRESS,
                                ValueLayout.ADDRESS,
                                ValueLayout.ADDRESS,
                                ValueLayout.JAVA_INT
                        )
                );

                if (cullSym.isPresent()) {
                    handleCullAabbBatch = linker.downcallHandle(
                            cullSym.get(),
                            FunctionDescriptor.of(
                                    ValueLayout.JAVA_INT,
                                    ValueLayout.ADDRESS,
                                    ValueLayout.ADDRESS,
                                    ValueLayout.JAVA_INT,
                                    ValueLayout.ADDRESS
                            )
                    );
                }

                if (dotSym.isPresent()) {
                    handleVec3Dot = linker.downcallHandle(
                            dotSym.get(),
                            FunctionDescriptor.of(
                                    ValueLayout.JAVA_FLOAT,
                                    ValueLayout.JAVA_FLOAT,
                                    ValueLayout.JAVA_FLOAT,
                                    ValueLayout.JAVA_FLOAT,
                                    ValueLayout.JAVA_FLOAT,
                                    ValueLayout.JAVA_FLOAT,
                                    ValueLayout.JAVA_FLOAT
                            )
                    );
                }

                apiVersion = (int) handleGetVersion.invokeExact();
                available = true;
            } else {
                McRust.LOGGER.warn("Native symbols not located in loaded library.");
                available = false;
            }
        } catch (Throwable t) {
            McRust.LOGGER.warn("Failed to initialize Panama FFM bridge: {}", t.getMessage());
            available = false;
        }
    }

    public static boolean isAvailable() {
        return available;
    }

    public static int getApiVersion() {
        return apiVersion;
    }

    public static int meshChunkSection(MemorySegment voxels, MemorySegment leafMask,
                                       MemorySegment outVertices, int maxVertices) {
        if (!available || handleMeshChunkSection == null) {
            return -1;
        }
        try {
            return (int) handleMeshChunkSection.invokeExact(voxels, leafMask, outVertices, maxVertices);
        } catch (Throwable t) {
            McRust.LOGGER.error("Error executing native meshChunkSection: {}", t.getMessage());
            return -1;
        }
    }

    public static int cullAabbBatch(MemorySegment planes, MemorySegment boxes, int count, MemorySegment visibilityOut) {
        if (!available || handleCullAabbBatch == null) {
            return -1;
        }
        try {
            return (int) handleCullAabbBatch.invokeExact(planes, boxes, count, visibilityOut);
        } catch (Throwable t) {
            McRust.LOGGER.error("Error executing native cullAabbBatch: {}", t.getMessage());
            return -1;
        }
    }

    public static float vec3Dot(float x1, float y1, float z1, float x2, float y2, float z2) {
        if (!available || handleVec3Dot == null) {
            return x1 * x2 + y1 * y2 + z1 * z2;
        }
        try {
            return (float) handleVec3Dot.invokeExact(x1, y1, z1, x2, y2, z2);
        } catch (Throwable t) {
            return x1 * x2 + y1 * y2 + z1 * z2;
        }
    }
}
