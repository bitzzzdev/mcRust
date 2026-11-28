package dev.bitzz.mcrust;

import dev.bitzz.mcrust.nativebridge.NativeBridge;
import dev.bitzz.mcrust.nativebridge.NativeLoader;
import dev.bitzz.mcrust.optimization.ChunkMesherBridge;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class McRust implements ModInitializer {
    public static final String MOD_ID = "mcrust";
    public static final String MOD_NAME = "mcRust";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing {} for Minecraft 26.3", MOD_NAME);

        // Register leaf block ids so the native mesher can cull faces between
        // leaf blocks. These ids must match Minecraft 26.3's block registry;
        // look them up via BuiltInRegistries.BLOCK and register here, e.g.:
        //   ChunkMesherBridge.registerLeafBlockId((byte) BuiltInRegistries.BLOCK.getId(Blocks.OAK_LEAVES));
        // Until the correct ids are registered, the leaf mask is empty and leaf
        // culling is a no-op (safe fallback to previous behaviour).

        boolean loaded = NativeLoader.loadLibrary();
        if (loaded) {
            NativeBridge.initialize();
            if (NativeBridge.isAvailable()) {
                LOGGER.info("{} native engine loaded successfully (API v{})", MOD_NAME, NativeBridge.getApiVersion());
            } else {
                LOGGER.warn("{} native library loaded but Panama FFM symbols could not be linked. Falling back to vanilla.", MOD_NAME);
            }
        } else {
            LOGGER.warn("{} native library unavailable for current platform. Running in vanilla fallback mode.", MOD_NAME);
        }
    }
}
