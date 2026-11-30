# mcRust

mcRust is a native-accelerated Fabric performance mod for Minecraft: Java Edition 26.3 (Wilderness Bound). It offloads heavy chunk meshing and entity frustum culling from the Java Virtual Machine to native Rust using Java 25 Project Panama (Foreign Function & Memory API).

Inspired by the zero-GC and parallel meshing principles of the Horizon project (`horizon-rust/horizon`), mcRust brings native execution speeds to the standard Fabric modding ecosystem without requiring an external launcher or standalone client.

---

## Architectural Highlights

- **Off-Heap Zero-Copy Memory**: Voxel palette buffers and vertex buffers are shared directly between the JVM and Rust using Project Panama `Arena` and `MemorySegment`.
- **Native Leaf Culling**: 256-bit leaf mask passed through Panama FFM; interior leaf blocks surrounded by non-air on all six sides are skipped entirely, avoiding six neighbour lookups per leaf and emitting no faces. Adapted from Horizon's mesher leaf culling.
- **Persistent Native Vertex Arena**: `Arena.global()` output segment reused across section meshing calls instead of allocating a confined arena per section, eliminating per-section native allocation overhead. Adapted from Horizon's vertex arena.
- **SSE2-Accelerated Solid-Block Detection**: Each X row of 16 blocks loaded with one `_mm_loadu_si128` and compared against zero with `_mm_cmpeq_epi8`; solid blocks processed by bitmask iteration, skipping air blocks in batches. Beyond-Horizon optimization.
- **Batched SIMD Frustum Culling**: Evaluates hundreds of entity bounding boxes simultaneously against camera frustum planes in Rust using SIMD instructions.
- **Frame-Level Entity Pre-Culling**: Every frame, mcRust collects all renderable entity culling boxes and tests them in one native batch call before vanilla runs its per-entity loop. Entities whose vanilla verdict is already decided are skipped; anything ambiguous falls through to vanilla. See `docs/architecture/native-entity-culling.md`.
- **Client-Side Particle Idle Tick Skipping**: Mixin on `Particle.tick()` cancels the tick when no player is within 64 blocks, reducing per-frame work in particle-heavy areas. Adapted from Horizon's particle optimisation.
- **Low-Latency Allocator**: Uses `mimalloc` in native worker threads to avoid memory fragmentation and lock contention.
- **Graceful Fallback**: If native access is restricted or unsupported, mcRust automatically reverts to vanilla Minecraft rendering pipelines without crashing.
- **Benchmark Mod**: `/mcrust benchmark` commands provide timed FPS testing with per-tick FPS sampling, native engine toggle, culling toggle, meshing toggle, and CSV output to `config/mcrust/benchmark-<timestamp>.csv` for A/B comparison across configurations.
- **Vanilla-Compatible Benchmark Datapack**: `datapacks/mcrust_benchmark/` provides `/function mcrust:benchmark_start`, `/function mcrust:benchmark_stop`, and per-tick fixed-path movement (+0.5 blocks/X per tick) with tick counting. Use it on vanilla Minecraft for cross-configuration FPS comparison.

---

## Two Separate Mod JARs

mcRust ships as two independent Fabric mods:

| JAR | Purpose |
|---|---|
| `mcRust-engine-0.1.0.jar` | Native engine: Panama FFM bridge, SIMD chunk meshing, batched entity culling, frustum culling mixins |
| `mcRust-tester-0.1.0.jar` | Benchmark client: `/mcrust benchmark` commands for timed FPS testing with per-tick sampling |

Install both for full functionality, or install only `mcRust-engine` if you just want native optimizations without the benchmark command.

---

## Benchmark Results

mcRust performance varies significantly by graphics API. Benchmarks ran for 30 seconds (600 ticks) on a fixed path on an AMD PRO A6-7350B R5 (2 cores @ 3.00 GHz), 3.71 GiB RAM, Arch Linux:

