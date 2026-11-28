package dev.bitzz.mcrust.mixin;

import dev.bitzz.mcrust.McRust;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips client-side block entity ticks when no player is nearby, adapting
 * Horizon's idle block entity optimisation to the Fabric mixin model.
 *
 * <p>Client-side block entities are mostly visual (chest animations, furnace
 * burn effects, etc.). When no player is within {@value #IDLE_DISTANCE_BLOCKS}
 * blocks, ticking them has no observable effect, so the tick is cancelled.
 * Server-side block entity behaviour (item transport, mob spawning, etc.) runs
 * on the server thread and is unaffected by this client-side mixin (this mixin
 * only loads in the client environment).
 */
@Mixin(BlockEntity.class)
public abstract class BlockEntityIdleMixin {

    /** Blocks beyond which a block entity's client tick is skipped. */
    private static final double IDLE_DISTANCE_BLOCKS = 64.0;
    private static final double IDLE_DISTANCE_SQ = IDLE_DISTANCE_BLOCKS * IDLE_DISTANCE_BLOCKS;

    @Shadow
    private net.minecraft.world.level.Level level;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mcRust$skipIdleTick(CallbackInfo ci) {
        if (level == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return; // Dedicated server or no client instance
        }

        Player player = minecraft.player;
        if (player == null) {
            return;
        }

        double dx = getX() - player.getX();
        double dy = getY() - player.getY();
        double dz = getZ() - player.getZ();
        if (dx * dx + dy * dy + dz * dz > IDLE_DISTANCE_SQ) {
            ci.cancel();
        }
    }
}
