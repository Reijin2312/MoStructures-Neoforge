package io.github.frqnny.mostructures.init;

import io.github.frqnny.mostructures.MoStructures;
import io.github.frqnny.mostructures.processor.SimpleStoneStructureProcessor;
import io.github.frqnny.mostructures.processor.SimpleCobblestoneProcessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.neoforge.registries.RegisterEvent;

public class ProcessorTypes {
    public static final StructureProcessorType<SimpleStoneStructureProcessor> SIMPLE_STONE = () -> SimpleStoneStructureProcessor.CODEC;
    public static final StructureProcessorType<SimpleCobblestoneProcessor> SIMPLE_COBBLESTONE = () -> SimpleCobblestoneProcessor.CODEC;

    public static void register(RegisterEvent event) {
        event.register(Registries.STRUCTURE_PROCESSOR, helper -> {
            helper.register(MoStructures.id("jungle_rot_processor"), SIMPLE_STONE);
            helper.register(MoStructures.id("simple_cobblestone"), SIMPLE_COBBLESTONE);
        });
    }
}
