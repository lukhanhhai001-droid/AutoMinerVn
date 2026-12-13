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
    public static int miningDistance = 1;
    public static double maxMiningReach = 4.5;
    // 0 = walk down to the target layer; 1 = mine the selected support block underfoot.
    public static int descentMode = 0;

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
        // Fixed at one adjacent block so the player never walks ahead of the mining route.
        miningDistance = 1;
        maxMiningReach = parseReach(properties.getProperty("maxMiningReach", "4.5"));
        descentMode = clamp(parseInt(properties, "descentMode", 0), 0, 1);
    }

    public static double effectiveReach(double vanillaReach) {
        if (!Double.isFinite(vanillaReach) || vanillaReach <= 0.0) return 0.1;
        return Math.max(0.1, Math.min(vanillaReach, maxMiningReach));
    }

    public static void changeRouteReplanSeconds(int delta) {
        routeReplanSeconds = wrap(routeReplanSeconds + delta, 5, 60, 5);
        save();
    }

    public static void changeMiningDistance(int delta) {
        miningDistance = 1;
        save();
        save();
    }

    public static void toggleDescentMode() {
        descentMode = descentMode == 0 ? 1 : 0;
        save();
    }

    public static String descentModeLabel() {
        return descentMode == 0 ? "Đi bộ xuống đúng tầng" : "Đào block dưới chân";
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

    private static void save() {
        Properties properties = new Properties();
        properties.setProperty("routeReplanSeconds", Integer.toString(routeReplanSeconds));
        properties.setProperty("miningDistance", Integer.toString(miningDistance));
        properties.setProperty("maxMiningReach", Double.toString(maxMiningReach));
        properties.setProperty("descentMode", Integer.toString(descentMode));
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

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int wrap(int value, int min, int max, int step) {
        int count = (max - min) / step + 1;
        int index = Math.floorMod((value - min) / step, count);
        return min + index * step;
    }
}
