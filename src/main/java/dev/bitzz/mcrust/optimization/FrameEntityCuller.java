package dev.bitzz.mcrust.optimization;

import dev.bitzz.mcrust.McRust;
import dev.bitzz.mcrust.mixin.EntityRendererInvoker;
import dev.bitzz.mcrust.nativebridge.NativeBridge;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * Per-frame native batched entity culling pre-pass.
 *
 * <p>Vanilla 26.3 culls each entity one at a time inside
 * {@code LevelExtractor.extractVisibleEntities}, which means the SIMD batched
 * culling engine never gets a chance to work on the whole entity set at once.
 * This class collects every renderable entity of the frame, replicates the
 * exact vanilla culling box for each one (same renderer, same partial tick,
 * same inflation), and runs a single native batched test against the frame
 * frustum planes.
 *
 * <p>Safety model: the native test is the same conservative p-vertex
 * fast-reject that vanilla {@code Frustum.isVisible} performs. A native verdict
 * of "outside" is therefore also a certain vanilla verdict of "outside", so a
 * consult may only ever skip work vanilla would have rejected anyway. Anything
 * ambiguous falls through to vanilla. Entities that vanilla renders regardless
 * of the frustum are never skipped:
 * <ul>
 *   <li>entities whose renderer reports {@code !affectedByCulling}</li>
 *   <li>leashed entities, where vanilla may render them through the leash
 *       holder even when the entity box itself is outside</li>
 *   <li>entities riding the local player</li>
 * </ul>
 */
public final class FrameEntityCuller {

    /**
     * Extra inflation on top of the vanilla 0.5 culling margin to absorb
     * floating point rounding between the Java plane test and the native test.
     */
    public static final float SAFETY_INFLATION = 0.01f;

    private static ClientLevel batchLevel;
    private static Frustum batchFrustum;
    private static final List<Entity> batchEntities = new ArrayList<>();
    private static final IdentityHashMap<Entity, Integer> batchIndices = new IdentityHashMap<>();
    private static byte[] visibilityBitmap;
    private static int batchCount;
    private static float partialTickNormal;
    private static float partialTickFrozen;

    private FrameEntityCuller() {
    }

    /**
     * Runs once per frame at the head of {@code extractVisibleEntities}.
     * Always rebuilds, so results can never go stale across frames.
     */
    public static void buildBatch(ClientLevel level, Frustum frustum, DeltaTracker deltaTracker,
                                  EntityRenderDispatcher dispatcher) {
        batchLevel = null;
        batchFrustum = null;
        batchEntities.clear();
        batchIndices.clear();
        visibilityBitmap = null;
        batchCount = 0;

        if (level == null || frustum == null || deltaTracker == null || dispatcher == null) {
            return;
        }
        if (!NativeBridge.isAvailable() || !(frustum instanceof McRustFrustumPlanes frustumPlanes)
                || !frustumPlanes.mcRust$hasValidPlanes()) {
            return;
        }

        try {
            float[] planes = frustumPlanes.mcRust$getPlanes();
            TickRateManager tickRateManager = level.tickRateManager();
            partialTickNormal = deltaTracker.getGameTimeDeltaPartialTick(true);
            partialTickFrozen = deltaTracker.getGameTimeDeltaPartialTick(false);
            double camX = frustum.getCamX();
            double camY = frustum.getCamY();
            double camZ = frustum.getCamZ();

            List<Entity> renderable = new ArrayList<>();
            level.entitiesForRendering().forEach(renderable::add);
            int count = renderable.size();
            if (count == 0) {
                return;
            }

            // Six floats per box in camera-relative coordinates.
            float[] boxes = new float[count * 6];
            boolean[] alwaysVisible = new boolean[count];
            for (int i = 0; i < count; i++) {
                Entity entity = renderable.get(i);
                batchEntities.add(entity);
                batchIndices.put(entity, i);

                AABB box = vanillaCullingBox(entity, tickRateManager, dispatcher);
                if (box == null) {
                    // Vanilla renders this entity regardless of the frustum.
                    // Mark visible so consults fall through to vanilla.
                    alwaysVisible[i] = true;
                    continue;
                }

                int off = i * 6;
                boxes[off] = (float) (box.minX - camX);
                boxes[off + 1] = (float) (box.minY - camY);
                boxes[off + 2] = (float) (box.minZ - camZ);
                boxes[off + 3] = (float) (box.maxX - camX);
                boxes[off + 4] = (float) (box.maxY - camY);
                boxes[off + 5] = (float) (box.maxZ - camZ);
            }

            byte[] visibility = new byte[(count + 7) / 8];
            int visibleCount = FrustumCullingBridge.cullAabbs(planes, boxes, visibility);
            if (visibleCount < 0) {
                McRust.LOGGER.debug("Native batch cull pre-pass failed, falling back to vanilla for this frame.");
                return;
            }

            // Entities that vanilla culling bypasses must never be skipped.
            for (int i = 0; i < count; i++) {
                if (alwaysVisible[i]) {
                    visibility[i >> 3] |= 1 << (i & 7);
                }
            }

            batchLevel = level;
            batchFrustum = frustum;
            visibilityBitmap = visibility;
            batchCount = count;
        } catch (Throwable t) {
            McRust.LOGGER.warn("Frame cull pre-pass failed, using vanilla culling: {}", t.getMessage());
            batchLevel = null;
            batchFrustum = null;
            batchIndices.clear();
            batchEntities.clear();
            visibilityBitmap = null;
            batchCount = 0;
        }
    }

