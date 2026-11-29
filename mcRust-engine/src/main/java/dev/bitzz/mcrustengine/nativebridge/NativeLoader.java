package dev.bitzz.mcrustengine.nativebridge;

import dev.bitzz.mcrustengine.CoreInitializer;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

public class NativeLoader {
    private static boolean isLoaded = false;
    private static File loadedLibraryPath = null;

    public static synchronized boolean loadLibrary() {
        if (isLoaded) {
            return true;
        }

        // Check for manual system property or environment override
        String explicitPath = System.getProperty("mcrust.native.path");
        if (explicitPath == null || explicitPath.isBlank()) {
            explicitPath = System.getenv("MCRUST_NATIVE_PATH");
        }

        if (explicitPath != null && !explicitPath.isBlank()) {
            File customFile = new File(explicitPath);
            if (customFile.exists()) {
                try {
                    System.load(customFile.getAbsolutePath());
                    loadedLibraryPath = customFile;
                    isLoaded = true;
                    CoreInitializer.LOGGER.info("Loaded custom native library: {}", customFile.getAbsolutePath());
                    return true;
                } catch (Throwable t) {
                    CoreInitializer.LOGGER.error("Failed to load specified native library from {}: {}", explicitPath, t.getMessage());
                }
            }
        }

        // Auto-detect OS and architecture
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);

        String osFolder;
        String extension;
        String prefix = "lib";

        if (os.contains("win")) {
            osFolder = "windows";
            extension = ".dll";
            prefix = "";
        } else if (os.contains("mac") || os.contains("darwin")) {
            osFolder = "macos";
            extension = ".dylib";
        } else {
            osFolder = "linux";
            extension = ".so";
        }

        String archFolder;
        if (arch.contains("aarch64") || arch.contains("arm64")) {
            archFolder = "arm64";
        } else if (arch.contains("64")) {
            archFolder = "x86_64";
        } else {
            archFolder = arch;
        }

        String resourceName = prefix + "mcrust_native" + extension;
        String resourcePath = "/natives/" + osFolder + "-" + archFolder + "/" + resourceName;

        try (InputStream in = NativeLoader.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                CoreInitializer.LOGGER.info("Native library not bundled at {}. Trying system library path.", resourcePath);
                try {
                    System.loadLibrary("mcrust_native");
                    isLoaded = true;
                    return true;
                } catch (UnsatisfiedLinkError e) {
                    return false;
                }
            }

            File tempDir = Files.createTempDirectory("mcrust-natives").toFile();
            tempDir.deleteOnExit();
            File tempLib = new File(tempDir, resourceName);
            tempLib.deleteOnExit();

            Files.copy(in, tempLib.toPath(), StandardCopyOption.REPLACE_EXISTING);
            System.load(tempLib.getAbsolutePath());
            loadedLibraryPath = tempLib;
            isLoaded = true;
            CoreInitializer.LOGGER.info("Extracted and loaded embedded native library: {}", tempLib.getAbsolutePath());
            return true;
        } catch (Throwable t) {
            CoreInitializer.LOGGER.warn("Could not load native library: {}", t.getMessage());
            return false;
        }
    }

    public static boolean isLoaded() {
        return isLoaded;
    }

    public static File getLoadedLibraryPath() {
        return loadedLibraryPath;
    }
}
