package com.fr4st.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Deterministic mirror-tournament trainer. Each policy copy faces the same
 * synthetic sparring profile; no player entities are simulated.
 */
public final class SwordSelfPlayTrainer {
    public record Result(int episodes, int challengerWins, double meanReward) {}
    private enum OpponentStyle { PRESSURE, ORBIT, COUNTER, ADAPTIVE, MIXED }

    public Session begin(SwordNeuralPolicy champion) {
        return new Session(champion);
    }

    public final class Session {
        private final SwordNeuralPolicy champion;
        private final Random seeds = new Random(0x5A17B07L);
        private int completed;
        private int challengerWins;
        private double totalReward;

        private Session(SwordNeuralPolicy champion) { this.champion = champion; }

        public void step(int count) {
            for (int n = 0; n < count && completed < 400; n++) {
                long seed = seeds.nextLong();
                SwordNeuralPolicy incumbent = champion.copy();
                SwordNeuralPolicy challenger = champion.copy();
                challenger.perturb(new Random(seed ^ 0xC0FFEE), 0.018);
                OpponentStyle style = OpponentStyle.values()[completed % OpponentStyle.values().length];
                Episode incumbentRun = simulate(incumbent, new Random(seed), seed, style);
                Episode challengerRun = simulate(challenger, new Random(seed ^ 0x9E3779B97F4A7C15L), seed, style);
                incumbent.trainEpisode(incumbentRun.states, incumbentRun.actions, incumbentRun.rewards, 0.0008);
                challenger.trainEpisode(challengerRun.states, challengerRun.actions, challengerRun.rewards, 0.0008);
                totalReward += Math.max(incumbentRun.score, challengerRun.score);
                if (challengerRun.score > incumbentRun.score) {
                    champion.copyFrom(challenger);
                    challengerWins++;
                } else {
                    champion.copyFrom(incumbent);
                }
                completed++;
            }
            if (completed == 400) champion.save();
        }

        public int completed() { return completed; }
        public int challengerWins() { return challengerWins; }
        public double meanReward() { return completed == 0 ? 0 : totalReward / completed; }
        public boolean isComplete() { return completed >= 400; }
        public Result result() { return new Result(completed, challengerWins, meanReward()); }
    }

    private Episode simulate(SwordNeuralPolicy policy, Random random, long scenarioSeed, OpponentStyle style) {
        double distance = 3.0 + random.nextDouble() * 4.0;
        double alignment = 0.55 + random.nextDouble() * 0.4;
        double cooldown = random.nextDouble();
        double playerHealth = 20.0;
        double zombieHealth = 20.0;
        double zombieClosing = (random.nextDouble() - 0.5) * 0.12;
        int zombieSwingIn = 5 + random.nextInt(10);
        int strafeMomentum = 0;
        boolean zombieSwinging = false;

        List<double[]> states = new ArrayList<>();
        List<Integer> actions = new ArrayList<>();
        List<Double> rewards = new ArrayList<>();
        double score = 0;

        for (int tick = 0; tick < 100 && playerHealth > 0 && zombieHealth > 0; tick++) {
            double[] state = {
                    clamp(distance / 8.0), clamp(alignment), clamp(cooldown),
                    clamp(zombieClosing / 0.2), clamp(playerHealth / 20.0),
                    clamp(zombieHealth / 20.0), zombieSwinging ? 1.0 : 0.0, 1.0
            };
            int action = policy.sample(state, random);
            states.add(state);
            actions.add(action);
            double reward = 0;

            switch (action) {
                case SwordNeuralPolicy.APPROACH -> {
                    distance = Math.max(1.25, distance - 0.18);
                    alignment = Math.min(1.0, alignment + 0.012);
                    strafeMomentum = 0;
                }
                case SwordNeuralPolicy.RETREAT -> {
                    distance = Math.min(8.0, distance + 0.16);
                    strafeMomentum = 0;
                }
                case SwordNeuralPolicy.STRAFE_LEFT -> {
                    alignment = Math.min(1.0, alignment + (random.nextBoolean() ? 0.018 : -0.006));
                    strafeMomentum = -1;
                }
                case SwordNeuralPolicy.STRAFE_RIGHT -> {
                    alignment = Math.min(1.0, alignment + (random.nextBoolean() ? 0.018 : -0.006));
                    strafeMomentum = 1;
                }
                case SwordNeuralPolicy.ATTACK -> {
                    if (distance <= 3.25 && alignment >= 0.82 && cooldown >= 0.95) {
                        zombieHealth -= 4.0;
                        reward += 4.0;
                        cooldown = 0;
                    } else {
                        reward -= 0.25;
                    }
                }
                default -> alignment = Math.min(1.0, alignment + 0.004);
            }

            cooldown = Math.min(1.0, cooldown + 0.14);
            distance = Math.max(1.0, Math.min(8.0, distance - zombieClosing));
            double drift = switch (style) {
                case PRESSURE -> 0.025 + (random.nextDouble() - 0.5) * 0.02;
                case ORBIT -> random.nextBoolean() ? 0.045 : -0.045;
                case COUNTER -> zombieSwingIn > 3 ? -0.018 : 0.035;
                case ADAPTIVE -> distance > 3.2 ? 0.03 : -0.025;
                case MIXED -> (random.nextDouble() - 0.5) * 0.08;
            };
            zombieClosing = Math.max(-0.12, Math.min(0.12,
                    zombieClosing * 0.65 + drift * 0.35 + (random.nextDouble() - 0.5) * 0.016));
            alignment = Math.max(0.0, Math.min(1.0, alignment - 0.002));

            zombieSwingIn--;
            zombieSwinging = zombieSwingIn <= 2;
            if (zombieSwingIn <= 0) {
                if (distance <= 2.6) {
                    double damage = strafeMomentum == 0 ? 2.0 : 1.4;
                    playerHealth -= damage;
                    reward -= damage * 1.2;
                }
                zombieSwingIn = 9 + random.nextInt(7);
                zombieSwinging = false;
            }

            double spacingError = Math.abs(distance - 2.8);
            reward += Math.max(-0.04, 0.04 - spacingError * 0.025);
            reward += Math.max(-0.02, (alignment - 0.75) * 0.04);
            if (zombieHealth <= 0) reward += 10.0;
            if (playerHealth <= 0) reward -= 10.0;
            rewards.add(reward);
            score += reward;
        }

        if (zombieHealth <= 0) score += 8.0;
        if (playerHealth <= 0) score -= 8.0;
        // The scenario seed is folded into a tiny deterministic tie-break, not an evasion signal.
        score += (scenarioSeed & 1023L) * 0.000001;
        return new Episode(states, actions, rewards, score);
    }

    private static double clamp(double value) { return Math.max(0.0, Math.min(1.0, value)); }

    private record Episode(List<double[]> states, List<Integer> actions,
                           List<Double> rewards, double score) {}
}
