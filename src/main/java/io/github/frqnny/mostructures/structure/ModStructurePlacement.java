package io.github.frqnny.mostructures.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.frqnny.mostructures.init.Structures;
import io.github.frqnny.mostructures.MoStructures;
import io.github.frqnny.mostructures.config.StructureConfigEntry;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryFileCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ModStructurePlacement extends RandomSpreadStructurePlacement {
    public static final Codec<ModStructurePlacement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Vec3i.offsetCodec(16).optionalFieldOf("locate_offset", Vec3i.ZERO).forGetter(ModStructurePlacement::locateOffset),
                    FrequencyReductionMethod.CODEC.optionalFieldOf("frequency_reduction_method", FrequencyReductionMethod.DEFAULT).forGetter(ModStructurePlacement::frequencyReductionMethod),
                    Codec.floatRange(0.0f, 1.0f).optionalFieldOf("frequency", 1.0f).forGetter(ModStructurePlacement::frequency),
                    ExtraCodecs.NON_NEGATIVE_INT.fieldOf("salt").forGetter(ModStructurePlacement::salt),
                    RegistryFileCodec.create(Registries.STRUCTURE_SET, StructureSet.DIRECT_CODEC, false).listOf().fieldOf("structure_set_to_avoid").orElse(new ArrayList<>(20)).forGetter(config -> config.structureSetToAvoid),
                    Codec.intRange(0, 4096).fieldOf("spacing").forGetter(ModStructurePlacement::spacing),
                    Codec.intRange(0, 4096).fieldOf("separation").forGetter(ModStructurePlacement::separation),
                    RandomSpreadType.CODEC.optionalFieldOf("spread_type", RandomSpreadType.LINEAR).forGetter(ModStructurePlacement::spreadType))
            .apply(instance, ModStructurePlacement::new));
    public final List<Holder<StructureSet>> structureSetToAvoid;
    private final RandomSpreadType spreadType;
    private int spacing;
    private int separation;
    private boolean activated = true;

    public ModStructurePlacement(Vec3i locateOffset, StructurePlacement.FrequencyReductionMethod frequencyReductionMethod, float frequency, int salt, List<Holder<StructureSet>> structureSetToAvoid, int spacing, int separation, RandomSpreadType spreadType) {
        super(locateOffset, frequencyReductionMethod, frequency, salt, Optional.empty(), spacing, separation, spreadType);
        this.spacing = spacing;
        this.separation = separation;
        this.spreadType = spreadType;
        this.structureSetToAvoid = structureSetToAvoid;
    }

    public static boolean shouldExclude(ChunkGeneratorStructureState calculator, Holder<StructureSet> structureSetEntry, int centerChunkX, int centerChunkZ, int chunkCount) {
        var placement = structureSetEntry.value().placement();
        for (int i = centerChunkX - chunkCount; i <= centerChunkX + chunkCount; ++i) {
            for (int j = centerChunkZ - chunkCount; j <= centerChunkZ + chunkCount; ++j) {
                boolean overlaps = placement instanceof ModStructurePlacement modPlacement
                        ? modPlacement.shouldGenerateNoExclusionCheck(calculator, i, j)
                        : placement.isStructureChunk(calculator, i, j);
                if (overlaps) return true;
            }
        }
        return false;
    }

    public void applyConfig(ResourceLocation id, StructureConfigEntry entry) {
        this.activated = entry.activated;
        if (!activated) {
            MoStructures.LOGGER.info("Disabled {} structure as requested by config!", id);
        }
        int configuredSpacing = entry.spacing == null ? spacing : entry.spacing;
        int configuredSeparation = entry.separation == null ? separation : entry.separation;
        if (configuredSpacing < 1 || configuredSpacing > 4096
                || configuredSeparation < 0 || configuredSeparation >= configuredSpacing) {
            MoStructures.LOGGER.warn("Ignoring invalid spacing and separation overrides for {}", id);
        } else if (spacing != configuredSpacing || separation != configuredSeparation) {
            spacing = configuredSpacing;
            separation = configuredSeparation;
            MoStructures.LOGGER.info("Applying structure placement overrides for {} (spacing {}, separation {})",
                    id.getPath(), spacing, separation);
        }
    }

    @Override
    public int spacing() {
        return this.spacing;
    }

    @Override
    public int separation() {
        return this.separation;
    }

    @Override
    public RandomSpreadType spreadType() {
        return this.spreadType;
    }

    public ChunkPos getPotentialStructureChunk(long seed, int chunkX, int chunkZ) {
        int regionX = Math.floorDiv(chunkX, this.spacing);
        int regionZ = Math.floorDiv(chunkZ, this.spacing);
        WorldgenRandom chunkRandom = new WorldgenRandom(new LegacyRandomSource(0L));
        chunkRandom.setLargeFeatureWithSalt(seed, regionX, regionZ, this.salt());
        int distance = this.spacing - this.separation;
        int nextXDistance = this.spreadType.evaluate(chunkRandom, distance);
        int nextZDistance = this.spreadType.evaluate(chunkRandom, distance);
        return new ChunkPos(regionX * this.spacing + nextXDistance, regionZ * this.spacing + nextZDistance);
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState calculator, int chunkX, int chunkZ) {
        ChunkPos chunkPos = this.getPotentialStructureChunk(calculator.getLevelSeed(), chunkX, chunkZ);
        return chunkPos.x == chunkX && chunkPos.z == chunkZ;
    }

    @Override
    public boolean isStructureChunk(ChunkGeneratorStructureState calculator, int chunkX, int chunkZ) {
        if (!activated) {
            return false;
        }

        if (!this.isPlacementChunk(calculator, chunkX, chunkZ)) {
            return false;
        }
        if (this.frequency() < 1.0f && !this.frequencyReductionMethod().shouldGenerate(calculator.getLevelSeed(), this.salt(), chunkX, chunkZ, this.frequency())) {
            return false;
        }

        if (!structureSetToAvoid.isEmpty()) {
            for (Holder<StructureSet> entry : structureSetToAvoid) {
                if (shouldExclude(calculator, entry, chunkX, chunkZ, 3)) {
                    return false;
                }
            }
        }

        return true;
    }

    public boolean shouldGenerateNoExclusionCheck(ChunkGeneratorStructureState calculator, int chunkX, int chunkZ) {
        if (!activated) {
            return false;
        }
        if (!this.isPlacementChunk(calculator, chunkX, chunkZ)) {
            return false;
        }
        return !(this.frequency() < 1.0f) || this.frequencyReductionMethod().shouldGenerate(calculator.getLevelSeed(), this.salt(), chunkX, chunkZ, this.frequency());
    }

    @Override
    public StructurePlacementType<?> type() {
        return Structures.TYPE;
    }
}
