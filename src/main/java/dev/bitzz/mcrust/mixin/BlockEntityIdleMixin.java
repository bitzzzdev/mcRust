package dev.bitzz.mcrust.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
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
 *
 * <p>Position is read through the {@code blockPosition()} invoker rather than a
 * shadowed field, because Minecraft 26.3 does not expose a {@code pos} field or
 * a {@code getPos()} method on {@link BlockEntity}.
 */
@Mixin(BlockEntity.class)
public abstract class BlockEntityIdleMixin {

    /** Blocks beyond which a block entity's client tick is skipped. */
    private static final double IDLE_DISTANCE_BLOCKS = 64.0;
    private static final double IDLE_DISTANCE_SQ = IDLE_DISTANCE_BLOCKS * IDLE_DISTANCE_BLOCKS;

    @Invoker("blockPosition")
    abstract BlockPos mcRust$getPos();

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mcRust$skipIdleTick(CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.player == null || minecraft.level == null) {
            return;
        }

        BlockPos pos = mcRust$getPos();
        // BlockPos is at the corner of the block; add 0.5 for the centre.
        double dx = pos.getX() + 0.5 - minecraft.player.getX();
        double dy = pos.getY() + 0.5 - minecraft.player.getY();
        double dz = pos.getZ() + 0.5 - minecraft.player.getZ();
        if (dx * dx + dy * dy + dz * dz > IDLE_DISTANCE_SQ) {
            ci.cancel();
        }
    }
}
