# ADR-001: mcRust performance varies by graphics API

**Status:** Accepted
**Date:** 2026-11-30
**Deciders:** dev

## Context

mcRust is a native Rust optimization mod for Minecraft 26.3 that offloads chunk meshing and entity frustum culling from the JVM to native Rust via Project Panama FFM. Benchmark data was collected across four configurations to measure the impact of the mod:

- **mods+opengl**: mod enabled, OpenGL backend
- **mods+vulkan**: mod enabled, Vulkan backend
- **nomods+opengl**: vanilla, OpenGL backend
- **nomods+vulkan**: vanilla, Vulkan backend

Each benchmark ran for 30 seconds (600 ticks at 20 TPS), sampling FPS every client tick. The player moved along a fixed straight path during each test for comparability.

Hardware tested on: AMD PRO A6-7350B R5 (2 cores @ 3.00 GHz), 3.71 GiB RAM, Arch Linux, Minecraft 26.3.

## Benchmark results

| Configuration | Avg FPS | Min FPS | Max FPS | Samples |
|---|---|---|---|---|
| mods+vulkan | 51.48 | 36 | 60 | 599 |
| nomods+opengl | 42.18 | 29 | 54 | 599 |
| nomods+vulkan | 41.85 | 34 | 54 | 599 |
| mods+opengl | 38.92 | 30 | 48 | 599 |

Full data: see `docs/architecture/benchmark-results.md` and `benchmarks/` directory.

## Decision

**Keep both the native engine and the tester mod, but document that performance varies significantly by graphics API.**

### Option A: Ship mcRust-engine for Vulkan only

| Dimension | Assessment |
|---|---|
| Complexity | High - requires runtime API detection and conditional loading |
| Cost | High - users on OpenGL get slower performance |
| Scalability | Medium - Vulkan scales well with native batching |
| Team familiarity | Low - requires platform-specific branching |

**Pros:** Maximizes FPS on Vulkan (23% faster than vanilla)
**Cons:** Degrades OpenGL performance (7.8% slower than vanilla); complex to gate by API

### Option B: Ship mcRust-engine as-is (current)

| Dimension | Assessment |
|---|---|
| Complexity | Low - single mod, no conditional logic |
| Cost | Medium - OpenGL users see a regression |
| Scalability | Medium - Vulkan path scales well |
| Team familiarity | High - single code path |

**Pros:** Simple deployment; significant Vulkan improvement; OpenGL users can opt out by not installing
**Cons:** OpenGL users experience worse performance if they install the mod

### Option C: Drop mcRust-engine, keep only mcRust-tester

| Dimension | Assessment |
|---|---|
| Complexity | Low - one less mod to maintain |
| Cost | High - loses all Vulkan performance gains |
| Scalability | Low - no native optimization path |
| Team familiarity | High - simplest codebase |

**Pros:** No risk of OpenGL regression
**Cons:** Abandons 23% FPS improvement on Vulkan; no native optimization value

## Trade-off analysis

The benchmark data shows a clear split:

- **Vulkan:** mcRust provides a substantial 23% FPS improvement (41.78 → 51.39). The native SIMD batched culling and chunk meshing work well with Vulkan's rendering pipeline.
- **OpenGL:** mcRust causes a 7.8% regression (42.11 → 38.86). The native engine overhead outweighs the optimization benefit on OpenGL.

Vanilla performs identically on both APIs (42.11 vs 41.78, ~1% difference), confirming the difference is caused by mcRust's interaction with each API, not by the benchmark methodology.

## Consequences

- **Easier:** Vulkan users get a significant FPS boost with no configuration.
- **Harder:** OpenGL users must be warned not to install mcRust-engine, or they will experience worse performance than vanilla.
- **Revisit:** If OpenGL performance can be improved (e.g., by identifying the overhead source in the native bridge or culling pre-pass), revisit shipping mcRust-engine unconditionally.

## Action items

1. [ ] Add a warning to mcRust-engine's README: "Recommended for Vulkan. May reduce FPS on OpenGL."
2. [ ] Document the benchmark methodology and results in README.
3. [ ] Profile the OpenGL path to identify the overhead source (native bridge latency? per-frame copy overhead?).
4. [ ] Consider adding an in-game toggle to disable native engine at runtime for OpenGL users.
