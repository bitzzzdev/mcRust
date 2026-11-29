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
- **Client-Side Block Entity Idle Tick Skipping**: Mixin on `BlockEntity.tick()` cancels the tick when no player is within 64 blocks. Server-side behaviour (item transport, mob spawning) is unaffected. Adapted from Horizon's idle block entity optimisation.
- **Client-Side Particle Idle Tick Skipping**: Mixin on `Particle.tick()` cancels the tick when no player is within 64 blocks, reducing per-frame work in particle-heavy areas. Adapted from Horizon's particle optimisation.
- **Low-Latency Allocator**: Uses `mimalloc` in native worker threads to avoid memory fragmentation and lock contention.
- **Graceful Fallback**: If native access is restricted or unsupported, mcRust automatically reverts to vanilla Minecraft rendering pipelines without crashing.
- **Repeatable FPS Benchmark**: `/mcrust fpstest` runs a controlled FPS test (fixed seed, fixed player path, per-tick samples) and writes `config/mcrust/fps-benchmark-<timestamp>.csv`, so results can be compared across configurations such as vanilla, modded, and Vulkan.
- **Vanilla-Compatible Benchmark Datapack**: `datapacks/mcrust_benchmark/` provides `/function mcrust:benchmark_start`, `/function mcrust:benchmark_stop`, and per-tick fixed-path movement (+0.5 blocks/X per tick) with tick counting. Use it on vanilla Minecraft for cross-configuration FPS comparison; the mod's `/mcrust fpstest` adds FPS sampling and CSV export on top of the same controlled path.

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

### Repeatable FPS benchmark (`/mcrust fpstest`)

Run a controlled FPS test so you can compare mcRust against vanilla, other mods, or Vulkan:

1. Create a world using seed `314159265` (the benchmark announces this seed on start).
2. Stand where you want the benchmark to begin and run `/mcrust fpstest`.
3. mcRust moves the player along one fixed path for 30 seconds while sampling FPS, wall-clock time, and coordinates every client tick.
4. Results are written to `config/mcrust/fps-benchmark-<timestamp>.csv`.
5. Run `/mcrust fpstest stop` to end a test early.

Use the same seed and the same starting area for every configuration you compare, so the only variable is the setup under test.

### Vanilla-Compatible Benchmark Datapack

Run the same controlled path test on vanilla Minecraft (no mod required):

1. Copy `datapacks/mcrust_benchmark/` into your world's `datapacks/` folder.
2. Reload datapacks (`/reload`) or restart the world.
3. Stand where you want the benchmark to begin and run `/function mcrust:benchmark_start`.
4. The player moves +0.5 blocks along X each tick (same fixed path as `/mcrust fpstest`).
5. Run `/function mcrust:benchmark_stop` to end and see the tick count.

Compare results across vanilla, modded, and Vulkan configurations using the same world seed and starting area.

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
