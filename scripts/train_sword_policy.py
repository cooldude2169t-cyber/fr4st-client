#!/usr/bin/env python3
"""Offline policy evolution against synthetic HT1-style sparring profiles. No game client, network, or real players."""
import argparse
import json
import math
import random
from pathlib import Path

INPUTS, HIDDEN, ACTIONS = 8, 32, 6
APPROACH, RETREAT, LEFT, RIGHT, HOLD, ATTACK = range(ACTIONS)


def zeros(rows, cols):
    return [[0.0 for _ in range(cols)] for _ in range(rows)]


def new_policy(seed=0x46523453544):
    rng = random.Random(seed)
    def matrix(rows, cols, scale):
        return [[rng.gauss(0.0, scale * 0.12) for _ in range(cols)] for _ in range(rows)]
    return {
        "w1": matrix(HIDDEN, INPUTS, math.sqrt(2.0 / INPUTS)),
        "b1": [0.0] * HIDDEN,
        "w2": matrix(HIDDEN, HIDDEN, math.sqrt(2.0 / HIDDEN)),
        "b2": [0.0] * HIDDEN,
        "w3": matrix(ACTIONS, HIDDEN, math.sqrt(1.0 / HIDDEN)),
        "b3": [0.0] * ACTIONS,
        "trainingEpisodes": 0,
        "trained": False,
    }


def forward(policy, x):
    a1 = [max(0.0, policy["b1"][i] + sum(w * v for w, v in zip(policy["w1"][i], x)))
          for i in range(HIDDEN)]
    a2 = [max(0.0, policy["b2"][i] + sum(w * v for w, v in zip(policy["w2"][i], a1)))
          for i in range(HIDDEN)]
    logits = [policy["b3"][i] + sum(w * v for w, v in zip(policy["w3"][i], a2))
              for i in range(ACTIONS)]
    peak = max(logits)
    exps = [math.exp(max(-40.0, value - peak)) for value in logits]
    total = sum(exps)
    return [value / total for value in exps]


def choose(policy, state, rng):
    probs = forward(policy, state)
    roll, acc = rng.random(), 0.0
    for index, probability in enumerate(probs):
        acc += probability
        if roll <= acc:
            return index
    return ACTIONS - 1


def clamp(value):
    return max(-5.0, min(5.0, value))


def mutate(policy, rng, scale):
    child = {key: ([row[:] for row in value] if value and isinstance(value[0], list)
                   else value[:] if isinstance(value, list) else value)
             for key, value in policy.items()}
    for key in ("w1", "w2", "w3"):
        for row in child[key]:
            for i in range(len(row)):
                row[i] = clamp(row[i] + rng.gauss(0.0, scale))
    for key in ("b1", "b2", "b3"):
        for i in range(len(child[key])):
            child[key][i] = clamp(child[key][i] + rng.gauss(0.0, scale * 0.1))
    return child


