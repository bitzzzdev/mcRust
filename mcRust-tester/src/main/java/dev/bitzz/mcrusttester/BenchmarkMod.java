package dev.bitzz.mcrusttester;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Client-side benchmarking mod for mcRust.
 *
 * Provides /mcrust benchmark commands for timed FPS testing with
 * per-tick FPS sampling. Works standalone without mcRust-engine.
 *
 * Commands:
 *   /mcrust benchmark start <seconds> - run a timed benchmark
 *   /mcrust benchmark stop            - end a benchmark early
 *   /mcrust benchmark status          - show current benchmark state
 *   /mcrust benchmark                 - default 30-second benchmark
 *
 * Results written to config/mcrust/benchmark-<timestamp>.csv
 * for A/B comparison across configurations (vanilla, modded, Vulkan, etc.).
 *
 * During the benchmark the player walks forward along a deterministic
 * straight path (0.1 blocks per tick, ~2 blocks/sec) and jumps every
 * 10 ticks, so results are reproducible across configurations.
 */
public class BenchmarkMod implements ClientModInitializer {
    private static final int TICKS_PER_SECOND = 20;
    private static final int DEFAULT_DURATION_SECONDS = 30;
    private static volatile BenchmarkSession session = null;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
            var mcrust = ClientCommands.literal("mcrust");
            var benchmark = mcrust.then(ClientCommands.literal("benchmark"));

            benchmark.then(ClientCommands.literal("start")
                    .then(ClientCommands.literal("seconds")
                            .executes(context -> startBenchmark(DEFAULT_DURATION_SECONDS)))
                    .executes(context -> startBenchmark(DEFAULT_DURATION_SECONDS)));
            benchmark.then(ClientCommands.literal("stop")
                    .executes(context -> stopBenchmark()));
            benchmark.then(ClientCommands.literal("status")
                    .executes(context -> showStatus()));

            dispatcher.register(mcrust);

            ClientTickEvents.END_CLIENT_TICK.register(client -> tick(client));
        });
    }

    private static int startBenchmark(int durationSeconds) {
        Minecraft client = Minecraft.getInstance();
        if (session != null && session.running) {
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("mcRust: benchmark already running. Use /mcrust benchmark stop."));
            }
            return 0;
        }

        Player player = client.player;
        if (player == null) {
            return 0;
        }

        int totalTicks = durationSeconds * TICKS_PER_SECOND;
        session = new BenchmarkSession(totalTicks);
        session.running = true;

        client.player.sendSystemMessage(Component.literal(
                String.format(Locale.ROOT, "mcRust: benchmark started (%d seconds, %d ticks). Native: unavailable",
                        durationSeconds, totalTicks)));
        return 1;
    }

    private static int stopBenchmark() {
        Minecraft client = Minecraft.getInstance();
        if (session == null || !session.running) {
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("mcRust: no benchmark running."));
            }
            return 0;
        }
        session.finish();
        session = null;
        if (client.player != null) {
            client.player.sendSystemMessage(Component.literal("mcRust: benchmark stopped."));
        }
        return 1;
    }

    private static int showStatus() {
        Minecraft client = Minecraft.getInstance();
        if (session == null || !session.running) {
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("mcRust: no benchmark running."));
            }
            return 0;
        }
        if (client.player != null) {
            client.player.sendSystemMessage(Component.literal(
                    String.format(Locale.ROOT, "mcRust: benchmark running - %d/%d ticks",
                            session.ticksElapsed, session.totalTicks)));
        }
        return 1;
    }

    /**
     * Called every client tick while a benchmark is running. Moves the player
     * forward along a deterministic straight path and jumps periodically so the
     * path is identical every run.
     */
    static void tick(Minecraft client) {
        if (session == null || !session.running) {
            return;
        }

        Player player = client.player;
        if (player == null) {
            return;
        }

        long timestampMs = System.currentTimeMillis();
        int fps = client.getFps();

        session.frames.add(new FrameSample(timestampMs, fps));
        session.ticksElapsed++;

        // Walk forward 0.1 blocks per tick (~2 blocks/sec) along X axis.
        // This is deterministic: same starting position, same direction,
        // same distance every run.
        player.setPos(player.getX() + 0.1, player.getY(), player.getZ());

        // Jump every 10 ticks so the path includes vertical movement.
        if (session.ticksElapsed % 10 == 0 && player.onGround()) {
            player.jump();
        }

        if (session.ticksElapsed >= session.totalTicks) {
            session.finish();
            session = null;
        }
    }

    /**
     * Holds one benchmark run's state and writes the CSV when finished.
     */
    private static final class BenchmarkSession {
        private final int totalTicks;
        private final long startTimeMs;
        private final List<FrameSample> frames = new ArrayList<>();

        private boolean running = false;
        private int ticksElapsed = 0;

        BenchmarkSession(int totalTicks) {
            this.totalTicks = totalTicks;
            this.startTimeMs = System.currentTimeMillis();
        }

        void finish() {
            if (!running) {
                return;
            }
            running = false;

            Minecraft client = Minecraft.getInstance();
            Path outDir = client.gameDirectory.toPath().resolve("config").resolve("mcrust");
            try {
                Files.createDirectories(outDir);
                Path outFile = outDir.resolve("benchmark-" + startTimeMs + ".csv");
                try (BufferedWriter writer = Files.newBufferedWriter(outFile, StandardCharsets.UTF_8)) {
                    writer.write("timestamp_ms,fps");
                    writer.newLine();
                    for (FrameSample sample : frames) {
                        writer.write(String.format(Locale.ROOT, "%d,%d", sample.timestampMs, sample.fps));
                        writer.newLine();
                    }
                }
                if (client.player != null) {
                    client.player.sendSystemMessage(Component.literal(
                            String.format(Locale.ROOT, "mcRust: benchmark finished, %d samples written to %s",
                                    frames.size(), outFile)));
                }
            } catch (IOException e) {
                if (client.player != null) {
                    client.player.sendSystemMessage(Component.literal("mcRust: failed to write benchmark CSV: " + e.getMessage()));
                }
            }
        }
    }

    /** Single frame sample: timestamp, FPS. */
    private static final class FrameSample {
        final long timestampMs;
        final int fps;

        FrameSample(long timestampMs, int fps) {
            this.timestampMs = timestampMs;
            this.fps = fps;
        }
    }
}
