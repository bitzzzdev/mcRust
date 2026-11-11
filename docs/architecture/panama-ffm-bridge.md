# Project Panama Foreign Function & Memory (FFM) Bridge

## Overview

Minecraft 26.3 targets **Java 25**. Java 25 provides a mature, standardized Foreign Function & Memory API in package `java.lang.foreign`. mcRust uses Panama FFM instead of legacy Java Native Interface (JNI).

---

## Comparison: Panama FFM vs Legacy JNI

| Feature | Legacy JNI | Java 25 Panama FFM |
|---|---|---|
| **C/C++ Header Files** | Required (`jni.h`, javah generated headers) | Not required. Directly calls C ABI exports. |
| **Call Latency** | High (50 to 200 ns) with JNIEnv overhead | Near-zero (JIT inlines downcall handles directly) |
| **Memory Management** | JNI Local/Global references, manual byte array pins | Structured `Arena` and `MemorySegment` |
| **Safety** | High risk of JVM segmentation faults on dangling pointers | Safe lifetime bounds checked by Arena scope |
| **Rust Integration** | Requires `jni-rs` crate and JNIEnv wrappers | Plain `#[no_mangle] pub extern "C"` functions |

---

## Memory Architecture

### 1. Off-Heap MemorySegments
mcRust allocates off-heap memory using `Arena.ofConfined()` or `Arena.ofShared()`:

```java
Arena arena = Arena.ofShared();
MemorySegment voxelBuffer = arena.allocate(4096); // 16x16x16 voxel indices
MemorySegment vertexBuffer = arena.allocate(MAX_SECTION_VERTICES * VERTEX_SIZE_BYTES);
```

### 2. Method Handle Linkage
The native downcall handle is linked via `Linker.nativeLinker()`:

```java
Linker linker = Linker.nativeLinker();
MethodHandle meshSectionHandle = linker.downcallHandle(
    nativeSymbolAddress,
    FunctionDescriptor.of(
        ValueLayout.JAVA_INT,      // return: vertex count
        ValueLayout.ADDRESS,       // arg0: pointer to voxel input buffer
        ValueLayout.ADDRESS,       // arg1: pointer to vertex output buffer
        ValueLayout.JAVA_INT       // arg2: max vertex capacity
    )
);
```

### 3. Rust Native Side Implementation
In `mcrust-native`, the corresponding function has signature:

```rust
#[no_mangle]
pub unsafe extern "C" fn mcrust_mesh_chunk_section(
    voxels_ptr: *const u8,
    vertex_out_ptr: *mut u8,
    max_vertices: i32,
) -> i32 {
    // Process 4096 voxels with SIMD greedy mesher
    // Write packed vertex structs to vertex_out_ptr
    // Return generated vertex count
}
```

---

## Graceful Fallback Strategy

When running in restricted environments where `--enable-native-access=ALL-UNNAMED` is not permitted or the native binary is missing for an unsupported architecture, `NativeBridge.isAvailable()` returns `false`.

In this scenario:
- Chunk meshing falls back to vanilla Fabric / Minecraft `SectionCompiler`.
- Frustum culling falls back to vanilla CPU bounding box checks.
- The game launches normally without crashing.
