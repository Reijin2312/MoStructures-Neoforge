package io.github.frqnny.mostructures.init;

import io.github.frqnny.mostructures.MoStructures;
import io.github.frqnny.mostructures.structure.ModStructure;
import io.github.frqnny.mostructures.structure.ModStructurePlacement;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import net.neoforged.neoforge.registries.RegisterEvent;

public class Structures {
    public static final TagKey<Structure> NO_LAKES = TagKey.create(Registries.STRUCTURE, MoStructures.id("no_lakes"));

    public static StructureType<ModStructure> GENERIC;

    public static void register(RegisterEvent event) {
        event.register(Registries.STRUCTURE_TYPE, helper -> {
            StructureType<ModStructure> value = () -> ModStructure.CODEC;
            helper.register(MoStructures.id("generic"), value);
            GENERIC = value;
        });
        // Since 26.3, structure placement types are registered directly as codecs
        event.register(Registries.STRUCTURE_PLACEMENT, helper -> helper.register(MoStructures.id("type"), ModStructurePlacement.CODEC));
    }
}
