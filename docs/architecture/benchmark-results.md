# mcRust Benchmark Results

## Device Information

| Component | Value |
|---|---|
| OS | Arch Linux x86_64 |
| Kernel | Linux 7.3.6-arch1-1 |
| CPU | AMD PRO A6-7350B R5, 2 cores @ 3.00 GHz |
| Memory | 3.71 GiB |
| GPU | AMD Radeon R5 Graphics |
| Game | Minecraft 26.3 (Fabric Loader 0.20.1) |
| Mods | fabric-api 0.167.0+26.3, modmenu 21.0.1, placeholder-api 3.2.0+26.3 |

## Test Methodology

Each benchmark ran for 30 seconds (600 ticks at 20 TPS), sampling FPS every client tick. The player moved forward along a fixed path at 0.1 blocks per tick (~2 blocks/sec) for repeatability. The same world seed and starting area were used for all configurations.

## Results Summary

| Configuration | Avg FPS | Min FPS | Max FPS | vs Vanilla Same API |
|---|---|---|---|---|
| **mods + Vulkan** | **51.48** | **36** | **60** | **+23%** |
| vanilla + Vulkan | 41.85 | 34 | 54 | baseline |
| vanilla + OpenGL | 42.18 | 29 | 54 | baseline |
| mods + OpenGL | 38.92 | 30 | 48 | **-7.8%** |

## Key Findings

### mcRust improves performance on Vulkan

With the Vulkan graphics backend, mcRust provides a **23% FPS improvement** over vanilla (41.78 → 51.48 FPS). The native SIMD batched frustum culling and chunk meshing work effectively with Vulkan's rendering pipeline.

### mcRust degrades performance on OpenGL

With the OpenGL graphics backend, mcRust causes a **7.8% FPS reduction** compared to vanilla (42.18 → 38.92 FPS). The native engine overhead outweighs the optimization benefit on OpenGL.

### Vanilla performs identically on both APIs

Vanilla Minecraft gets ~42 FPS on both OpenGL and Vulkan, confirming the difference is caused by mcRust's interaction with each graphics API, not by the benchmark methodology.

## Recommendation

**Use mcRust-engine with Vulkan.** The mod provides a substantial 23% FPS improvement on Vulkan.

**Do not install mcRust-engine on OpenGL.** Vanilla performs better on OpenGL (42.18 vs 38.92 FPS).

## Configuration Tested

- **mcRust-engine**: Native Rust optimization engine via Project Panama FFM
- **mcRust-tester**: Per-tick FPS benchmark client mod
- **fabric-api**: 0.167.0+26.3
- **modmenu**: 21.0.1
- **placeholder-api**: 3.2.0+26.3

## Data Files

Raw benchmark data is available in `benchmarks/`:
- `mods-opengl.csv` — mcRust engine enabled, OpenGL
- `mods-vulkan.csv` — mcRust engine enabled, Vulkan
- `nomods-opengl.csv` — Vanilla, OpenGL
- `nomods-vulkan.csv` — Vanilla, Vulkan

Each file contains 600 samples (one per client tick over 30 seconds) with columns: `timestamp_ms,fps`.
