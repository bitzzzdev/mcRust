# Credits and Third-Party Notices

mcRust acknowledges and attributes the following open-source projects, research efforts, and libraries.

---

## Architectural Inspiration

### Horizon (`horizon-rust/horizon`)
- **Project**: Horizon (A clean-room rewrite of Minecraft in Rust)
- **Repository**: https://github.com/horizon-rust/horizon
- **Website**: https://playhorizon.dev
- **License**: MIT License
- **Copyright**: (c) 2024-2026 Horizon Contributors
- **Notice**: mcRust was inspired by Horizon's research into native memory management, multi-threaded SIMD chunk meshing, and modern zero-GC concepts. mcRust adapts these performance principles into a Fabric mod for Minecraft: Java Edition 26.3 using Project Panama FFM rather than running as an independent launcher or client. mcRust contains no copied code or proprietary assets from Horizon.

---

## Modding Framework

### FabricMC
- **Projects**: Fabric Loader, Fabric Loom, Fabric API
- **Repository**: https://github.com/FabricMC
- **Website**: https://fabricmc.net
- **License**: Apache License 2.0
- **Copyright**: FabricMC Contributors

---

## Native Memory and System Libraries

### mimalloc
- **Project**: mimalloc (A compact general purpose allocator with high performance)
- **Repository**: https://github.com/microsoft/mimalloc
- **License**: MIT License
- **Copyright**: (c) 2019-2026 Microsoft Corporation, Daan Leijen

### OpenJDK Project Panama (Foreign Function & Memory API)
- **Project**: OpenJDK / java.lang.foreign
- **License**: GNU General Public License version 2 with the Classpath Exception
- **Copyright**: Oracle Corporation and/or its affiliates
