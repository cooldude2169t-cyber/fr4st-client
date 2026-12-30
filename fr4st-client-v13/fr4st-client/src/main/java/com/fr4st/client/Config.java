package com.fr4st.client;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st.json");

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
        Config config = new Config();
        try {
            if (Files.exists(FILE)) {
                Config read = new GsonBuilder().create().fromJson(Files.readString(FILE), Config.class);
                if (read != null) config = read;
            } else {
                config.save();
            }
            if (!Double.isFinite(config.turnSpeed)) config.turnSpeed = 14;
            if (!Double.isFinite(config.aimError)) config.aimError = 2.0;
            if (!Double.isFinite(config.attackRange)) config.attackRange = 3.0;
            if (!Double.isFinite(config.espRange)) config.espRange = 64;
            config.diveHeight = Math.max(4, Math.min(40, config.diveHeight));
            config.runUp = Math.max(4, Math.min(64, config.runUp));
            config.boostCooldown = Math.max(5, Math.min(100, config.boostCooldown));
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Bad config, using defaults", e);
        }
        return config;
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(this));
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not save configuration", e);
        }
    }
}
