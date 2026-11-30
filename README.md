# mcRust

mcRust is a native-accelerated Fabric performance mod for Minecraft: Java Edition 26.3 (Wilderness Bound). It offloads heavy chunk meshing and entity frustum culling from the Java Virtual Machine to native Rust using Java 25 Project Panama (Foreign Function & Memory API).

Inspired by the zero-GC and parallel meshing principles of the Horizon project (`horizon-rust/horizon`), mcRust brings native execution speeds to the standard Fabric modding ecosystem without requiring an external launcher or standalone client.

---

## Architectural Highlights

- **Off-Heap Zero-Copy Memory**: Voxel palette buffers and vertex buffers are shared directly between the JVM and Rust using Project Panama `Arena` and `MemorySegment`.
- **Native Leaf Culling**: 256-bit leaf mask passed through Panama FFM; interior leaf blocks surrounded by non-air on all six sides are skipped entirely, avoiding six neighbour lookups per leaf and emitting no faces. Adapted from Horizon's mesher leaf culling.
- **Persistent Native Vertex Arena**: `Arena.global()` output segment reused across section meshing calls instead of allocating a confined arena per section, eliminating per-section native allocation overhead. Adapted from Horizon's vertex arena.
- **SSE2-Accelerated Solid-Block Detection**: Each X row of 16 blocks loaded with one `_mm_loadu_si128` and compared against zero with `_mm_cmpeq_epi8`; solid blocks processed via bitmask iteration, skipping air blocks in batches. Beyond-Horizon optimization.
- **Batched SIMD Frustum Culling**: Evaluates hundreds of entity bounding boxes simultaneously against camera frustum planes in Rust using SIMD instructions.
- **Frame-Level Entity Pre-Culling**: Every frame, mcRust collects all renderable entity culling boxes and tests them in one native batch call before vanilla runs its per-entity loop. Entities whose vanilla verdict is already decided are skipped; anything ambiguous falls through to vanilla. See `docs/architecture/native-entity-culling.md`.
- **Client-Side Particle Idle Tick Skipping**: Mixin on `Particle.tick()` cancels the tick when no player is within 64 blocks, reducing per-frame work in particle-heavy areas. Adapted from Horizon's particle optimisation.
- **Low-Latency Allocator**: Uses `mimalloc` in native worker threads to avoid memory fragmentation and lock contention.
- **Graceful Fallback**: If native access is restricted or unsupported, mcRust automatically reverts to vanilla Minecraft rendering pipelines without crashing.
- **Benchmark Mod**: `/mcrust benchmark` commands provide timed FPS testing with per-tick FPS sampling, native engine toggle, culling toggle, meshing toggle, and CSV output to `config/mcrust/benchmark-&lt;timestamp&gt;.csv` for A/B comparison across configurations.
- **Vanilla-Compatible Benchmark Datapack**: `datapacks/mcrust_benchmark/` provides `/function mcrust:benchmark_start`, `/function mcrust:benchmark_stop`, and per-tick fixed-path movement (+0.5 blocks/X per tick) with tick counting. Use it on vanilla Minecraft for cross-configuration FPS comparison.

---

## Technical Specifications

| Component | Target Version |
|---|---|
| Minecraft | 26.3 (Wilderness Bound, Unobfuscated) |
| Fabric Loader | 0.20.1 |
| Fabric Loom | 1.19.4 (`net.fabricmc.fabric-loom`) |
| Fabric API | 0.165.2+26.3 |
| Java Runtime | Java 25 (Temurin or OpenJDK) |
| Gradle | 9.8.1 (required by Loom 1.19.4) |
| Native Rust Core | Rust 2021 / 2024 edition |

---

### Vanilla-Compatible Benchmark Datapack

Run the same controlled path test on vanilla Minecraft (no mod required):

1. Copy `datapacks/mcrust_benchmark/` into your world's `datapacks/` folder.
2. Reload datapacks (`/reload`) or restart the world.
3. Stand where you want the benchmark to begin and run `/function mcrust:benchmark_start`.
4. The player moves +0.5 blocks along X each tick (same fixed path as before).
5. Run `/function mcrust:benchmark_stop` to end and see the tick count.

Compare results across vanilla, modded, and Vulkan configurations using the same world seed and starting area.

### Benchmark Results

mcRust performance varies significantly by graphics API. Benchmarks ran for 30 seconds (600 ticks) on a fixed path:

| Configuration | Avg FPS | Min | Max | vs Vanilla Same API |
|---|---|---|---|---|
| mods+vulkan | 51.39 | 36 | 60 | +23% |
| nomods+vulkan | 41.78 | 34 | 54 | baseline |
| nomods+opengl | 42.11 | 29 | 54 | baseline |
| mods+opengl | 38.86 | 30 | 48 | -7.8% |

**Key finding:** mcRust improves FPS by 23% on Vulkan but reduces FPS by 7.8% on OpenGL. Vanilla performs identically on both APIs (~42 FPS), confirming the difference is caused by mcRust's interaction with each graphics API, not the benchmark methodology.

**Recommendation:** Use mcRust-engine with Vulkan. On OpenGL, vanilla performs better—do not install mcRust-engine if you run OpenGL.

See [docs/architecture/ADR-001-benchmark-results.md](docs/architecture/ADR-001-benchmark-results.md) for the full architecture decision record.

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
This project supports automated builds via GitHub Actions (`.github/workflows/build.yml`) and GitLab CI/CD (`.gitlab-ci.yml`). The pipelines test native Rust crates, stage compiled `.so` binaries, and compile the final Fabric mod jar. Built artifacts are published on every push.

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

3. Build the mod jar:
   ```bash
   ./gradlew build
   ```

---

## Documentation

Detailed technical breakdowns and benchmark results are available in the `docs/` directory:
- [Performance Benchmarks: mcRust vs Vanilla](docs/benchmarks/performance-benchmarks.md)
- [Deep Research: Horizon Optimization Architecture](docs/architecture/horizon-optimization-deep-research.md)
- [Project Panama FFM Bridge Design](docs/architecture/panama-ffm-bridge.md)
- [Native Batched Entity Culling Integration](docs/architecture/native-entity-culling.md)

---

## License and Attribution

Distributed under the mcRust Source-Available and Commercial License. See [LICENSE](LICENSE) for details.

- **Private & Internal Use**: Permitted free of charge for personal and non-commercial development.
- **Public Modifications**: Any public repository or public distribution must provide prominent attribution to Dev Borah (`bitzzdev`) in the repository README and documentation.
- **Commercial Use**: Requires prior written permission. Contact `bitzzdev@gmail.com` for commercial licensing terms.
