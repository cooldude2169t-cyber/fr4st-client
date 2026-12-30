package com.fr4st.client;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/** Small deterministic MLP policy: 8 inputs, two 32-unit ReLU layers, 6 action logits. */
public final class SwordNeuralPolicy {
    public static final int APPROACH = 0, RETREAT = 1, STRAFE_LEFT = 2,
            STRAFE_RIGHT = 3, HOLD = 4, ATTACK = 5;
    private static final int INPUTS = 8, HIDDEN = 32, ACTIONS = 6;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st-sword-network.json");

    private double[][] w1 = new double[HIDDEN][INPUTS];
    private double[] b1 = new double[HIDDEN];
    private double[][] w2 = new double[HIDDEN][HIDDEN];
    private double[] b2 = new double[HIDDEN];
    private double[][] w3 = new double[ACTIONS][HIDDEN];
    private double[] b3 = new double[ACTIONS];
    private long trainingEpisodes;
    private boolean trained;

    public SwordNeuralPolicy() { initialize(new Random(0x46523453544L)); }

    private void initialize(Random random) {
        init(w1, random, Math.sqrt(2.0 / INPUTS));
        init(w2, random, Math.sqrt(2.0 / HIDDEN));
        init(w3, random, Math.sqrt(1.0 / HIDDEN));
    }

    private static void init(double[][] weights, Random random, double scale) {
        for (double[] row : weights)
            for (int i = 0; i < row.length; i++) row[i] = random.nextGaussian() * scale * 0.12;
    }

    public boolean isTrained() { return trained && trainingEpisodes > 0; }
    public long trainingEpisodes() { return trainingEpisodes; }

    public int choose(double[] input) {
        double[] probabilities = forward(input).probabilities;
        int best = 0;
        for (int i = 1; i < probabilities.length; i++)
            if (probabilities[i] > probabilities[best]) best = i;
        return best;
    }

    int sample(double[] input, Random random) {
        double[] p = forward(input).probabilities;
        double value = random.nextDouble(), total = 0;
        for (int i = 0; i < p.length; i++) {
            total += p[i];
            if (value <= total) return i;
        }
        return p.length - 1;
    }

    void trainEpisode(java.util.List<double[]> states, java.util.List<Integer> actions,
                      java.util.List<Double> rewards, double learningRate) {
        double running = 0;
        double[] returns = new double[rewards.size()];
        for (int i = rewards.size() - 1; i >= 0; i--) {
            running = rewards.get(i) + 0.97 * running;
            returns[i] = Math.max(-20, Math.min(20, running));
        }
        for (int i = 0; i < states.size(); i++) update(states.get(i), actions.get(i), returns[i], learningRate);
        trainingEpisodes++;
        trained = true;
    }

    private void update(double[] input, int action, double rewardReturn, double rate) {
        Cache c = forward(input);
        double[] d3 = c.probabilities.clone();
        d3[action] -= 1.0;
        for (int i = 0; i < d3.length; i++) d3[i] *= rewardReturn;

        double[] d2 = new double[HIDDEN];
        for (int j = 0; j < HIDDEN; j++) {
            double sum = 0;
            for (int i = 0; i < ACTIONS; i++) sum += w3[i][j] * d3[i];
            d2[j] = c.z2[j] > 0 ? sum : 0;
        }
        double[] d1 = new double[HIDDEN];
        for (int j = 0; j < HIDDEN; j++) {
            double sum = 0;
            for (int i = 0; i < HIDDEN; i++) sum += w2[i][j] * d2[i];
            d1[j] = c.z1[j] > 0 ? sum : 0;
        }

        for (int i = 0; i < ACTIONS; i++) {
            for (int j = 0; j < HIDDEN; j++) w3[i][j] = clamp(w3[i][j] - rate * d3[i] * c.a2[j]);
            b3[i] = clamp(b3[i] - rate * d3[i]);
        }
        for (int i = 0; i < HIDDEN; i++) {
            for (int j = 0; j < HIDDEN; j++) w2[i][j] = clamp(w2[i][j] - rate * d2[i] * c.a1[j]);
            b2[i] = clamp(b2[i] - rate * d2[i]);
        }
        for (int i = 0; i < HIDDEN; i++) {
            for (int j = 0; j < INPUTS; j++) w1[i][j] = clamp(w1[i][j] - rate * d1[i] * input[j]);
            b1[i] = clamp(b1[i] - rate * d1[i]);
        }
    }

