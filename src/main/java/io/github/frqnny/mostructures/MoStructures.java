package io.github.frqnny.mostructures;

import io.github.frqnny.mostructures.config.MoStructuresConfig;
import io.github.frqnny.mostructures.init.ProcessorTypes;
import io.github.frqnny.mostructures.init.Structures;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(MoStructures.MOD_ID)
public final class MoStructures {
    public static final String MOD_ID = "mostructures";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final MoStructuresConfig CONFIG = MoStructuresConfig.load();

    public MoStructures(IEventBus modBus) {
        modBus.addListener(Structures::register);
        modBus.addListener(ProcessorTypes::register);
    }

    public static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, name);
    }
}
