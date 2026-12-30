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
 * Each kit is reviewed in order, with three independently tracked bot slots per kit.
 */
public final class KitTrainingQueue {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fr4st-kit-queue.json");
    private static final int BOTS_PER_KIT = 3;

    public int kitIndex;
    public int botIndex;
    public Map<String, Integer> completedByKit = new LinkedHashMap<>();

    public static KitTrainingQueue load() {
        try {
            if (Files.exists(FILE)) {
                KitTrainingQueue queue = new GsonBuilder().create()
                        .fromJson(Files.readString(FILE), KitTrainingQueue.class);
                if (queue != null) {
                    if (queue.completedByKit == null) queue.completedByKit = new LinkedHashMap<>();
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
        return Math.max(0, Math.min(BOTS_PER_KIT,
                completedByKit.getOrDefault(currentKit().name(), 0)));
    }

    public void completeCurrentBot() {
        String key = currentKit().name();
        int completed = Math.min(BOTS_PER_KIT, completedForCurrentKit() + 1);
        completedByKit.put(key, completed);
        if (completed < BOTS_PER_KIT) {
            botIndex = completed;
        } else {
            kitIndex = (kitIndex + 1) % AiProfile.values().length;
            botIndex = completedForCurrentKit();
        }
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
        kitIndex = Math.floorMod(kitIndex, AiProfile.values().length);
        botIndex = Math.max(0, Math.min(BOTS_PER_KIT - 1, botIndex));
        if (completedByKit == null) completedByKit = new LinkedHashMap<>();
    }
}
