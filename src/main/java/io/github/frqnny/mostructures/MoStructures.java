package io.github.frqnny.mostructures;

import io.github.frqnny.mostructures.config.MoStructuresConfig;
import io.github.frqnny.mostructures.init.ProcessorTypes;
import io.github.frqnny.mostructures.init.Structures;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(MoStructures.MOD_ID)
public final class MoStructures {
    public static final String MOD_ID = "mostructures";
    // Before CONFIG: loading the config may log an error
    public static final Logger LOGGER = LoggerFactory.getLogger("MoStructures");
    public static final MoStructuresConfig CONFIG = MoStructuresConfig.load();

    public MoStructures(IEventBus modBus) {
        modBus.addListener(ProcessorTypes::register);
        modBus.addListener(Structures::register);
    }

    public static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(MOD_ID, name);
    }
}
