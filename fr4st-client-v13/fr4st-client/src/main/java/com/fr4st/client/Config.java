package com.fr4st.client;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st.json");

    public double turnSpeed = 14;     // max degrees per tick
    public int reactionTicks = 4;     // delay before engaging a new target
    public double aimError = 2.0;     // degrees
    public double attackRange = 3.0;  // blocks

    public double espRange = 64;
    public int storageChunkRadius = 4;
    public boolean tracers = false;
    public int playerColor = 0xFFFF5555;
    public int mobColor = 0xFFFFAA00;
    public int itemColor = 0xFF55FF55;
    public int storageColor = 0xFF55FFFF;
    public int crystalColor = 0xFFFF55FF;
    public double aimAssistSpeed = 3;  // max degrees per tick
    public double aimAssistFov = 45;   // degrees from crosshair
    public int clicksPerSecond = 8;    // 1-20

    public static Config load() {
        Config config = new Config();
        try {
            if (Files.exists(FILE)) {
                Config read = new GsonBuilder().create().fromJson(Files.readString(FILE), Config.class);
                if (read != null) config = read;
            } else {
                Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(config));
            }
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Bad config, using defaults", e);
        }
        return config;
    }
}
