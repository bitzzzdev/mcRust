package dev.bitzz.mcrust.client;

import com.mojang.brigadier.Command;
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
 * Client-side entry point for mcRust. Registers the {@code /mcrust fpstest}
 * benchmark command and drives the per-tick sampling loop.
 *
 * <p>The benchmark reproduces the same conditions on every run so results can
 * be compared across configurations (vanilla, modded, Vulkan, etc.):
 * <ul>
 *   <li>A fixed seed is announced so the user can generate an identical world.</li>
 *   <li>The player starts where they stood when the command was issued.</li>
 *   <li>The player is moved along one fixed straight path for the whole test.</li>
 *   <li>FPS, wall-clock timestamp, and player coordinates are sampled every client tick.</li>
 *   <li>Samples are written to {@code config/mcrust/fps-benchmark-&lt;timestamp&gt;.csv}.</li>
 * </ul>
 */
public class McRustClient implements ClientModInitializer {

    /**
     * Seed every benchmark uses. Tell players to create a world with this seed
     * before comparing results across configurations.
     */
    public static final long BENCHMARK_SEED = 314159265L;

    /** How many client ticks the benchmark runs (20 ticks/sec = 30 seconds). */
    private static final int BENCHMARK_TICKS = 600;

    /** Distance the player travels along the X axis each tick. */
    private static final double PATH_STEP_X = 0.5;

    private static volatile BenchmarkSession session = null;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
            dispatcher.register(ClientCommands.literal("mcrust")
                    .then(ClientCommands.literal("fpstest")
                            .executes(context -> startBenchmark(context.getSource().getClient()))
                            .then(ClientCommands.literal("stop")
                                    .executes(context -> stopBenchmark()))));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (session == null || !session.running) {
                return;
            }
            session.tick(client);
        });
    }

    private static int startBenchmark(Minecraft client) {
        if (session != null && session.running) {
            client.player.sendSystemMessage(Component.literal("mcRust: benchmark already running. Use /mcrust fpstest stop."));
            return 0;
        }

        Player player = client.player;
        if (player == null) {
            return 0;
        }

        session = new BenchmarkSession();
        session.running = true;

        client.player.sendSystemMessage(Component.literal(
                String.format(Locale.ROOT, "mcRust: FPS benchmark started (seed %d, %d ticks). "
                                + "Run /mcrust fpstest stop to end early.",
                        BENCHMARK_SEED, BENCHMARK_TICKS)));
        return Command.SINGLE_SUCCESS;
    }

    private static int stopBenchmark() {
        if (session == null || !session.running) {
            return 0;
        }
        session.finish();
        session = null;
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Holds one benchmark run's state and writes the CSV when finished.
     */
    private static final class BenchmarkSession {
        private final long startTimeMs;
        private final List<String> lines = new ArrayList<>();

        private boolean running = false;
        private int ticksElapsed = 0;

        BenchmarkSession() {
            this.startTimeMs = System.currentTimeMillis();
            this.lines.add("timestamp_ms,fps,x,y,z");
        }

        void tick(Minecraft client) {
            Player player = client.player;
            if (player == null) {
                finish();
                return;
            }

            long timestampMs = System.currentTimeMillis();
            int fps = client.getFps();
            double x = player.getX();
            double y = player.getY();
            double z = player.getZ();

            lines.add(String.format(Locale.ROOT, "%d,%d,%.3f,%.3f,%.3f", timestampMs, fps, x, y, z));

            // Advance the player along the same fixed path every run.
            player.setPos(x + PATH_STEP_X, y, z);

            ticksElapsed++;
            if (ticksElapsed >= BENCHMARK_TICKS) {
                finish();
            }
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
                Path outFile = outDir.resolve("fps-benchmark-" + startTimeMs + ".csv");
                try (BufferedWriter writer = Files.newBufferedWriter(outFile, StandardCharsets.UTF_8)) {
                    for (String line : lines) {
                        writer.write(line);
                        writer.newLine();
                    }
                }
                if (client.player != null) {
                    client.player.sendSystemMessage(Component.literal(
                            String.format(Locale.ROOT, "mcRust: benchmark finished, %d samples written to %s",
                                    lines.size() - 1, outFile)));
                }
            } catch (IOException e) {
                if (client.player != null) {
                    client.player.sendSystemMessage(Component.literal("mcRust: failed to write benchmark CSV: " + e.getMessage()));
                }
            }
        }
    }
}
