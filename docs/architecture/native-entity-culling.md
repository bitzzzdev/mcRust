# Native Batched Entity Culling

This document describes how mcRust runs its Rust SIMD batched culling engine
against the real entity culling path of Minecraft 26.3, and why the
integration cannot produce results vanilla would disagree with.

---

## 1. Where vanilla culls entities

In Minecraft 26.3, per-entity culling happens inside
`LevelExtractor.extractVisibleEntities`. For every entity in
`ClientLevel.entitiesForRendering()` it calls:

1. `LevelExtractor.isEntityVisible(entity, frustum, camX, camY, camZ, partialTick, fadeInMillis)`
2. which delegates to `EntityRenderDispatcher.shouldRender(...)`
3. which runs `EntityRenderer.shouldRender(...)`
4. which finally tests `frustum.isVisible(getBoundingBoxForCulling(entity, partialTick).inflate(0.5))`

Each entity is tested one at a time, so the SIMD batch engine in
`mcrust-native` never sees more than one box per call in vanilla.

## 2. The mcRust pre-pass

`LevelExtractorMixin` injects at the head of `extractVisibleEntities` and runs
`FrameEntityCuller.buildBatch` once per frame:

1. It walks `entitiesForRendering()` and builds an index map from entity to
   batch slot.
2. For each entity it replicates the exact vanilla culling box: the same
   renderer via `EntityRenderDispatcher.getRenderer`, the same protected
   `getBoundingBoxForCulling` call (exposed through `EntityRendererInvoker`),
   the same partial tick selection (`getGameTimeDeltaPartialTick` with the
   frozen flag matching `TickRateManager.isEntityFrozen`), the same 0.5
   inflation, and the same four-block fallback for degenerate boxes.
3. It subtracts the camera position so boxes are camera-relative, matching the
   plane cache that `FrustumIntersectionMixin` extracts from the combined
   view-projection matrix.
4. It issues one `mcrust_cull_aabb_batch` downcall for the whole frame.

`LevelExtractorMixin` then injects at the head of `isEntityVisible`. When the
batch verdict for that entity is "outside", the mixin cancels the call with
`false`. When the verdict is "visible or undetermined", vanilla runs its
normal path unchanged.

## 3. Why skipping is safe

The native engine (`culling.rs`) tests the same conservative p-vertex
fast-reject predicate as vanilla `Frustum.isVisible`: a box outside any plane
is outside the frustum. The reverse is not guaranteed, so the pre-pass only
ever short-circuits results vanilla would also reject. Entities where vanilla
ignores the frustum are never skipped:

- Renderers that return `false` from `affectedByCulling` render regardless of
  the frustum. The pre-pass queries that method through the invoker mixin and
  marks such entities as always visible in the batch bitmap.
- Leashed entities can be rendered through their leash holder even when their
  own box is outside. The pre-pass marks leashed entities as always visible.
- Entities riding the local player render through a vanilla special case after
  `shouldRender` returns false. The consult checks
  `hasIndirectPassenger` before skipping.

Two guards keep the batch from going stale:

- The batch rebuilds at the head of every `extractVisibleEntities` call, so
  results never survive into the next frame.
- A consult is only honored when the caller passes the same partial tick the
  pre-pass used for that entity. A different tick means a different
  interpolated box, so the consult falls back to vanilla. This also covers
  call sites outside the extraction loop, such as the entity hitbox debug
  renderer.

## 4. Native side

No native changes were required. The existing `mcrust_cull_aabb_batch`
symbol already packs one visibility bit per box. The Java bridge
(`FrustumCullingBridge.cullAabbs`) now uses bulk `MemorySegment.copy` for the
plane and box arrays instead of per-float writes, which keeps the pre-pass
copy overhead close to zero.

## 5. Fallback behavior

If the native library is unavailable, the batch is skipped and vanilla culling
runs untouched. If the pre-pass throws for any reason, it is disabled for that
frame and a warning is logged. The same holds for the consult: any unexpected
state falls through to vanilla.
