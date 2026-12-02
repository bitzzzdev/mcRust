# Building mcRust from Source

## Prerequisites

- **JDK 25** (Temurin or OpenJDK)
- **Rust stable toolchain** with Cargo
- **Gradle 9.4+** (or use the included `gradlew` wrapper)

## Step 1: Compile the Native Rust Library

```bash
cd mcrust-native
cargo test
cargo build --release
```

This produces `libmcrust_native.so` in `mcrust-native/target/release/`.

## Step 2: Copy the Native Library to Mod Resources

Copy the compiled shared library to the appropriate platform directory:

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

## Step 3: Build Both Mod JARs

```bash
./gradlew build
```

This produces both JAR files:

| JAR | Location | Purpose |
|---|---|---|
| `mcRust-engine-0.1.0.jar` | `mcRust-engine/build/libs/` | Native engine: Panama FFM bridge, SIMD chunk meshing, batched entity culling |
| `mcRust-tester-0.1.0.jar` | `mcRust-tester/build/libs/` | Benchmark client: `/mcrust benchmark` commands |

Install both for full functionality, or install only `mcRust-engine` if you just want native optimizations without the benchmark command.

## CI/CD

GitHub Actions (`.github/workflows/build.yml`) automatically builds and tests both native Rust and Java/Fabric components on every push to `dev` or `prod`.
