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

### Performance
- Native mesher leaf culling (adapted from Horizon): 256-bit leaf mask passed through Panama FFM; interior leaf blocks surrounded by non-air on all six sides are skipped entirely, avoiding six neighbour lookups per leaf and emitting no faces.
- Persistent native vertex arena (adapted from Horizon): `Arena.global()` output segment reused across section meshing calls instead of allocating a confined arena per section, eliminating per-section native allocation overhead.
- SSE2-accelerated solid-block detection (beyond Horizon): each X row of 16 blocks loaded with one `_mm_loadu_si128` and compared with `_mm_cmpeq_epi8`; solid blocks processed via bitmask iteration, skipping air blocks in batches.
- Client-side block entity idle tick skipping (adapted from Horizon): mixin on `BlockEntity.tick()` cancels the tick when no player is within 64 blocks; server-side behaviour unaffected (client environment only). Position read via `BlockEntity.getPos()`.
- Client-side particle idle tick skipping (adapted from Horizon): mixin on `Particle.tick()` cancels the tick when no player is within 64 blocks, reducing per-frame work in particle-heavy areas.
- Vanilla-compatible benchmark datapack: `src/main/data/mcrust/data/mcrust/functions/` provides `/function mcrust:benchmark_start`, `/function mcrust:benchmark_stop`, and per-tick fixed-path movement, so controlled FPS tests can run on vanilla Minecraft too. Standalone datapack also available under `datapacks/mcrust_benchmark/`.

### Fixed
- FPS benchmark crash when player disconnects mid-session: `BenchmarkSession.finish()` now guards `client.player != null` before sending the completion chat message.
- FPS benchmark command compilation for Minecraft 26.3: `ClientCommands.literal` (not `ClientCommandManager`), `Minecraft.getFps()` (not `getCurrentFps()`), `gameDirectory.toPath().resolve()` (not `File.resolve()`).
- Client-only mixins now live in the `client` section of `mcrust.mixins.json`, so installing the mod on a dedicated server no longer attempts to load client rendering classes.
- The frustum plane cache refreshes when vanilla `Frustum.set(Frustum)` swaps in another frustum's matrix, preventing stale-plane culling verdicts after frustum reuse.
- `FrustumCullingBridge` copies plane and box arrays to native memory with bulk `MemorySegment.copy` instead of per-float writes.
- Replaced unbounded thread-local Arena allocation with scoped `Arena.ofConfined()` in `ChunkMesherBridge` to prevent off-heap memory accumulation.
- Panama FFM downcall handle return type alignment for `mcrust_init` in `NativeBridge`.
- Upgraded Gradle distribution from 9.4.1 to 9.8.1 to satisfy Loom 1.19.4 requirements.