    private Cache forward(double[] input) {
        if (input == null || input.length != INPUTS) throw new IllegalArgumentException("Expected 8 normalized inputs");
        double[] z1 = new double[HIDDEN], a1 = new double[HIDDEN];
        double[] z2 = new double[HIDDEN], a2 = new double[HIDDEN];
        for (int i = 0; i < HIDDEN; i++) {
            z1[i] = b1[i];
            for (int j = 0; j < INPUTS; j++) z1[i] += w1[i][j] * finite(input[j]);
            a1[i] = Math.max(0, z1[i]);
        }
        for (int i = 0; i < HIDDEN; i++) {
            z2[i] = b2[i];
            for (int j = 0; j < HIDDEN; j++) z2[i] += w2[i][j] * a1[j];
            a2[i] = Math.max(0, z2[i]);
        }
        double[] logits = new double[ACTIONS];
        double max = -Double.MAX_VALUE;
        for (int i = 0; i < ACTIONS; i++) {
            logits[i] = b3[i];
            for (int j = 0; j < HIDDEN; j++) logits[i] += w3[i][j] * a2[j];
            max = Math.max(max, logits[i]);
        }
        double total = 0;
        for (int i = 0; i < ACTIONS; i++) { logits[i] = Math.exp(Math.max(-40, logits[i] - max)); total += logits[i]; }
        for (int i = 0; i < ACTIONS; i++) logits[i] /= total;
        return new Cache(z1, a1, z2, a2, logits);
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(this));
        } catch (Exception e) { Fr4stClient.LOG.warn("Could not save sword neural policy", e); }
    }

    public static SwordNeuralPolicy load() {
        var gson = new GsonBuilder().create();
        try {
            if (Files.exists(FILE)) {
                SwordNeuralPolicy value = gson.fromJson(Files.readString(FILE), SwordNeuralPolicy.class);
                if (value != null && value.valid()) return value;
            }
        } catch (Exception e) {
            Fr4stClient.LOG.warn("Could not load local sword neural policy; checking bundled model", e);
        }
        try (var stream = SwordNeuralPolicy.class.getResourceAsStream("/assets/fr4st/sword-network.json")) {
            if (stream != null) {
                SwordNeuralPolicy bundled = gson.fromJson(
                        new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8),
                        SwordNeuralPolicy.class);
                if (bundled != null && bundled.valid()) {
                    bundled.save();
                    return bundled;
                }
            }
        } catch (Exception e) {
            Fr4stClient.LOG.warn("Could not load repository-trained sword model", e);
        }
        return new SwordNeuralPolicy();
    }

    public void copyFrom(SwordNeuralPolicy other) {
        this.w1 = copy(other.w1); this.b1 = other.b1.clone();
        this.w2 = copy(other.w2); this.b2 = other.b2.clone();
        this.w3 = copy(other.w3); this.b3 = other.b3.clone();
        this.trainingEpisodes = other.trainingEpisodes; this.trained = other.trained;
    }

    public SwordNeuralPolicy copy() {
        SwordNeuralPolicy result = new SwordNeuralPolicy();
        result.copyFrom(this);
        return result;
    }

    void perturb(Random random, double scale) {
        perturb(w1, random, scale); perturb(w2, random, scale); perturb(w3, random, scale);
        for (int i = 0; i < b1.length; i++) b1[i] = clamp(b1[i] + random.nextGaussian() * scale * 0.1);
        for (int i = 0; i < b2.length; i++) b2[i] = clamp(b2[i] + random.nextGaussian() * scale * 0.1);
        for (int i = 0; i < b3.length; i++) b3[i] = clamp(b3[i] + random.nextGaussian() * scale * 0.1);
    }

    private static void perturb(double[][] values, Random random, double scale) {
        for (double[] row : values) for (int i = 0; i < row.length; i++)
            row[i] = clamp(row[i] + random.nextGaussian() * scale);
    }

    private boolean valid() {
        return w1 != null && w1.length == HIDDEN && b1 != null && b1.length == HIDDEN
                && w2 != null && w2.length == HIDDEN && b2 != null && b2.length == HIDDEN
                && w3 != null && w3.length == ACTIONS && b3 != null && b3.length == ACTIONS;
    }

    private static double[][] copy(double[][] source) {
        double[][] result = new double[source.length][];
        for (int i = 0; i < source.length; i++) result[i] = source[i].clone();
        return result;
    }
    private static double finite(double value) { return Double.isFinite(value) ? Math.max(-1, Math.min(1, value)) : 0; }
    private static double clamp(double value) { return Double.isFinite(value) ? Math.max(-5, Math.min(5, value)) : 0; }

    private record Cache(double[] z1, double[] a1, double[] z2, double[] a2, double[] probabilities) {}
}
