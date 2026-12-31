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
        // Exponential moving averages let new sessions replace stale observations gradually.
        public long recentSamples;
        public double recentAim, recentRangeError, recentDealt, recentTaken;
        private static final double ALPHA = 0.03;

        void observe(boolean aligned, double rangeError, double dealt, double taken) {
            double safeRangeError = finiteOrZero(rangeError);
            double safeDealt = Math.max(0, finiteOrZero(dealt));
            double safeTaken = Math.max(0, finiteOrZero(taken));
            if (recentSamples == 0) {
                recentAim = aligned ? 1 : 0;
                recentRangeError = safeRangeError;
                recentDealt = safeDealt;
                recentTaken = safeTaken;
            } else {
                recentAim += ALPHA * ((aligned ? 1 : 0) - recentAim);
                recentRangeError += ALPHA * (safeRangeError - recentRangeError);
                recentDealt += ALPHA * (safeDealt - recentDealt);
                recentTaken += ALPHA * (safeTaken - recentTaken);
            }
            if (recentSamples < Long.MAX_VALUE) recentSamples++;
        }

        void normalize() {
            aimSamples = Math.max(0, aimSamples);
            spacingSamples = Math.max(0, spacingSamples);
            engagements = Math.max(0, engagements);
            targetEliminations = Math.max(0, targetEliminations);
            playerDeaths = Math.max(0, playerDeaths);
            aimAligned = clamp(finiteOrZero(aimAligned), 0, aimSamples);
            inPreferredRange = clamp(finiteOrZero(inPreferredRange), 0, spacingSamples);
            damageDealt = Math.max(0, finiteOrZero(damageDealt));
            damageTaken = Math.max(0, finiteOrZero(damageTaken));
            recentSamples = Math.max(0, recentSamples);
            recentAim = clamp(finiteOrZero(recentAim), 0, 1);
            recentRangeError = clamp(finiteOrZero(recentRangeError), -1_000_000, 1_000_000);
            recentDealt = Math.max(0, finiteOrZero(recentDealt));
            recentTaken = Math.max(0, finiteOrZero(recentTaken));
        }

        public boolean ready() { return recentSamples >= 100; }
        public boolean weakAim() { return ready() && recentAim < 0.55; }
        public boolean losingTrades() {
            double total = recentDealt + recentTaken;
            return ready() && recentTaken > 0 && total > 0 && recentDealt / total < 0.45;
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
            return samples == 0 ? 0 : (int) Math.round(100 * value / samples);
        }
        private static double finiteOrZero(double value) {
            return Double.isFinite(value) ? value : 0;
        }
        private static double clamp(double value, double min, double max) {
            return Math.max(min, Math.min(max, value));
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st-performance.json");
    private final Map<String, Record> records = new HashMap<>();

    public PerformanceTracker() {
        try {
            if (Files.exists(FILE)) {
                Map<String, Record> loaded = new GsonBuilder().create().fromJson(
                        Files.readString(FILE), new TypeToken<Map<String, Record>>(){}.getType());
                if (loaded != null) {
                    loaded.forEach((key, value) -> {
                        if (key != null && value != null) {
                            value.normalize();
                            records.put(key, value);
                        }
                    });
                }
            }
        } catch (Exception e) { Fr4stClient.LOG.warn("Could not load performance history", e); }
    }

    public Record get(AiProfile profile) { return records.computeIfAbsent(profile.name(), k -> new Record()); }
    public void sample(AiProfile profile, boolean aligned, boolean positioned, double dealt, double taken) {
        Record r = get(profile);
        r.aimSamples++; if (aligned) r.aimAligned++;
        r.spacingSamples++; if (positioned) r.inPreferredRange++;
        r.damageDealt += Math.max(0, Double.isFinite(dealt) ? dealt : 0);
        r.damageTaken += Math.max(0, Double.isFinite(taken) ? taken : 0);
        r.normalize();
        if (r.aimSamples % 100 == 0) save();
    }
    /** rangeError is actual minus preferred distance, in blocks. */
    public void observe(AiProfile profile, boolean aligned, double rangeError, double dealt, double taken) {
        get(profile).observe(aligned, rangeError, dealt, taken);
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
