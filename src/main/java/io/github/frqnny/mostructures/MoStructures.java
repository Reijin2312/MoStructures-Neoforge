package io.github.frqnny.mostructures;

import io.github.frqnny.mostructures.config.MoStructuresConfig;
import io.github.frqnny.mostructures.init.ProcessorTypes;
import io.github.frqnny.mostructures.init.Structures;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import io.github.frqnny.mostructures.init.Events;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(MoStructures.MOD_ID)
public final class MoStructures {
    public static final String MOD_ID = "mostructures";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final MoStructuresConfig CONFIG = MoStructuresConfig.load();

    public MoStructures() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        MinecraftForge.EVENT_BUS.addListener(Events::applyConfig);
        modBus.addListener(Structures::register);
        modBus.addListener(ProcessorTypes::register);
    }

    public static ResourceLocation id(String name) {
        return new ResourceLocation(MOD_ID, name);
    }
}
