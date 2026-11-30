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
        for (String configKey : new String[]{"abandoned_church", "air_balloon", "barn_house", "big_pyramid", "ice_tower",
                "jungle_pyramid", "killer_bunny_castle", "lighthouse", "moai", "pillager_factory", "pillager_mines",
                "pirate_ship", "tavern", "the_castle_in_the_sky", "villager_market", "villager_tower", "sphinx"}) {
            if (structureConfigEntries.get(configKey) == null) {
                structureConfigEntries.put(configKey, new StructureConfigEntry());
                changed = true;
            }
        }
        return changed;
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
