package io.github.frqnny.mostructures.processor;

import com.mojang.serialization.Codec;
import io.github.frqnny.mostructures.init.ProcessorTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;


//A more aggresive form of removal waterlloging
public class RemoveWaterloggedProcessor extends StructureProcessor {
    public static final Codec<RemoveWaterloggedProcessor> CODEC = Codec.unit(RemoveWaterloggedProcessor::new);


    @Nullable
    @Override
    public StructureTemplate.StructureBlockInfo processBlock(LevelReader worldView, BlockPos pos, BlockPos blockPos, StructureTemplate.StructureBlockInfo structureBlockInfo, StructureTemplate.StructureBlockInfo structureBlockInfo2, StructurePlaceSettings structurePlacementData) {

        ChunkPos currentChunkPos = new ChunkPos(structureBlockInfo2.pos());
        if (structureBlockInfo2.state().getBlock() instanceof SimpleWaterloggedBlock) {
            ChunkAccess currentChunk = worldView.getChunk(currentChunkPos.x, currentChunkPos.z);
            if (worldView.getFluidState(structureBlockInfo2.pos()).is(FluidTags.WATER)) {
                currentChunk.setBlockState(structureBlockInfo2.pos(), structureBlockInfo2.state(), false);
            }

        }

        return structureBlockInfo2;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ProcessorTypes.REMOVE_WATERLOGGED;
    }
}