| Configuration | Avg FPS | Min FPS | Max FPS | vs Vanilla Same API |
|---|---|---|---|---|
| mods+vulkan | 51.48 | 36 | 60 | +23% |
| nomods+vulkan | 41.85 | 34 | 54 | baseline |
| nomods+opengl | 42.18 | 29 | 54 | baseline |
| mods+opengl | 38.92 | 30 | 48 | -7.8% |

**Key finding:** mcRust improves FPS by 23% on Vulkan but reduces FPS by 7.8% on OpenGL. Vanilla performs identically on both APIs (~42 FPS), confirming the difference is caused by mcRust's interaction with each graphics API, not the benchmark methodology.

**Recommendation:** Use `mcRust-engine` with Vulkan. On OpenGL, vanilla performs better—do not install mcRust-engine if you run OpenGL.

See [docs/architecture/ADR-001-benchmark-results.md](docs/architecture/ADR-001-benchmark-results.md) for the full architecture decision record.

See [docs/architecture/benchmark-results.md](docs/architecture/benchmark-results.md) for full benchmark documentation including device specs.

### Benchmark Mod (`/mcrust benchmark`)

Run a timed benchmark with per-tick FPS sampling:

1. Stand where you want the benchmark to begin and run `/mcrust benchmark start <seconds>` (default 30 seconds).
2. mcRust moves the player forward 0.1 blocks per tick along a fixed path and samples FPS every tick.
3. Results are written to `config/mcrust/benchmark-<timestamp>.csv`.
4. Run `/mcrust benchmark stop` to end early, or wait for the duration to complete.
5. Run `/mcrust benchmark status` to check progress.

Compare the CSV across configurations (vanilla, modded, Vulkan, OpenGL) using the same world seed and starting area.

---

## Building

### Automated CI/CD Pipelines

This project supports automated builds via GitHub Actions (`.github/workflows/build.yml`) and GitLab CI/CD (`.gitlab-ci.yml`). The pipelines test native Rust crates, stage compiled `.so` binaries, and compile both Fabric mod jars. Built artifacts are published on every push.

### Local Development Setup

Prerequisites:
- JDK 25
- Rust stable toolchain with Cargo
- Gradle 9.4+

1. Compile the native Rust library:
   ```bash
   cd mcrust-native
   cargo test
   cargo build --release
   ```

2. Copy the compiled shared library to the mod resources:
   ```bash
   # On Linux:
   mkdir -p src/main/resources/natives/linux-x86_64
   cp mcrust-native/target/release/libmcrust_native.so src/main/resources/natives/linux-x86_64/

   # On Windows:
   mkdir src\main\resources\natives\windows-x86_64
   copy mcrust-native\target\release\mcrust_native.dll src\main\resources\natives\windows-x86_64\

   # On macOS:
   mkdir -p src/main/resources/natives/macos-x86_64
   cp mcrust-native/target/release/libmcrust_native.dylib src/main/resources/natives/macos-x86_64/
   ```

3. Build both mod jars:
   ```bash
   ./gradlew build
   ```

This produces `mcRust-engine-0.1.0.jar` and `mcRust-tester-0.1.0.jar` in their respective `build/libs/` directories.

---

## Documentation

Detailed technical breakdowns and benchmark results are available in the `docs/` directory:
- [Benchmark Results](docs/architecture/benchmark-results.md)
- [Architecture Decision Record: Benchmark Results](docs/architecture/ADR-001-benchmark-results.md)
- [Deep Research: Horizon Optimization Architecture](docs/architecture/horizon-optimization-deep-research.md)
- [Project Panama FFM Bridge Design](docs/architecture/panama-ffm-bridge.md)
- [Native Batched Entity Culling Integration](docs/architecture/native-entity-culling.md)

---

## License and Attribution

Distributed under the mcRust Source-Available and Commercial License. See [LICENSE](LICENSE) for details.

- **Private & Internal Use**: Permitted free of charge for personal and non-commercial development.
- **Public Modifications**: Any public repository or public distribution must provide prominent attribution to Dev Borah (`bitzzdev`) in the repository README and documentation.
- **Commercial Use**: Requires prior written permission. Contact `bitzzdev@gmail.com` for commercial licensing terms.
