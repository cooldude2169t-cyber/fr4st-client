package com.fr4st.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st.json");
    private static final Path BACKUP = FILE.resolveSibling("fr4st.json.bak");
    private static final Path TEMP = FILE.resolveSibling("fr4st.json.tmp");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public double turnSpeed = 14;
    public int reactionTicks = 4;
    public double aimError = 2.0;
    public double attackRange = 3.0;

    public double espRange = 64;
    public int storageChunkRadius = 4;
    public boolean tracers = false;
    public int playerColor = 0xFFFF5555;
    public int mobColor = 0xFFFFAA00;
    public int itemColor = 0xFF55FF55;
    public int storageColor = 0xFF55FFFF;
    public int crystalColor = 0xFFFF55FF;
    public double aimAssistSpeed = 3;
    public double aimAssistFov = 45;
    public int clicksPerSecond = 8;

    // Advanced movement tuning used by aerial practice profiles.
    public boolean strafe = true;
    public int diveHeight = 14;
    public int runUp = 24;
    public int boostCooldown = 25;

    public static Config load() {
        if (!Files.exists(FILE)) {
            Config defaults = new Config();
            defaults.save();
            return defaults;
        }

        try {
            Config loaded = read(FILE);
            if (loaded == null) throw new IOException("Config document was empty");
            loaded.normalize();
            return loaded;
        } catch (IOException | RuntimeException primaryError) {
            Fr4stClient.LOG.warn("Could not read Fr4st config; attempting backup", primaryError);
            try {
                Config recovered = read(BACKUP);
                if (recovered != null) {
                    recovered.normalize();
                    Fr4stClient.LOG.warn("Recovered Fr4st config from backup");
                    recovered.save();
                    return recovered;
                }
            } catch (IOException | RuntimeException backupError) {
                Fr4stClient.LOG.warn("Fr4st config backup is also invalid; using defaults", backupError);
            }
            Config defaults = new Config();
            defaults.save();
            return defaults;
        }
    }

    private static Config read(Path path) throws IOException {
        return GSON.fromJson(Files.readString(path), Config.class);
    }

    private void normalize() {
        turnSpeed = clamp(turnSpeed, 14, 1, 90);
        reactionTicks = clamp(reactionTicks, 4, 1, 20);
        aimError = clamp(aimError, 2, 0, 30);
        attackRange = clamp(attackRange, 3, 1, 6);
        espRange = clamp(espRange, 64, 8, 128);
        storageChunkRadius = clamp(storageChunkRadius, 4, 1, 16);
        aimAssistSpeed = clamp(aimAssistSpeed, 3, 0.1, 20);
        aimAssistFov = clamp(aimAssistFov, 45, 1, 180);
        clicksPerSecond = clamp(clicksPerSecond, 8, 1, 20);
        diveHeight = clamp(diveHeight, 14, 4, 40);
        runUp = clamp(runUp, 24, 4, 64);
        boostCooldown = clamp(boostCooldown, 25, 5, 100);
    }

    private static double clamp(double value, double fallback, double min, double max) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
    }

    private static int clamp(int value, int fallback, int min, int max) {
        return Math.max(min, Math.min(max, value == 0 ? fallback : value));
    }

    public synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(TEMP, GSON.toJson(this));
            if (Files.exists(FILE)) {
                Files.copy(FILE, BACKUP, StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(TEMP, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(TEMP, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            try { Files.deleteIfExists(TEMP); } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            Fr4stClient.LOG.warn("Could not safely save configuration", e);
        }
    }
}
