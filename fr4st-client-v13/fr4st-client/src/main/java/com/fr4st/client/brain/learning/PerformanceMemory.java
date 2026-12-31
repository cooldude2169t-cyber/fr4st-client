package com.fr4st.client.brain.learning;

/** Per-kit state and outcome memory with separate observation and match-result updates. */
public final class PerformanceMemory {
    private long observations;
    private long outcomes;
    private double aimEma, rangeEma, tradeEma;

    /** Called during combat; only updates signals that are genuinely observable each tick. */
    public void observeDecision(double aimQuality, double rangeError) {
        double alpha = observations == 0 ? 1.0 : 0.10;
        aimEma += (clamp(aimQuality, 0, 1) - aimEma) * alpha;
        rangeEma += (Math.abs(rangeError) - rangeEma) * alpha;
        observations++;
    }

    /** Called once per completed engagement, not once per game tick. */
    public void recordOutcome(double damageTrade) {
        double alpha = outcomes == 0 ? 1.0 : 0.18;
        tradeEma += (damageTrade - tradeEma) * alpha;
        outcomes++;
    }

    /** Backwards-compatible combined update for callers that have a complete sample. */
    public void observe(double aimQuality, double rangeError, double damageTrade) {
        observeDecision(aimQuality, rangeError);
        recordOutcome(damageTrade);
    }

    public long observations() { return observations; }
    public long outcomes() { return outcomes; }
    public double aimQuality() { return aimEma; }
    public double rangeError() { return rangeEma; }
    public double damageTrade() { return tradeEma; }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
