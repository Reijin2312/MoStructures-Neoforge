package io.github.frqnny.mostructures.init;

import io.github.frqnny.mostructures.MoStructures;
import net.minecraft.core.registries.Registries;
import io.github.frqnny.mostructures.processor.SimpleCobblestoneProcessor;
import io.github.frqnny.mostructures.processor.SimpleStoneStructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;

import net.neoforged.neoforge.registries.RegisterEvent;

public class ProcessorTypes {
    public static StructureProcessorType<SimpleStoneStructureProcessor> SIMPLE_STONE;
    public static StructureProcessorType<SimpleCobblestoneProcessor> SIMPLE_COBBLESTONE;

    public static void register(RegisterEvent event) {
        event.register(Registries.STRUCTURE_PROCESSOR, helper -> {
            StructureProcessorType<SimpleStoneStructureProcessor> value = () -> SimpleStoneStructureProcessor.CODEC;
            helper.register(MoStructures.id("jungle_rot_processor"), value);
            SIMPLE_STONE = value;
        });
        event.register(Registries.STRUCTURE_PROCESSOR, helper -> {
            StructureProcessorType<SimpleCobblestoneProcessor> value = () -> SimpleCobblestoneProcessor.CODEC;
            helper.register(MoStructures.id("simple_cobblestone"), value);
            SIMPLE_COBBLESTONE = value;
        });
    }

}
