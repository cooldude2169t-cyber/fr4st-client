package com.fr4st.client;

import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Measured results per mode, saved to config/fr4st-stats.json. */
public final class Stats {
    public static final class Mode {
        public double dealt, taken, spacing;
        public int wins, losses;

        /** Share of all damage in your fights that the bot dealt, 0-100. */
        public int rating() {
            double total = dealt + taken;
            return total == 0 ? 0 : (int) Math.round(100 * dealt / total);
        }
    }

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("fr4st-stats.json");
    private Map<String, Mode> modes = new HashMap<>();

    Stats() {
        try {
            if (Files.exists(file)) {
                Map<String, Mode> read = new GsonBuilder().create().fromJson(
                        Files.readString(file), new TypeToken<Map<String, Mode>>() {}.getType());
                if (read != null) modes = read;
            }
        } catch (Exception e) {
            Fr4stClient.LOG.warn("Bad stats file, starting fresh", e);
        }
    }

    public Mode get(String name) { return modes.computeIfAbsent(name, k -> new Mode()); }

    /** After each result, stand further off when losing the damage trade, closer when winning. */
    void result(String name, boolean won) {
        Mode mode = get(name);
        if (won) mode.wins++; else mode.losses++;
        double change = mode.rating() < 50 ? 0.1 : -0.05;
        mode.spacing = Math.max(-0.3, Math.min(0.5, mode.spacing + change));
        save();
    }

    void save() {
        try {
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(modes));
        } catch (Exception e) {
            Fr4stClient.LOG.warn("Could not save stats", e);
        }
    }
}