def episode(policy, seed, opponent_style=None):
    rng = random.Random(seed)
    distance = rng.uniform(3.0, 7.0)
    alignment = rng.uniform(0.55, 0.95)
    cooldown = rng.random()
    player_hp, zombie_hp = 20.0, 20.0
    zombie_closing = rng.uniform(-0.06, 0.06)
    swing_in = rng.randint(5, 14)
    styles = ("pressure", "orbit", "counter", "adaptive", "mixed")
    opponent_style = opponent_style or rng.choice(styles)
    strafe = 0
    reward_total = 0.0

    for _ in range(120):
        if player_hp <= 0 or zombie_hp <= 0:
            break
        state = [
            max(0.0, min(1.0, distance / 8.0)),
            max(0.0, min(1.0, alignment)),
            max(0.0, min(1.0, cooldown)),
            max(-1.0, min(1.0, zombie_closing / 0.2)),
            max(0.0, min(1.0, player_hp / 20.0)),
            max(0.0, min(1.0, zombie_hp / 20.0)),
            1.0 if swing_in <= 2 else 0.0,
            1.0 if player_hp > 0 else 0.0,
        ]
        action = choose(policy, state, rng)
        reward = 0.0
        if action == APPROACH:
            distance = max(1.25, distance - 0.18)
            alignment = min(1.0, alignment + 0.012)
            strafe = 0
        elif action == RETREAT:
            distance = min(8.0, distance + 0.16)
            strafe = 0
        elif action in (LEFT, RIGHT):
            alignment = min(1.0, alignment + (0.018 if rng.random() < 0.6 else -0.006))
            strafe = -1 if action == LEFT else 1
        elif action == ATTACK:
            if distance <= 3.25 and alignment >= 0.82 and cooldown >= 0.95:
                zombie_hp -= 4.0
                reward += 4.0
                cooldown = 0.0
            else:
                reward -= 0.35
        else:
            alignment = min(1.0, alignment + 0.004)

        cooldown = min(1.0, cooldown + 0.14)
        distance = max(1.0, min(8.0, distance - zombie_closing))
        # Synthetic sparring archetypes vary approach, orbiting, and counter timing.
        if opponent_style == "pressure":
            drift = 0.025 + rng.uniform(-0.01, 0.01)
        elif opponent_style == "orbit":
            drift = rng.choice((-0.045, 0.045))
        elif opponent_style == "counter":
            drift = -0.018 if swing_in > 3 else 0.035
        elif opponent_style == "adaptive":
            drift = 0.03 if distance > 3.2 else -0.025
        else:
            drift = rng.uniform(-0.04, 0.04)
        zombie_closing = max(-0.12, min(0.12, zombie_closing * 0.65 + drift * 0.35 + rng.uniform(-0.008, 0.008)))
        alignment = max(0.0, min(1.0, alignment - 0.002))
        swing_in -= 1
        if swing_in <= 0:
            if distance <= 2.6:
                damage = 2.0 if strafe == 0 else 1.4
                player_hp -= damage
                reward -= damage * 1.2
            swing_in = rng.randint(9, 15)

        spacing_error = abs(distance - 2.8)
        reward += max(-0.04, 0.04 - spacing_error * 0.025)
        reward += max(-0.02, (alignment - 0.75) * 0.04)
        reward_total += reward

    reward_total += 12.0 if zombie_hp <= 0 else 0.0
    reward_total -= 12.0 if player_hp <= 0 else 0.0
    reward_total += max(0.0, 20.0 - player_hp) * -0.08
    return reward_total


def evaluate(policy, seeds):
    return sum(episode(policy, seed) for seed in seeds) / len(seeds)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", required=True)
    parser.add_argument("--generations", type=int, default=300)
    parser.add_argument("--seed", type=int, default=20261230)
    args = parser.parse_args()

    rng = random.Random(args.seed)
    champion = new_policy()
    seeds = [rng.randrange(1, 2**31) for _ in range(4)]
    champion_score = evaluate(champion, seeds)
    scale = 0.035
    wins = 0

    for generation in range(max(1, min(args.generations, 1000))):
        challenger = mutate(champion, rng, scale)
        # Both policy copies face identical zombie-only scenario seeds.
        challenger_score = evaluate(challenger, seeds)
        if challenger_score > champion_score:
            champion = challenger
            champion_score = challenger_score
            wins += 1
            scale = max(0.006, scale * 0.995)
        else:
            scale = min(0.08, scale * 1.001)
        if (generation + 1) % 100 == 0:
            seeds = [rng.randrange(1, 2**31) for _ in range(4)]
            champion_score = evaluate(champion, seeds)

    champion["trainingEpisodes"] = max(1, args.generations) * 4
    champion["trained"] = True
    champion["trainingScore"] = round(champion_score, 5)
    champion["challengerWins"] = wins
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(champion, indent=2) + "\n", encoding="utf-8")
    print(f"Saved policy: score={champion_score:.3f}, accepted challengers={wins}, "
          f"episodes={champion['trainingEpisodes']}")


if __name__ == "__main__":
    main()
