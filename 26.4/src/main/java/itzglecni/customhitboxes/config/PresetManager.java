package itzglecni.customhitboxes.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// Saved setups ("PvP", "Survival"...). Each preset is a full copy of every setting.
// Kept in config/hitboxesplus_presets.json, next to the main config.
public final class PresetManager {
    public static final int MAX_NAME_LENGTH = 24;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File FILE = new File(FabricLoader.getInstance().getConfigDir().toFile(), "hitboxesplus_presets.json");

    public static final class Preset {
        public String name;
        public ModConfig settings;

        Preset(String name, ModConfig settings) {
            this.name = name;
            this.settings = settings;
        }
    }

    private static final class Data {
        List<Preset> presets = new ArrayList<>();
        // Name of the preset the saved settings came from, or "" for none.
        String active = "";
    }

    private static Data data;

    private PresetManager() {
    }

    private static Data data() {
        if (data == null) {
            data = load();
        }
        return data;
    }

    private static Data load() {
        Data out = new Data();
        if (!FILE.exists()) {
            return out;
        }
        try (FileReader reader = new FileReader(FILE)) {
            Data read = GSON.fromJson(reader, Data.class);
            if (read != null) {
                out.active = read.active == null ? "" : read.active;
                if (read.presets != null) {
                    for (Preset preset : read.presets) {
                        if (preset == null || preset.settings == null || cleanName(preset.name).isEmpty()
                            || find(out.presets, preset.name) != null) {
                            continue;
                        }
                        preset.name = cleanName(preset.name);
                        preset.settings.normalize();
                        out.presets.add(preset);
                    }
                }
                if (find(out.presets, out.active) == null) {
                    out.active = "";
                }
            }
        } catch (IOException | JsonParseException e) {
            System.err.println("[Hitbox Plus] Could not read presets, starting with none.");
            e.printStackTrace();
        }
        return out;
    }

    private static void save() {
        try (FileWriter writer = new FileWriter(FILE)) {
            GSON.toJson(data(), writer);
        } catch (IOException e) {
            System.err.println("[Hitbox Plus] Could not save presets.");
            e.printStackTrace();
        }
    }

    public static List<Preset> presets() {
        return List.copyOf(data().presets);
    }

    public static Preset find(String name) {
        return find(data().presets, name);
    }

    private static Preset find(List<Preset> list, String name) {
        String clean = cleanName(name);
        for (Preset preset : list) {
            if (preset.name.equalsIgnoreCase(clean)) {
                return preset;
            }
        }
        return null;
    }

    public static String active() {
        return data().active;
    }

    public static void setActive(String name) {
        Preset preset = find(name);
        data().active = preset == null ? "" : preset.name;
        save();
    }

    public static String cleanName(String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ");
    }

    // Why a name can't be used, or null when it is fine. "ignore" is the preset being renamed.
    public static String nameProblem(String name, String ignore) {
        String clean = cleanName(name);
        if (clean.isEmpty()) {
            return "Type a name first.";
        }
        if (clean.length() > MAX_NAME_LENGTH) {
            return "Names can be up to " + MAX_NAME_LENGTH + " letters.";
        }
        Preset existing = find(clean);
        if (existing != null && (ignore == null || !existing.name.equalsIgnoreCase(ignore))) {
            return "A preset called " + existing.name + " already exists.";
        }
        return null;
    }

    // Adds a new preset, or overwrites the one with that name.
    public static void put(String name, ModConfig settings) {
        String clean = cleanName(name);
        ModConfig copy = settings.copy();
        copy.normalize();
        Preset existing = find(clean);
        if (existing != null) {
            existing.settings = copy;
        } else {
            data().presets.add(new Preset(clean, copy));
        }
        save();
    }

    public static void rename(String from, String to) {
        Preset preset = find(from);
        if (preset == null) {
            return;
        }
        boolean wasActive = preset.name.equalsIgnoreCase(data().active);
        preset.name = cleanName(to);
        if (wasActive) {
            data().active = preset.name;
        }
        save();
    }

    public static void delete(String name) {
        Preset preset = find(name);
        if (preset == null) {
            return;
        }
        data().presets.remove(preset);
        if (preset.name.equalsIgnoreCase(data().active)) {
            data().active = "";
        }
        save();
    }

    // True when two setups would make the game look the same.
    public static boolean same(ModConfig a, ModConfig b) {
        ModConfig left = a.copy();
        ModConfig right = b.copy();
        left.normalize();
        right.normalize();
        left.noFireworkHitbox = false;
        right.noFireworkHitbox = false;
        left.hiddenEntities.sort(null);
        right.hiddenEntities.sort(null);
        return GSON.toJsonTree(left).equals(GSON.toJsonTree(right));
    }
}
