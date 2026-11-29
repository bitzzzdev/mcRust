package dev.bitzz.mcrustengine.optimization;

import dev.bitzz.mcrustengine.mixin.EntityRendererInvoker;
import dev.bitzz.mcrustengine.nativebridge.NativeBridge;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

public final class FrameEntityCuller {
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

            float[] boxes = new float[count * 6];
            boolean[] alwaysVisible = new boolean[count];
            for (int i = 0; i < count; i++) {
                Entity entity = renderable.get(i);
                batchEntities.add(entity);
                batchIndices.put(entity, i);

                AABB box = vanillaCullingBox(entity, tickRateManager, dispatcher);
                if (box == null) {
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
                return;
            }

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
            batchLevel = null;
            batchFrustum = null;
            batchIndices.clear();
            batchEntities.clear();
            visibilityBitmap = null;
            batchCount = 0;
        }
    }

    private static AABB vanillaCullingBox(Entity entity, TickRateManager tickRateManager,
                                          EntityRenderDispatcher dispatcher) {
        EntityRenderer<? super Entity, ?> renderer = dispatcher.getRenderer(entity);
        if (renderer == null) {
            return null;
        }
        if (entity instanceof Leashable leashable && leashable.getLeashHolder() != null) {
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

    public static boolean isDefinitelyOutside(Entity entity, Frustum frustum, Minecraft minecraft,
                                              float partialTick) {
        if (entity == null || batchLevel == null || batchFrustum != frustum || visibilityBitmap == null) {
            return false;
        }
        Integer index = batchIndices.get(entity);
        if (index == null || index >= batchCount) {
            return false;
        }

        TickRateManager tickRateManager = batchLevel.tickRateManager();
        float expected = tickRateManager.isEntityFrozen(entity) ? partialTickFrozen : partialTickNormal;
        if (partialTick != expected) {
            return false;
        }

        if ((visibilityBitmap[index >> 3] & (1 << (index & 7))) != 0) {
            return false;
        }

        LocalPlayer player = minecraft.player;
        if (player != null && player.hasIndirectPassenger(entity)) {
            return false;
        }
        return true;
    }
}
