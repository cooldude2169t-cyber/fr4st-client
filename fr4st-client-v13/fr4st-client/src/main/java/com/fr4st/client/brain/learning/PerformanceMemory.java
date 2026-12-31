package com.fr4st.client.brain.learning;

/** Small bounded exponential memory for decisions; persistence is owned by the profile layer. */
public final class PerformanceMemory {
    private long observations;
    private double aimEma, rangeEma, tradeEma;

    public void observe(double aimQuality, double rangeError, double damageTrade) {
        double alpha = observations == 0 ? 1.0 : 0.10;
        aimEma += (clamp(aimQuality, 0, 1) - aimEma) * alpha;
        rangeEma += (Math.abs(rangeError) - rangeEma) * alpha;
        tradeEma += (damageTrade - tradeEma) * alpha;
        observations++;
    }

    public long observations() { return observations; }
    public double aimQuality() { return aimEma; }
    public double rangeError() { return rangeEma; }
    public double damageTrade() { return tradeEma; }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
