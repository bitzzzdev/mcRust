# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- `/mcrust fpstest` client command: repeatable FPS benchmark that announces a fixed seed, moves the player along one fixed path, samples FPS/timestamp/coordinates every client tick, and writes results to `config/mcrust/fps-benchmark-<timestamp>.csv` so results can be compared across configurations (vanilla, modded, Vulkan, etc.).
- Client initializer (`McRustClient`) registering the `/mcrust fpstest` command and driving the per-tick benchmark loop via `ClientTickEvents.END_CLIENT_TICK`.
- Native batched entity culling pre-pass wired into the Minecraft 26.3 entity extraction loop: all renderable entity culling boxes are tested in one native SIMD batch call per frame instead of one scalar test per entity.
- `LevelExtractorMixin` and `EntityRendererInvoker` mixins that replicate the exact vanilla culling box and partial tick per entity, so a native "outside" verdict can only skip work vanilla would also reject.
- Integration design documentation in `docs/architecture/native-entity-culling.md`.
- Native Rust engine crate (`mcrust-native`) with mimalloc allocator, SIMD greedy chunk mesher, and batched AABB frustum culling.
- Project Panama Foreign Function & Memory (FFM) bridge targeting Java 25 and Minecraft 26.3 Wilderness Bound.
- Dynamic native library unpacker and loader with automatic operating system and CPU architecture detection.
- Bundled pre-compiled Linux x86_64 native library (`libmcrust_native.so`) in mod resources.
- Automated JUnit 5 integration test suite covering Panama FFM linkage, chunk meshing, and frustum culling.
- Automated performance benchmark suite (`BenchmarkRunner`) measuring downcall latency, mesher throughput, and culling speed.
- Empirical performance benchmark documentation (`docs/benchmarks/performance-benchmarks.md`).
- Optimized `FrustumIntersectionMixin` with matrix plane extraction and fast-reject p-vertex bounding box tests.
- GitLab CI/CD pipeline configuration (`.gitlab-ci.yml`) for multi-stage native and mod builds.
- Unobfuscated Fabric 26.3 configuration using Loom 1.19.4, Gradle 9.8.1, and Fabric Loader 0.20.1.
- Mixin integration hooks for `SectionCompiler` and `Frustum`.
- GitHub Actions CI workflow compiling Rust native binaries and Fabric Loom mod jars.
- Technical deep research documenting Horizon optimization mechanics and mcRust native architecture.
- Source-available and commercial licensing terms with public attribution requirements.

### Fixed
- Client-only mixins now live in the `client` section of `mcrust.mixins.json`, so installing the mod on a dedicated server no longer attempts to load client rendering classes.
- The frustum plane cache refreshes when vanilla `Frustum.set(Frustum)` swaps in another frustum's matrix, preventing stale-plane culling verdicts after frustum reuse.
- `FrustumCullingBridge` copies plane and box arrays to native memory with bulk `MemorySegment.copy` instead of per-float writes.
- Replaced unbounded thread-local Arena allocation with scoped `Arena.ofConfined()` in `ChunkMesherBridge` to prevent off-heap memory accumulation.
- Panama FFM downcall handle return type alignment for `mcrust_init` in `NativeBridge`.
- Upgraded Gradle distribution from 9.4.1 to 9.8.1 to satisfy Loom 1.19.4 requirements.
