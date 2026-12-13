package vn.automine.autominevn;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Persistent, client-side AutoMineVN settings. */
public final class AutoMineVNConfig {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
        .resolve("autominevn.properties");
    private static final double[] REACH_STEPS = {2.0, 2.5, 3.0, 3.5, 4.0, 4.5};

    public static int routeReplanSeconds = 15;
    public static final int miningDistance = 1;
    public static double maxMiningReach = 4.5;
    public static boolean pickupEnabled = true;
    public static boolean clearRouteObstructions = true;
    public static int maxRouteObstructionBlocks = 6;
    public static double maxObstructionDistance = 3.5;

    private AutoMineVNConfig() {}

    public static void load() {
        Properties properties = new Properties();
        if (Files.isRegularFile(FILE)) {
            try (InputStream input = Files.newInputStream(FILE)) {
                properties.load(input);
            } catch (IOException ignored) {
                // Keep safe defaults when the config cannot be read.
            }
        }
        routeReplanSeconds = clamp(parseInt(properties, "routeReplanSeconds", 15), 5, 60);
        maxMiningReach = parseReach(properties.getProperty("maxMiningReach", "4.5"));
        pickupEnabled = Boolean.parseBoolean(properties.getProperty("pickupEnabled", "true"));
        clearRouteObstructions = Boolean.parseBoolean(
            properties.getProperty("clearRouteObstructions", "true"));
        maxRouteObstructionBlocks = clamp(
            parseInt(properties, "maxRouteObstructionBlocks", 6), 1, 12);
        maxObstructionDistance = parseDistance(
            properties.getProperty("maxObstructionDistance", "3.5"));
    }

    public static double effectiveReach(double vanillaReach) {
        if (!Double.isFinite(vanillaReach) || vanillaReach <= 0.0) return 0.1;
        return Math.max(0.1, Math.min(vanillaReach, maxMiningReach));
    }

    public static void changeRouteReplanSeconds(int delta) {
        routeReplanSeconds = wrap(routeReplanSeconds + delta, 5, 60, 5);
        save();
    }

    public static void changeMiningReach(int delta) {
        int index = 0;
        for (int i = 0; i < REACH_STEPS.length; i++) {
            if (Math.abs(REACH_STEPS[i] - maxMiningReach) < 0.001) {
                index = i;
                break;
            }
        }
        index = Math.floorMod(index + delta, REACH_STEPS.length);
        maxMiningReach = REACH_STEPS[index];
        save();
    }

    public static void togglePickupEnabled() {
        pickupEnabled = !pickupEnabled;
        save();
    }

    public static void toggleRouteObstructionClearing() {
        clearRouteObstructions = !clearRouteObstructions;
        save();
    }

    public static void changeMaxRouteObstructionBlocks(int delta) {
        maxRouteObstructionBlocks = wrap(maxRouteObstructionBlocks + delta, 1, 12, 1);
        save();
    }

    public static void changeMaxObstructionDistance(int delta) {
        int halfBlocks = (int)Math.round(maxObstructionDistance * 2.0);
        halfBlocks = wrap(halfBlocks + delta, 4, 9, 1);
        maxObstructionDistance = halfBlocks / 2.0;
        save();
    }

    private static void save() {
        Properties properties = new Properties();
        properties.setProperty("routeReplanSeconds", Integer.toString(routeReplanSeconds));
        properties.setProperty("maxMiningReach", Double.toString(maxMiningReach));
        properties.setProperty("pickupEnabled", Boolean.toString(pickupEnabled));
        properties.setProperty("clearRouteObstructions", Boolean.toString(clearRouteObstructions));
        properties.setProperty("maxRouteObstructionBlocks", Integer.toString(maxRouteObstructionBlocks));
        properties.setProperty("maxObstructionDistance", Double.toString(maxObstructionDistance));
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream output = Files.newOutputStream(FILE)) {
                properties.store(output, "AutoMineVN client settings");
            }
        } catch (IOException ignored) {
            // Settings remain active for this session even if disk saving fails.
        }
    }

    private static int parseInt(Properties properties, String key, int fallback) {
        try {
            return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static double parseReach(String value) {
        try {
            double parsed = Double.parseDouble(value.trim());
            for (double allowed : REACH_STEPS) {
                if (Math.abs(parsed - allowed) < 0.001) return allowed;
            }
        } catch (NumberFormatException ignored) {
            // Use default below.
        }
        return 4.5;
    }

    private static double parseDistance(String value) {
        try {
            double parsed = Double.parseDouble(value.trim());
            if (parsed >= 2.0 && parsed <= 4.5
                    && Math.abs(parsed * 2.0 - Math.rint(parsed * 2.0)) < 0.001) return parsed;
        } catch (NumberFormatException ignored) {
            // Use default below.
        }
        return 3.5;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int wrap(int value, int min, int max, int step) {
        int count = (max - min) / step + 1;
        int index = Math.floorMod((value - min) / step, count);
        return min + index * step;
    }
}
