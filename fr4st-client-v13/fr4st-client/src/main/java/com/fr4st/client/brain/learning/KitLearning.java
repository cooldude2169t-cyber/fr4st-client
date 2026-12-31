package com.fr4st.client.brain.learning;

import java.util.EnumMap;
import java.util.Map;

/** Independent online outcome memory for each combat kit. */
public final class KitLearning {
    public enum Kit { MACE, ROCKET_MACE, SPEED_MACE, SPEAR_MACE }
    public record Summary(long samples, double successRate, double meanDamageTrade) {}
    private static final class Record {
        long samples, wins;
        double tradeEma;
    }
    private final Map<Kit, Record> records = new EnumMap<>(Kit.class);

    public void observe(Kit kit, boolean success, double damageDealt, double damageTaken) {
        Record r = records.computeIfAbsent(kit, ignored -> new Record());
        r.samples++;
        if (success) r.wins++;
        double trade = damageDealt - damageTaken;
        r.tradeEma += (trade - r.tradeEma) * (r.samples == 1 ? 1.0 : 0.12);
    }

    public Summary summary(Kit kit) {
        Record r = records.computeIfAbsent(kit, ignored -> new Record());
        return new Summary(r.samples, r.samples == 0 ? 0 : (double) r.wins / r.samples, r.tradeEma);
    }

    public void reset(Kit kit) { records.remove(kit); }
}
