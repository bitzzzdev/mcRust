package dev.bitzz.mcrust.mixin;

import dev.bitzz.mcrust.McRust;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips client-side particle ticks when no player is nearby, adapting
 * Horizon's particle optimisation to the Fabric mixin model.
 *
 * <p>Particles beyond {@value #IDLE_DISTANCE_BLOCKS} blocks from the player
 * are not visible and their ticks have no observable effect, so the tick is
 * cancelled. This reduces per-frame work in particle-heavy areas (explosions,
 * splash potions, dripping water, etc.).
 */
@Mixin(Particle.class)
public abstract class ParticleIdleMixin {

    /** Blocks beyond which a particle's client tick is skipped. */
    private static final double IDLE_DISTANCE_BLOCKS = 64.0;
    private static final double IDLE_DISTANCE_SQ = IDLE_DISTANCE_BLOCKS * IDLE_DISTANCE_BLOCKS;

    @Shadow
    private double x;

    @Shadow
    private double y;

    @Shadow
    private double z;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mcRust$skipIdleTick(CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }

        Player player = minecraft.player;
        if (player == null) {
            return;
        }

        double dx = x - player.getX();
        double dy = y - player.getY();
        double dz = z - player.getZ();
        if (dx * dx + dy * dy + dz * dz > IDLE_DISTANCE_SQ) {
            ci.cancel();
        }
    }
}
