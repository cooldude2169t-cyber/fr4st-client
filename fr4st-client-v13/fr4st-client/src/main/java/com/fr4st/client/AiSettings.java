package com.fr4st.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;

/** Persistent AI choices and bounded training controls. */
public final class AiSettings {
    public enum Personality { AGGRESSIVE, DEFENSIVE, TACTICAL, ADAPTIVE, MECHANICAL, MIXED_SPECIALIST, HT1_COMPETITIVE }
    public enum MaceTechnique { WIND_CHARGE, SMASH_CHAIN, HEIGHT_CONTROL, COUNTER, HT1 }
    public enum SpearTechnique { AIR_DRAIN, CHARGE_PRESSURE, REACH_CONTROL, DISENGAGE, HT1 }
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st-ai.json");

    public AiProfile profile = AiProfile.SWORD_PVP;
    public Personality personality = Personality.HT1_COMPETITIVE;
    public MaceTechnique maceTechnique = MaceTechnique.HT1;
    public SpearTechnique spearTechnique = SpearTechnique.HT1;
    public boolean trainingTelemetry = true;
    public boolean adaptiveLearning = true;
    public boolean edgeSafety = true;
    /** Experimental: lets the synthetic-trained network replace the sword combat logic. */
    public boolean neuralSword = false;
    /** Multiplier for the configured reaction delay; clamped to 0.5..2.0. */
    public double reactionScale = 1.0;
    /** Maximum lead time used for moving-target aim prediction. */
    public double aimLeadTicks = 3.0;
    /** How strongly measured positioning performance may adjust preferred range. */
    public double learningRate = 0.15;
    /** Optional presentation and practice controls. */
    public boolean compactHud = true;
    public boolean showBotStatus = true;
    public boolean showTrainingStats = true;
    public boolean variedPractice = true;

    public static AiSettings load() {
        try {
            if (Files.exists(FILE)) {
                String jsonText = Files.readString(FILE);
                JsonObject json = JsonParser.parseString(jsonText).getAsJsonObject();
                // Migrate the retired standalone Elytra profile to the closest new aerial-mace profile.
                if (json.has("profile") && "ELYTRA_PVP".equals(json.get("profile").getAsString())) {
                    json.addProperty("profile", AiProfile.ROCKET_MACE_PVP.name());
                }
                AiSettings value = new GsonBuilder().create().fromJson(json, AiSettings.class);
                if (value != null) {
                    if (value.profile == null) value.profile = AiProfile.SWORD_PVP;
                    if (value.personality == null) value.personality = Personality.HT1_COMPETITIVE;
                    if (value.maceTechnique == null) value.maceTechnique = MaceTechnique.HT1;
                    if (value.spearTechnique == null) value.spearTechnique = SpearTechnique.HT1;
                    if (!Double.isFinite(value.reactionScale)) value.reactionScale = 1.0;
                    if (!Double.isFinite(value.aimLeadTicks)) value.aimLeadTicks = 3.0;
                    if (!Double.isFinite(value.learningRate)) value.learningRate = 0.15;
                    value.reactionScale = clamp(value.reactionScale, 0.5, 2.0);
                    value.aimLeadTicks = clamp(value.aimLeadTicks, 0.0, 5.0);
                    value.learningRate = clamp(value.learningRate, 0.0, 0.5);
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

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
