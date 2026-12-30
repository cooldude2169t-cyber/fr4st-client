package com.fr4st.client;

import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Stores only observed signals. Unknown objectives are reported as unavailable, never fabricated. */
public final class PerformanceTracker {
    public static final class Record {
        public long aimSamples, spacingSamples, engagements;
        public double aimAligned, inPreferredRange, damageDealt, damageTaken;
        public int targetEliminations, playerDeaths;
        // Recent-fight averages, so old sessions fade out of the analysis.
        public long recentSamples;
        public double recentAim, recentRangeError, recentDealt, recentTaken;
        private static final double ALPHA = 0.005;

        void observe(boolean aligned, double rangeError, double dealt, double taken) {
            double a = recentSamples++ == 0 ? 1 : Math.max(ALPHA, 1.0 / recentSamples);
            recentAim += a * ((aligned ? 1 : 0) - recentAim);
            recentRangeError += a * (rangeError - recentRangeError);
            recentDealt = recentDealt * (1 - ALPHA) + dealt;
            recentTaken = recentTaken * (1 - ALPHA) + taken;
        }
        public boolean ready() { return recentSamples >= 100; }
        public boolean weakAim() { return ready() && recentAim < 0.55; }
        public boolean losingTrades() {
            return ready() && recentTaken > 0 && recentDealt / (recentDealt + recentTaken) < 0.45;
        }

        public int aimScore() { return percent(aimAligned, aimSamples); }
        public int positioningScore() { return percent(inPreferredRange, spacingSamples); }
        public int damageTradeScore() {
            double total = damageDealt + damageTaken;
            return total <= 0 ? 0 : (int) Math.round(100 * damageDealt / total);
        }
        public int observedCombatScore() {
            int n = 0, sum = 0;
            if (aimSamples > 0) { sum += aimScore(); n++; }
            if (spacingSamples > 0) { sum += positioningScore(); n++; }
            if (damageDealt + damageTaken > 0) { sum += damageTradeScore(); n++; }
            return n == 0 ? 0 : Math.round((float) sum / n);
        }
        private static int percent(double value, long samples) {
            return samples == 0 ? 0 : (int)Math.round(100 * value / samples);
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st-performance.json");
    private final Map<String, Record> records = new HashMap<>();

    public PerformanceTracker() {
        try {
            if (Files.exists(FILE)) {
                Map<String, Record> loaded = new GsonBuilder().create().fromJson(
                        Files.readString(FILE), new TypeToken<Map<String, Record>>(){}.getType());
                if (loaded != null) records.putAll(loaded);
            }
        } catch (Exception e) { Fr4stClient.LOG.warn("Could not load performance history", e); }
    }

    public Record get(AiProfile profile) { return records.computeIfAbsent(profile.name(), k -> new Record()); }
    public void sample(AiProfile profile, boolean aligned, boolean positioned, double dealt, double taken) {
        Record r = get(profile);
        r.aimSamples++; if (aligned) r.aimAligned++;
        r.spacingSamples++; if (positioned) r.inPreferredRange++;
        r.damageDealt += Math.max(0, dealt); r.damageTaken += Math.max(0, taken);
        if (r.aimSamples % 100 == 0) save();
    }
    /** rangeError is actual minus preferred distance, in blocks. */
    public void observe(AiProfile profile, boolean aligned, double rangeError, double dealt, double taken) {
        get(profile).observe(aligned, rangeError, Math.max(0, dealt), Math.max(0, taken));
    }
    public void engagement(AiProfile profile) { get(profile).engagements++; save(); }
    public void result(AiProfile profile, boolean targetEliminated) {
        Record r = get(profile); if (targetEliminated) r.targetEliminations++; else r.playerDeaths++; save();
    }
    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(records));
        } catch (Exception e) { Fr4stClient.LOG.warn("Could not save performance history", e); }
    }
}
