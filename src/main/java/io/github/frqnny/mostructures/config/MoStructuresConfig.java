package io.github.frqnny.mostructures.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.frqnny.mostructures.MoStructures;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class MoStructuresConfig {
    // Same file as the Omega Config versions of the mod, so existing settings are kept
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("mostructures-config-v5.json5");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String HEADER = """
            // Welcome to Mo'Structures Config!
            //
            //   Take a break, rest a while, enjoy the scenery! :)
            //
            //   Use activated: false to disable generation. Optional spacing and separation override the datapack values.
            //
            //   You can modify the biomes these structures spawn in, and how far apart they are, through datapacks
            //   (worldgen/structure_set files).
            //
            """;

    protected Map<String, StructureConfigEntry> structureConfigEntries = new HashMap<>();

    public static MoStructuresConfig load() {
        MoStructuresConfig config = null;
        if (Files.exists(FILE)) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                // Accept the comments emitted by earlier versions.
                config = GSON.fromJson(JsonParser.parseReader(reader), MoStructuresConfig.class);
            } catch (IOException | JsonParseException e) {
                // Keep the broken file so the player can fix it, and play with every structure activated
                MoStructures.LOGGER.error("Could not read {}, using the default settings", FILE, e);
                config = new MoStructuresConfig();
                config.withDefaults();
                return config;
            }
        }
        if (config == null || config.structureConfigEntries == null) {
            config = new MoStructuresConfig();
        }
        if (config.withDefaults() || !Files.exists(FILE)) {
            config.save();
        }
        return config;
    }

    public StructureConfigEntry get(String configKey) {
        return structureConfigEntries.get(configKey);
    }

    private boolean withDefaults() {
        boolean changed = false;
        changed |= addDefault("abandoned_church", 20, 33);
        changed |= addDefault("air_balloon", 12, 22);
        changed |= addDefault("barn_house", 16, 32);
        changed |= addDefault("big_pyramid", 25, 32);
        changed |= addDefault("ice_tower", 20, 28);
        changed |= addDefault("jungle_pyramid", 22, 25);
        changed |= addDefault("killer_bunny_castle", 22, 32);
        changed |= addDefault("lighthouse", 14, 24);
        changed |= addDefault("moai", 15, 17);
        changed |= addDefault("pillager_factory", 16, 34);
        changed |= addDefault("pillager_mines", 27, 40);
        changed |= addDefault("pirate_ship", 16, 32);
        changed |= addDefault("tavern", 16, 26);
        changed |= addDefault("the_castle_in_the_sky", 22, 32);
        changed |= addDefault("villager_market", 16, 32);
        changed |= addDefault("villager_tower", 16, 26);
        changed |= addDefault("sphinx", 16, 24);
        return changed;
    }

    private boolean addDefault(String key, int separation, int spacing) {
        if (structureConfigEntries.get(key) != null) {
            return false;
        }
        StructureConfigEntry entry = new StructureConfigEntry();
        entry.spacing = spacing;
        entry.separation = separation;
        structureConfigEntries.put(key, entry);
        return true;
    }

    private void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, HEADER + GSON.toJson(this));
        } catch (IOException e) {
            MoStructures.LOGGER.error("Could not save {}", FILE, e);
        }
    }
}
