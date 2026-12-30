package com.fr4st.client;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;

/** Persistent AI choices, separate from visual/client module configuration. */
public final class AiSettings {
    public enum Personality { AGGRESSIVE, DEFENSIVE, TACTICAL, ADAPTIVE, MECHANICAL, MIXED_SPECIALIST, HT1_COMPETITIVE }
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st-ai.json");
    public AiProfile profile = AiProfile.SWORD_PVP;
    public Personality personality = Personality.ADAPTIVE;
    public boolean trainingTelemetry = true;
    public double reactionScale = 1.0;

    public static AiSettings load() {
        try {
            if (Files.exists(FILE)) {
                AiSettings value = new GsonBuilder().create().fromJson(Files.readString(FILE), AiSettings.class);
                if (value != null) {
                    if (value.profile == null) value.profile = AiProfile.SWORD_PVP;
                    if (value.personality == null) value.personality = Personality.ADAPTIVE;
                    if (!Double.isFinite(value.reactionScale)) value.reactionScale = 1.0;
                    value.reactionScale = Math.max(0.5, Math.min(2.0, value.reactionScale));
                    return value;
                }
            }
        } catch (Exception e) {
            Fr4stClient.LOG.warn("Could not load AI settings; using defaults", e);
        }
        AiSettings value = new AiSettings();
        value.save();
        return value;
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(this));
        } catch (Exception e) {
            Fr4stClient.LOG.warn("Could not save AI settings", e);
        }
    }
}
