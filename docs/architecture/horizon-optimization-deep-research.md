# Deep Research: Horizon Optimization Architecture and mcRust

## Executive Summary

Horizon is a ground-up reimplementation of Minecraft: Java Edition 26.3 written in Rust. It eliminates the Java Virtual Machine (JVM) entirely, replacing the game loop, memory management, chunk meshing, and rendering pipelines with native Rust equivalents.

mcRust adapts the architectural lessons of Horizon into an unobfuscated Fabric mod for Minecraft 26.3. Rather than running as a detached launcher or independent client, mcRust offloads the heaviest CPU and GC bottlenecks of Minecraft Java to native Rust via Java 25 Project Panama (Foreign Function & Memory API).

---

## Horizon Analysis: How Horizon Achieves Extreme Performance

### 1. Memory Subsystem and Zero Garbage Collection
In standard Minecraft Java, thousands of temporary objects are allocated every second:
- `BlockPos` objects during neighbor checks and pathfinding
- `Vector3f` and `AABB` instances during collision detection
- Compound NBT tags during entity serialization and world loading
- Quad/vertex builders during chunk tessellation

These short-lived allocations create heavy pressure on the JVM garbage collector (ZGC or G1GC), resulting in micro-stutters and frame drops.

Horizon resolves this at compile-time:
- Rust RAII manages all allocations deterministically.
- `libmimalloc-sys` acts as the global allocator, maintaining thread-local memory pools that eliminate cross-thread lock contention.
- Flat arrays and bitpacked primitives eliminate object pointer overhead.

### 2. Multi-Threaded SIMD Chunk Mesher
Horizon's `horizon-client-render` splits chunk sections (16x16x16 blocks) into contiguous voxel grids.
- Greedy Meshing: Instead of generating two triangles for every single exposed block face, Horizon sweeps along each coordinate plane and merges coplanar, adjacent faces sharing identical textures and light values into single large quads.
- Vertex Packing: Vertex coordinates, normal indices, and light values are bitpacked into 16-byte structs.
- Parallel Scheduling: Rayon task pools mesh dirty chunk sections concurrently, directly writing to GPU-mapped buffers.

### 3. Modern Graphics API Layer (wgpu)
- Horizon targets `wgpu` (Vulkan, Metal, DirectX 12) rather than OpenGL.
- Command buffers are recorded in parallel across CPU cores.
- Horizon uses indirect rendering (`DrawIndexedIndirect`) and GPU frustum/occlusion culling, shifting visibility calculations from the CPU to the GPU.

---

## mcRust Implementation: Bringing Native Speed to a Fabric Mod

Horizon operates outside the JVM. A Fabric mod runs inside the JVM alongside Minecraft. Bridging Java and Rust inside a mod requires solving three fundamental challenges:

### Challenge 1: The FFI Boundary Overhead
Crossing between Java and native code incurs a cost (20 to 80 nanoseconds per invocation). If a mod calls a native Rust function for every voxel or entity, the boundary overhead exceeds any native compute savings.

**mcRust Solution: The "Chunky" Native Batching Law**
Native invocations are strictly batched:
- High-volume data sets are passed across the boundary in bulk.
- Chunk meshing is triggered per 16x16x16 section: Java passes the entire section palette and block data in one call, and Rust returns the complete meshed vertex buffer.
- Entity culling is batched: Java passes an array of hundreds of entity bounding boxes in one call, and Rust tests all boxes against the camera frustum using SIMD.

### Challenge 2: Zero-Copy Memory Sharing
Copying data between JVM heap and native buffers adds memory bandwidth overhead and triggers GC.

**mcRust Solution: Project Panama Off-Heap Arenas**
Java 25 provides `java.lang.foreign.Arena` and `MemorySegment`:
- Voxel data and output vertex buffers are allocated off-heap.
- Java passes raw native memory addresses (`MemorySegment.address()`) to Rust.
- Rust reads voxel palettes and writes packed vertex arrays directly to the shared memory segment.
- Zero data copying occurs between Java and Rust.

### Challenge 3: Platform Compatibility and Packaging
A native mod must run across Linux, Windows, and macOS architectures.

**mcRust Solution: Embedded Dynamic Libraries**
- The Rust crate (`mcrust-native`) compiles to `.so`, `.dll`, and `.dylib` dynamic libraries.
- The libraries are bundled within the mod jar under `natives/<os>-<arch>/`.
- At startup, `NativeLoader` detects the operating system and architecture, extracts the matching native library to a temporary cache, and links it via `Linker.nativeLinker()`.
- If native loading fails or `--enable-native-access` is blocked, mcRust gracefully falls back to vanilla rendering pipelines without crashing.
