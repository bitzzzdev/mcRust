# Contributing to mcRust

Contributions to mcRust are welcome. Because mcRust integrates native Rust binaries with Java 25 via Project Panama, please review these guidelines before submitting changes.

## Licensing Agreement

By submitting code, documentation, or other assets to mcRust, you agree that your contributions will be licensed under the project's [LICENSE](LICENSE) terms.

## Development Setup

### Prerequisites
- JDK 25 (Temurin or OpenJDK 25)
- Rust toolchain (stable, edition 2021 or 2024) with Cargo
- Gradle 9.4+ (invoked via `./gradlew`)
- Git

### Build Verification
All pull requests must compile cleanly both natively and inside Gradle:
1. Native crate compilation:
   ```bash
   cd mcrust-native
   cargo test
   cargo build --release
   ```
2. Mod build:
   Verification runs through GitHub Actions CI (`.github/workflows/build.yml`) upon push or pull request.

## Branching and Commit Standards

- Main development happens on the `dev` branch.
- Feature branches should branch from `dev` and merge back into `dev` via pull request.
- Keep commit messages concise, specific, and explanatory. Do not use emoji in commit messages.

## Code Standards

- Rust code must format cleanly with `cargo fmt` and pass `cargo clippy`.
- Java code must adhere to standard Java naming conventions and avoid unnecessary heap allocations inside the render loop.
- All cross-boundary FFM calls must operate in batches on off-heap memory buffers (`MemorySegment`). Never cross the native boundary for per-voxel or per-tick micro-operations.
