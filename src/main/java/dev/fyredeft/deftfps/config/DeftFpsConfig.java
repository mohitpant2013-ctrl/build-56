package dev.fyredeft.deftfps.config;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** Persistent DEFTFPS client settings. */
public final class DeftFpsConfig {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("deftfps.properties");
    private static final Path TEMP_FILE = FILE.resolveSibling("deftfps.properties.tmp");
    private static final Properties VALUES = new Properties();
    private static volatile boolean disableTextureAnimations;
    private static volatile boolean showPerformanceHud;
    private static volatile boolean entityLodEnabled;
    private static volatile boolean leafCullingEnabled = true;
    private static volatile int entityLodDistance = 48;
    private static volatile int entityLodDistanceSquared = 48 * 48;
    /**
     * Region batching is skipped below this render distance (in chunks). Below it
     * there are too few chunks for merging to pay for its own bookkeeping, and on
     * weak iGPUs the overhead costs more fps than vanilla loses to draw calls.
     */
    private static volatile int batchMinViewDistance = 5;
    private static volatile String activeProfile = "Custom";
    private static int batchDepth;
    private static boolean batchDirty;

    private DeftFpsConfig() { }

    public static synchronized void load() {
        VALUES.clear();
        if (Files.isRegularFile(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) {
                VALUES.load(in);
            } catch (IOException e) {
                System.err.println("[DEFTFPS] Could not read config: " + e.getMessage());
            }
        }
        disableTextureAnimations = Boolean.parseBoolean(VALUES.getProperty("disableTextureAnimations", "false"));
        showPerformanceHud = Boolean.parseBoolean(VALUES.getProperty("showPerformanceHud", "false"));
        entityLodEnabled = Boolean.parseBoolean(VALUES.getProperty("entityLodEnabled", "false"));
        leafCullingEnabled = Boolean.parseBoolean(VALUES.getProperty("leafCullingEnabled", "true"));
        entityLodDistance = clampLodDistance(parseInt(VALUES.getProperty("entityLodDistance"), 48));
        entityLodDistanceSquared = entityLodDistance * entityLodDistance;
        batchMinViewDistance = clampBatchMinViewDistance(parseInt(VALUES.getProperty("batchMinViewDistance"), 5));
        String profile = VALUES.getProperty("activeProfile", "Custom");
        activeProfile = ("Potato".equals(profile) || "Balanced".equals(profile) || "Quality".equals(profile))
                ? profile : "Custom";
    }

    private static int parseInt(String value, int fallback) {
        try { return Integer.parseInt(value); }
        catch (RuntimeException ignored) { return fallback; }
    }

    private static int clampLodDistance(int distance) {
        return distance <= 24 ? 24 : distance <= 32 ? 32 : distance <= 48 ? 48 : 64;
    }

    private static int clampBatchMinViewDistance(int distance) {
        if (distance < 2) return 2;
        if (distance > 32) return 32;
        return distance;
    }

    public static synchronized void beginBatch() {
        batchDepth++;
    }

    public static synchronized void endBatch() {
        if (batchDepth == 0) return;
        batchDepth--;
        if (batchDepth == 0 && batchDirty) {
            batchDirty = false;
            save();
        }
    }

    public static synchronized void save() {
        if (batchDepth > 0) {
            batchDirty = true;
            return;
        }
        VALUES.setProperty("disableTextureAnimations", Boolean.toString(disableTextureAnimations));
        VALUES.setProperty("showPerformanceHud", Boolean.toString(showPerformanceHud));
        VALUES.setProperty("entityLodEnabled", Boolean.toString(entityLodEnabled));
        VALUES.setProperty("leafCullingEnabled", Boolean.toString(leafCullingEnabled));
        VALUES.setProperty("entityLodDistance", Integer.toString(entityLodDistance));
        VALUES.setProperty("batchMinViewDistance", Integer.toString(batchMinViewDistance));
        VALUES.setProperty("activeProfile", activeProfile);
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(TEMP_FILE)) {
                VALUES.store(out, "DEFTFPS configuration");
            }
            try {
                Files.move(TEMP_FILE, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(TEMP_FILE, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            System.err.println("[DEFTFPS] Could not save config: " + e.getMessage());
            try { Files.deleteIfExists(TEMP_FILE); } catch (IOException ignored) { }
        }
    }

    public static boolean disableTextureAnimations() { return disableTextureAnimations; }
    public static synchronized void setDisableTextureAnimations(boolean disabled) {
        disableTextureAnimations = disabled;
        save();
    }

    public static boolean showPerformanceHud() { return showPerformanceHud; }
    public static synchronized void setShowPerformanceHud(boolean enabled) {
        showPerformanceHud = enabled;
        save();
    }

    public static boolean entityLodEnabled() { return entityLodEnabled; }
    public static synchronized void setEntityLodEnabled(boolean enabled) {
        entityLodEnabled = enabled;
        save();
    }

    public static boolean leafCullingEnabled() { return leafCullingEnabled; }
    public static synchronized void setLeafCullingEnabled(boolean enabled) {
        leafCullingEnabled = enabled;
        save();
    }

    public static int entityLodDistance() { return entityLodDistance; }
    public static int entityLodDistanceSquared() { return entityLodDistanceSquared; }
    public static synchronized void setEntityLodDistance(int distance) {
        entityLodDistance = clampLodDistance(distance);
        entityLodDistanceSquared = entityLodDistance * entityLodDistance;
        save();
    }

    public static int batchMinViewDistance() { return batchMinViewDistance; }
    public static synchronized void setBatchMinViewDistance(int distance) {
        batchMinViewDistance = clampBatchMinViewDistance(distance);
        save();
    }

    public static String activeProfile() { return activeProfile; }
    public static synchronized void setActiveProfile(String profile) {
        if (!"Potato".equals(profile) && !"Balanced".equals(profile)
                && !"Quality".equals(profile) && !"Custom".equals(profile)) {
            profile = "Custom";
        }
        activeProfile = profile;
        save();
    }
}
