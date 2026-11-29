package dev.bitzz.mcrustengine;

import dev.bitzz.mcrustengine.nativebridge.NativeBridge;
import dev.bitzz.mcrustengine.nativebridge.NativeLoader;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CoreInitializer implements ModInitializer {
    public static final String MOD_ID = "mcrust-engine";
    public static final String MOD_NAME = "mcRust Engine";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing {} for Minecraft 26.3", MOD_NAME);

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
