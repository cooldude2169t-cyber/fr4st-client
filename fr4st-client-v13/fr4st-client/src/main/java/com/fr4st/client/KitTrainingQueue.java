package com.fr4st.client;

import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A saved, manual practice checklist. It does not control bots or change combat behaviour.
 * Each profile has three independently tracked review slots.
 */
public final class KitTrainingQueue {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st-kit-queue.json");
    private static final int BOTS_PER_KIT = 3;

    public int kitIndex;
    /** Number of completed slots in the currently selected profile (0 through 3). */
    public int botIndex;
    public Map<String, Integer> completedByKit = new LinkedHashMap<>();

    public static KitTrainingQueue load() {
        try {
            if (Files.exists(FILE)) {
                KitTrainingQueue queue = new GsonBuilder().create()
                        .fromJson(Files.readString(FILE), KitTrainingQueue.class);
                if (queue != null) {
                    queue.normalize();
                    return queue;
                }
            }
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not load kit practice queue; using defaults", e);
        }
        KitTrainingQueue queue = new KitTrainingQueue();
        queue.save();
        return queue;
    }

    public AiProfile currentKit() {
        AiProfile[] kits = AiProfile.values();
        return kits[Math.floorMod(kitIndex, kits.length)];
    }

    public int completedForCurrentKit() {
        return clamp(completedByKit.getOrDefault(currentKit().name(), 0), 0, BOTS_PER_KIT);
    }

    public int totalCompletedBots() {
        int total = 0;
        for (AiProfile profile : AiProfile.values()) {
            total += clamp(completedByKit.getOrDefault(profile.name(), 0), 0, BOTS_PER_KIT);
        }
        return total;
    }

    public int totalBots() {
        return AiProfile.values().length * BOTS_PER_KIT;
    }

    public boolean currentKitComplete() {
        return completedForCurrentKit() == BOTS_PER_KIT;
    }

    public void completeCurrentBot() {
        String key = currentKit().name();
        int completed = completedForCurrentKit();
        if (completed < BOTS_PER_KIT) {
            completedByKit.put(key, completed + 1);
        }
        if (completedByKit.getOrDefault(key, 0) >= BOTS_PER_KIT) {
            advanceToNextIncompleteKit();
        }
        botIndex = completedForCurrentKit();
        save();
    }

    public void selectNextKit() {
        kitIndex = (kitIndex + 1) % AiProfile.values().length;
        botIndex = completedForCurrentKit();
        save();
    }

    public void resetCurrentKit() {
        completedByKit.remove(currentKit().name());
        botIndex = 0;
        save();
    }

    private void advanceToNextIncompleteKit() {
        AiProfile[] kits = AiProfile.values();
        for (int offset = 1; offset <= kits.length; offset++) {
            int candidate = (kitIndex + offset) % kits.length;
            int completed = clamp(completedByKit.getOrDefault(kits[candidate].name(), 0),
                    0, BOTS_PER_KIT);
            if (completed < BOTS_PER_KIT) {
                kitIndex = candidate;
                return;
            }
        }
        // Every profile is complete; leave the completed profile selected.
    }

    public void save() {
        try {
            normalize();
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(this));
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not save kit practice queue", e);
        }
    }

    private void normalize() {
        AiProfile[] kits = AiProfile.values();
        kitIndex = Math.floorMod(kitIndex, kits.length);
        if (completedByKit == null) completedByKit = new LinkedHashMap<>();

        Map<String, Integer> clean = new LinkedHashMap<>();
        for (AiProfile profile : kits) {
            Integer value = completedByKit.get(profile.name());
            if (value != null && value > 0) {
                clean.put(profile.name(), clamp(value, 0, BOTS_PER_KIT));
            }
        }
        completedByKit = clean;
        botIndex = completedForCurrentKit();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
