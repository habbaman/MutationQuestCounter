package com.enchanttracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class TrackerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("enchanttracker.json");

    public static TrackerConfig INSTANCE = new TrackerConfig();

    public List<EnchantEntry> entries = new ArrayList<>();
    public float hudXPercent = 0.02f;
    public float hudYPercent = 0.04f;
    public float hudScale = 1.0f;
    public boolean enabled = true;

    public static class EnchantEntry {
        public String name;
        public int current;
        public int target;

        public EnchantEntry() {}

        public EnchantEntry(String name, int current, int target) {
            this.name = name;
            this.current = current;
            this.target = target;
        }
    }

    public EnchantEntry find(String name) {
        for (EnchantEntry e : entries) {
            if (e.name.equalsIgnoreCase(name)) return e;
        }
        return null;
    }

    public boolean addOrUpdate(String name, int current, int target) {
        EnchantEntry existing = find(name);
        if (existing != null) {
            existing.name = name;
            existing.current = current;
            existing.target = target;
            save();
            return false; // updated
        }
        entries.add(new EnchantEntry(name, current, target));
        save();
        return true; // added
    }

    public boolean remove(String name) {
        boolean removed = entries.removeIf(e -> e.name.equalsIgnoreCase(name));
        if (removed) save();
        return removed;
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                TrackerConfig loaded = GSON.fromJson(Files.readString(CONFIG_PATH), TrackerConfig.class);
                if (loaded != null) {
                    if (loaded.entries == null) loaded.entries = new ArrayList<>();
                    INSTANCE = loaded;

                    if (loaded.hudScale < 0.5f || loaded.hudScale > 2.5f) loaded.hudScale = 1.0f;

                    loaded.hudXPercent = Math.clamp(loaded.hudXPercent, 0.0f, 1.0f);
                    loaded.hudYPercent = Math.clamp(loaded.hudYPercent, 0.0f, 1.0f);
                }
            } catch (IOException ignored) {
            }
        } else {
            save();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(INSTANCE));
        } catch (IOException ignored) {
        }
    }
}