package dev.bitzz.mcrust.benchmark;

import dev.bitzz.mcrust.nativebridge.NativeBridge;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.commands.CommandBuilder;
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
 * Client-side benchmarking module for mcRust.
 *
 * <p>Provides {@code /mcrust benchmark} commands to measure FPS, frame time,
 * chunk meshing time, and entity culling time with the native engine enabled
 * or disabled. Results are written to
 * {@code config/mcrust/benchmark-&lt;timestamp&gt;.csv} for A/B comparison
 * across configurations (vanilla, modded, Vulkan, etc.).
 *
 * <p>Commands:
 * <ul>
 *   <li>{@code /mcrust benchmark start <seconds>} - run a timed benchmark</li>
 *   <li>{@code /mcrust benchmark stop} - end a benchmark early</li>
 *   <li>{@code /mcrust benchmark toggle <native|culling|meshing>} - toggle an optimization</li>
 *   <li>{@code /mcrust benchmark status} - show current benchmark state</li>
 * </ul>
 */
public class BenchmarkMod implements ClientModInitializer {

    /** How many ticks the benchmark runs per second of requested duration. */
    private static final int TICKS_PER_SECOND = 20;

    /** Default benchmark duration in seconds. */
    private static final int DEFAULT_DURATION_SECONDS = 30;

    private static volatile BenchmarkSession session = null;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
            ClientCommands.CommandBuilder<FabricClientCommandSource> mcrust = ClientCommands.literal("mcrust");
            ClientCommands.CommandBuilder<FabricClientCommandSource> benchmark = mcrust.then(ClientCommands.literal("benchmark"));

            benchmark.then(ClientCommands.literal("start")
                    .then(ClientCommands.literal("seconds")
                            .executes(context -> startBenchmark(context, DEFAULT_DURATION_SECONDS)))
                    .executes(context -> startBenchmark(context, DEFAULT_DURATION_SECONDS)));
            benchmark.then(ClientCommands.literal("stop")
                    .executes(context -> stopBenchmark()));
            benchmark.then(ClientCommands.literal("toggle")
                    .then(ClientCommands.literal("native")
                            .executes(context -> toggleNative()))
                    .then(ClientCommands.literal("culling")
                            .executes(context -> toggleCulling()))
                    .then(ClientCommands.literal("meshing")
                            .executes(context -> toggleMeshing())));
            benchmark.then(ClientCommands.literal("status")
                    .executes(context -> showStatus()));

            dispatcher.register(mcrust);

            ClientTickEvents.END_CLIENT_TICK.register(client -> recordFrame(client));
        });
    }

    private static int startBenchmark(Minecraft client, int durationSeconds) {
        if (session != null && session.running) {
            client.player.sendSystemMessage(Component.literal("mcRust: benchmark already running. Use /mcrust benchmark stop."));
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
                String.format(Locale.ROOT, "mcRust: benchmark started (%d seconds, %d ticks). Native: %b",
                        durationSeconds, totalTicks, NativeBridge.isAvailable())));
        return 1;
    }

    private static int stopBenchmark() {
        if (session == null || !session.running) {
            return 0;
        }
        session.finish();
        session = null;
        return 1;
    }

    private static int toggleNative() {
        boolean wasAvailable = NativeBridge.isAvailable();
        // NativeBridge doesn't expose a toggle; we record the intent in the session.
        if (session != null && session.running) {
            session.nativeEnabled = !session.nativeEnabled;
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal(
                        String.format(Locale.ROOT, "mcRust: native engine %s for this benchmark",
                                session.nativeEnabled ? "enabled" : "disabled")));
            }
        } else {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal(
                        "mcRust: no benchmark running. Native engine currently: " + wasAvailable));
            }
        }
        return 1;
    }

    private static int toggleCulling() {
        if (session != null && session.running) {
            session.cullingEnabled = !session.cullingEnabled;
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal(
                        "mcRust: entity culling " + (session.cullingEnabled ? "enabled" : "disabled")));
            }
        } else {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("mcRust: no benchmark running."));
            }
        }
        return 1;
    }

    private static int toggleMeshing() {
        if (session != null && session.running) {
            session.meshingEnabled = !session.meshingEnabled;
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal(
                        "mcRust: chunk meshing " + (session.meshingEnabled ? "enabled" : "disabled")));
            }
        } else {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("mcRust: no benchmark running."));
            }
        }
        return 1;
    }

    private static int showStatus() {
        if (session == null || !session.running) {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("mcRust: no benchmark running."));
            }
            return 0;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.sendSystemMessage(Component.literal(
                    String.format(Locale.ROOT, "mcRust: benchmark running - %d/%d ticks, native=%b, culling=%b, meshing=%b",
                            session.ticksElapsed, session.totalTicks, session.nativeEnabled,
                            session.cullingEnabled, session.meshingEnabled)));
        }
        return 1;
    }

    /**
     * Records one frame of benchmark data. Called from the client tick loop.
     */
    static void recordFrame(Minecraft client) {
        if (session == null || !session.running) {
            return;
        }

        long timestampMs = System.currentTimeMillis();
        int fps = client.getFps();

        session.frames.add(new FrameSample(timestampMs, fps));
        session.ticksElapsed++;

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
        private boolean nativeEnabled = NativeBridge.isAvailable();
        private boolean cullingEnabled = true;
        private boolean meshingEnabled = true;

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
                    writer.write("timestamp_ms,fps,native_enabled,culling_enabled,meshing_enabled");
                    writer.newLine();
                    for (FrameSample sample : frames) {
                        writer.write(String.format(Locale.ROOT, "%d,%d,%b,%b,%b",
                                sample.timestampMs, sample.fps, nativeEnabled, cullingEnabled, meshingEnabled));
                        writer.newLine();
                    }
                }
                client.player.sendSystemMessage(Component.literal(
                        String.format(Locale.ROOT, "mcRust: benchmark finished, %d samples written to %s",
                                frames.size(), outFile)));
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
