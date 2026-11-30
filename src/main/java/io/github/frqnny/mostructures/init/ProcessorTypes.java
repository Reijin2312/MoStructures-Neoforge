package io.github.frqnny.mostructures.init;

import io.github.frqnny.mostructures.MoStructures;
import net.minecraft.core.registries.Registries;
import io.github.frqnny.mostructures.processor.SimpleCobblestoneProcessor;
import io.github.frqnny.mostructures.processor.SimpleStoneStructureProcessor;

import net.neoforged.neoforge.registries.RegisterEvent;

public class ProcessorTypes {

    // Since 26.3, processor types are registered directly as codecs
    public static void register(RegisterEvent event) {
        event.register(Registries.STRUCTURE_PROCESSOR, helper -> helper.register(MoStructures.id("jungle_rot_processor"), SimpleStoneStructureProcessor.CODEC));
        event.register(Registries.STRUCTURE_PROCESSOR, helper -> helper.register(MoStructures.id("simple_cobblestone"), SimpleCobblestoneProcessor.CODEC));
    }

}
