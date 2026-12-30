package com.fr4st.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Named, validated snapshots of the client and bot configuration. */
public final class ProfileStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIRECTORY = FabricLoader.getInstance().getConfigDir().resolve("fr4st-profiles");
    private static final Path FILE = DIRECTORY.resolve("profiles.json");
    private static final Path EXPORTS = DIRECTORY.resolve("exports");
    private static String activeName = "default";

    private ProfileStore() {}

    public static synchronized String activeName() { return activeName; }

    public static synchronized String[] names() {
        try {
            JsonObject root = readRoot();
            return root.keySet().stream().sorted(String.CASE_INSENSITIVE_ORDER).toArray(String[]::new);
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not list profiles", e);
            return new String[0];
        }
    }

    public static synchronized String save(String name, Config config, AiSettings settings) {
        String valid = validateName(name);
        if (valid == null) return "invalid profile name";
        try {
            JsonObject root = readRoot();
            JsonObject entry = new JsonObject();
            entry.add("config", GSON.toJsonTree(config));
            entry.add("settings", GSON.toJsonTree(settings));
            root.add(valid, entry);
            writeRoot(root);
            activeName = valid;
            return "saved " + valid;
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not save profile " + valid, e);
            return "profile save failed";
        }
    }

    public static synchronized String load(String name, Config config, AiSettings settings) {
        String valid = validateName(name);
        if (valid == null) return "invalid profile name";
        try {
            JsonObject root = readRoot();
            if (!root.has(valid) || !root.get(valid).isJsonObject()) return "profile not found";
            JsonObject entry = root.getAsJsonObject(valid);
            if (!entry.has("config") || !entry.has("settings")) return "profile is incomplete";
            Config loadedConfig = GSON.fromJson(entry.get("config"), Config.class);
            AiSettings loadedSettings = GSON.fromJson(entry.get("settings"), AiSettings.class);
            if (loadedConfig == null || loadedSettings == null || loadedSettings.profile == null
                    || loadedSettings.personality == null) return "profile validation failed";
            normalize(loadedConfig, loadedSettings);
            copyPublicFields(loadedConfig, config);
            copyPublicFields(loadedSettings, settings);
            config.save();
            settings.save();
            activeName = valid;
            return "loaded " + valid;
        } catch (IOException | RuntimeException | ReflectiveOperationException e) {
            Fr4stClient.LOG.warn("Could not load profile " + valid, e);
            return "profile load failed";
        }
    }

    public static synchronized String rename(String oldName, String newName) {
        String oldValid = validateName(oldName), newValid = validateName(newName);
        if (oldValid == null || newValid == null) return "invalid profile name";
        try {
            JsonObject root = readRoot();
            if (!root.has(oldValid)) return "profile not found";
            if (root.has(newValid)) return "profile name already exists";
            root.add(newValid, root.get(oldValid));
            root.remove(oldValid);
            writeRoot(root);
            if (activeName.equals(oldValid)) activeName = newValid;
            return "renamed to " + newValid;
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not rename profile", e);
            return "profile rename failed";
        }
    }

    public static synchronized String duplicate(String sourceName, String copyName) {
        String source = validateName(sourceName), copy = validateName(copyName);
        if (source == null || copy == null) return "invalid profile name";
        try {
            JsonObject root = readRoot();
            if (!root.has(source)) return "profile not found";
            if (root.has(copy)) return "profile name already exists";
            root.add(copy, root.get(source).deepCopy());
            writeRoot(root);
            return "duplicated as " + copy;
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not duplicate profile", e);
            return "profile duplication failed";
        }
    }

    public static synchronized String delete(String name) {
        String valid = validateName(name);
        if (valid == null) return "invalid profile name";
        try {
            JsonObject root = readRoot();
            if (!root.has(valid)) return "profile not found";
            root.remove(valid);
            writeRoot(root);
            if (activeName.equals(valid)) activeName = "default";
            return "deleted " + valid;
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not delete profile", e);
            return "profile deletion failed";
        }
    }

    public static synchronized String reset(Config config, AiSettings settings) {
        try {
            JsonObject root = new JsonObject();
            JsonObject entry = new JsonObject();
            entry.add("config", GSON.toJsonTree(new Config()));
            entry.add("settings", GSON.toJsonTree(new AiSettings()));
            root.add("default", entry);
            writeRoot(root);
            copyPublicFields(new Config(), config);
            copyPublicFields(new AiSettings(), settings);
            config.save();
            settings.save();
            activeName = "default";
            return "reset to defaults";
        } catch (IOException | ReflectiveOperationException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not reset profiles", e);
            return "profile reset failed";
        }
    }

    public static synchronized String exportProfile(String name) {
        String valid = validateName(name);
        if (valid == null) return "invalid profile name";
        try {
            JsonObject root = readRoot();
            if (!root.has(valid)) return "profile not found";
            Files.createDirectories(EXPORTS);
            Path destination = EXPORTS.resolve(valid + ".json");
            Files.writeString(destination, GSON.toJson(root.get(valid)));
            return "exported to " + destination;
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not export profile", e);
            return "profile export failed";
        }
    }

    public static synchronized String importProfile(Path source, String name) {
        String valid = validateName(name);
        if (valid == null) return "invalid profile name";
        try {
            JsonObject imported = JsonParser.parseString(Files.readString(source)).getAsJsonObject();
            if (!imported.has("config") || !imported.has("settings")) return "invalid profile document";
            Config importedConfig = GSON.fromJson(imported.get("config"), Config.class);
            AiSettings importedSettings = GSON.fromJson(imported.get("settings"), AiSettings.class);
            if (importedConfig == null || importedSettings == null || importedSettings.profile == null
                    || importedSettings.personality == null) return "profile validation failed";
            normalize(importedConfig, importedSettings);
            JsonObject root = readRoot();
            JsonObject normalized = new JsonObject();
            normalized.add("config", GSON.toJsonTree(importedConfig));
            normalized.add("settings", GSON.toJsonTree(importedSettings));
            root.add(valid, normalized);
            writeRoot(root);
            return "imported " + valid;
        } catch (IOException | RuntimeException e) {
            Fr4stClient.LOG.warn("Could not import profile", e);
            return "profile import failed";
        }
    }

    private static JsonObject readRoot() throws IOException {
        Files.createDirectories(DIRECTORY);
        if (!Files.exists(FILE)) return new JsonObject();
        JsonObject root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
        return root == null ? new JsonObject() : root;
    }

    private static void writeRoot(JsonObject root) throws IOException {
        Files.createDirectories(DIRECTORY);
        Files.writeString(FILE, GSON.toJson(root));
    }

    private static String validateName(String name) {
        if (name == null) return null;
        String value = name.trim();
        return value.matches("[A-Za-z0-9_-]{1,32}") ? value : null;
    }

    private static void normalize(Config config, AiSettings settings) {
        config.turnSpeed = finiteClamp(config.turnSpeed, 14, 1, 90);
        config.reactionTicks = Math.max(1, Math.min(20, config.reactionTicks));
        config.aimError = finiteClamp(config.aimError, 2, 0, 30);
        config.attackRange = finiteClamp(config.attackRange, 3, 1, 6);
        config.espRange = finiteClamp(config.espRange, 64, 8, 128);
        config.diveHeight = Math.max(4, Math.min(40, config.diveHeight));
        config.runUp = Math.max(4, Math.min(64, config.runUp));
        config.boostCooldown = Math.max(5, Math.min(100, config.boostCooldown));
        settings.reactionScale = finiteClamp(settings.reactionScale, 1, 0.5, 2);
        settings.aimLeadTicks = finiteClamp(settings.aimLeadTicks, 3, 0, 5);
        settings.learningRate = finiteClamp(settings.learningRate, 0.15, 0, 0.5);
        if (settings.accent == null || !settings.accent.matches("blue|purple|green|red")) settings.accent = "blue";
    }

    private static double finiteClamp(double value, double fallback, double min, double max) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
    }

    private static void copyPublicFields(Object source, Object target) throws ReflectiveOperationException {
        for (Field field : source.getClass().getFields()) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
            field.set(target, field.get(source));
        }
    }
}
