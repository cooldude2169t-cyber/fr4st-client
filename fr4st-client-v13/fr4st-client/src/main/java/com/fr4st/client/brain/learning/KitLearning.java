package com.fr4st.client.brain.learning;

import java.util.EnumMap;
import java.util.Map;
import java.nio.file.Files;
import java.nio.file.Path;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import com.fr4st.client.Fr4stClient;

/** Independent online outcome memory for each combat kit. */
public final class KitLearning {
    public enum Kit { MACE, ROCKET_MACE, SPEED_MACE, SPEAR_MACE }
    public record Summary(long samples, double successRate, double meanDamageTrade) {}
    private static final class Record {
        long samples, wins;
        double tradeEma;
    }
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st-brain-learning.json");
    private final Map<Kit, Record> records = new EnumMap<>(Kit.class);

    public KitLearning() {
        try {
            if (Files.exists(FILE)) {
                Map<Kit, Record> loaded = new GsonBuilder().create().fromJson(
                        Files.readString(FILE), new TypeToken<Map<Kit, Record>>(){}.getType());
                if (loaded != null) records.putAll(loaded);
            }
        } catch (Exception e) {
            Fr4stClient.LOG.warn("Could not load per-kit brain learning", e);
        }
    }

    public void observe(Kit kit, boolean success, double damageDealt, double damageTaken) {
        Record r = records.computeIfAbsent(kit, ignored -> new Record());
        r.samples++;
        if (success) r.wins++;
        double trade = damageDealt - damageTaken;
        r.tradeEma += (trade - r.tradeEma) * (r.samples == 1 ? 1.0 : 0.12);
        save();
    }

    public Summary summary(Kit kit) {
        Record r = records.computeIfAbsent(kit, ignored -> new Record());
        return new Summary(r.samples, r.samples == 0 ? 0 : (double) r.wins / r.samples, r.tradeEma);
    }

    public void reset(Kit kit) { records.remove(kit); save(); }

    private void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(records));
        } catch (Exception e) {
            Fr4stClient.LOG.warn("Could not save per-kit brain learning", e);
        }
    }
}