    /**
     * Replicates the vanilla {@code EntityRenderer.shouldRender} culling box:
     * the renderer's {@code getBoundingBoxForCulling} box inflated by 0.5,
     * or the four-block fallback box for degenerate results.
     *
     * @return the vanilla test box, or null when vanilla bypasses frustum
     *         culling for this entity.
     */
    private static AABB vanillaCullingBox(Entity entity, TickRateManager tickRateManager,
                                          EntityRenderDispatcher dispatcher) {
        EntityRenderer<? super Entity, ?> renderer = dispatcher.getRenderer(entity);
        if (renderer == null) {
            return null;
        }
        if (entity instanceof Leashable leashable && leashable.getLeashHolder() != null) {
            // Vanilla may render through the leash holder box.
            return null;
        }

        EntityRendererInvoker invoker = (EntityRendererInvoker) renderer;
        if (!invoker.mcRust$affectedByCulling(entity)) {
            return null;
        }

        float partialTick = tickRateManager.isEntityFrozen(entity) ? partialTickFrozen : partialTickNormal;
        AABB box = invoker.mcRust$getBoundingBoxForCulling(entity, partialTick);
        if (box == null || box.hasNaN() || box.getSize() == 0.0) {
            box = new AABB(entity.getX() - 2.0, entity.getY() - 2.0, entity.getZ() - 2.0,
                    entity.getX() + 2.0, entity.getY() + 2.0, entity.getZ() + 2.0);
        }
        return box.inflate(0.5).inflate(SAFETY_INFLATION);
    }

    /**
     * Returns true only when the native batch has proven that vanilla would
     * reject this entity for the given frustum and partial tick. Any doubt
     * returns false so vanilla runs its normal path.
     */
    public static boolean isDefinitelyOutside(Entity entity, Frustum frustum, Minecraft minecraft,
                                              float partialTick) {
        if (entity == null || batchLevel == null || batchFrustum != frustum || visibilityBitmap == null) {
            return false;
        }
        Integer index = batchIndices.get(entity);
        if (index == null || index >= batchCount) {
            return false;
        }

        // The consult is only valid for the exact partial tick vanilla used
        // when building the box for this entity. Other call sites pass their
        // own tick, and a different tick means a different interpolated box.
        TickRateManager tickRateManager = batchLevel.tickRateManager();
        float expected = tickRateManager.isEntityFrozen(entity) ? partialTickFrozen : partialTickNormal;
        if (partialTick != expected) {
            return false;
        }

        if ((visibilityBitmap[index >> 3] & (1 << (index & 7))) != 0) {
            return false; // Native says visible or undetermined: vanilla decides.
        }

        LocalPlayer player = minecraft.player;
        if (player != null && player.hasIndirectPassenger(entity)) {
            return false; // Vanilla renders player vehicles regardless.
        }
        return true;
    }
}
