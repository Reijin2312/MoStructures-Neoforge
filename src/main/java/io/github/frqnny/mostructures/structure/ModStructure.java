package io.github.frqnny.mostructures.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.frqnny.mostructures.init.Structures;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

public class ModStructure extends Structure {
    public static final Codec<ModStructure> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            settingsCodec(instance),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter((structure) -> structure.startPool),
            ResourceLocation.CODEC.optionalFieldOf("start_jigsaw_name").forGetter((structure) -> structure.startJigsawName),
            Codec.intRange(0, 7).fieldOf("size").forGetter((structure) -> structure.size),
            HeightProvider.CODEC.fieldOf("start_height").forGetter((structure) -> structure.startHeight),
            Codec.BOOL.fieldOf("use_expansion_hack").forGetter((structure) -> structure.useExpansionHack),
            Heightmap.Types.CODEC.optionalFieldOf("project_start_to_heightmap").forGetter((structure) -> structure.projectStartToHeightmap),
            Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter((structure) -> structure.maxDistanceFromCenter),
            Codec.BOOL.optionalFieldOf("require_dry_ground", false).forGetter(structure -> structure.requireDryGround),
            Codec.intRange(1, 1024).optionalFieldOf("min_pieces", 1).forGetter(structure -> structure.minPieces),
            Codec.intRange(-1, 100).fieldOf("heightRange").orElse(-1).forGetter(structure -> structure.heightRange)
    ).apply(instance, ModStructure::new));


    public final Holder<StructureTemplatePool> startPool;
    private final int minPieces;
    private final boolean requireDryGround;
    public final int heightRange;
    private final Optional<ResourceLocation> startJigsawName;
    private final int size;
    private final HeightProvider startHeight;
    private final boolean useExpansionHack;
    private final Optional<Heightmap.Types> projectStartToHeightmap;
    private final int maxDistanceFromCenter;


    public ModStructure(Structure.StructureSettings config, Holder<StructureTemplatePool> startPool, Optional<ResourceLocation> startJigsawName, int size, HeightProvider startHeight, boolean useExpansionHack, Optional<Heightmap.Types> projectStartToHeightmap, int maxDistanceFromCenter, boolean requireDryGround, int minPieces, int heightRange) {
        super(config);
        this.startPool = startPool;
        this.minPieces = minPieces;
        this.requireDryGround = requireDryGround;
        this.startJigsawName = startJigsawName;
        this.size = size;
        this.startHeight = startHeight;
        this.useExpansionHack = useExpansionHack;
        this.projectStartToHeightmap = projectStartToHeightmap;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.heightRange = heightRange;
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        if (canGenerate(context.chunkGenerator(), context.chunkPos(), context.heightAccessor(), context.randomState())) {
            ChunkPos chunkPos = context.chunkPos();
            int y = this.startHeight.sample(context.random(), new WorldGenerationContext(context.chunkGenerator(), context.heightAccessor()));
            BlockPos blockPos = new BlockPos(chunkPos.getMinBlockX(), y, chunkPos.getMinBlockZ());
            var candidate = JigsawPlacement.addPieces(context, this.startPool, this.startJigsawName, this.size, blockPos, this.useExpansionHack, this.projectStartToHeightmap, this.maxDistanceFromCenter);
            if (minPieces == 1 && !requireDryGround) return candidate;
            return candidate.flatMap(stub -> {
                var builder = stub.getPiecesBuilder();
                var pieces = builder.build().pieces();
                if (pieces.size() < minPieces) return Optional.empty();
                if (requireDryGround && !hasDryGround(context, pieces.get(0).getBoundingBox().getCenter())) {
                    return Optional.empty();
                }
                return Optional.of(new Structure.GenerationStub(stub.position(), Either.right(builder)));
            });
        } else {
            return Optional.empty();
        }
    }

    private static boolean hasDryGround(Structure.GenerationContext context, BlockPos center) {
        var generator = context.chunkGenerator();
        int x = center.getX();
        int z = center.getZ();
        int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        int ground = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
        return surface == ground;
    }

    public boolean canGenerate(ChunkGenerator chunkGenerator, ChunkPos pos, LevelHeightAccessor world, RandomState noiseConfig) {
        int heightRange = this.heightRange;
        if (heightRange != -1) {
            int maxTerrainHeight = Integer.MIN_VALUE;
            int minTerrainHeight = Integer.MAX_VALUE;

            for (int curChunkX = pos.x - 2; curChunkX <= pos.x + 2; curChunkX++) {
                for (int curChunkZ = pos.z - 2; curChunkZ <= pos.z + 2; curChunkZ++) {
                    int height = chunkGenerator.getBaseHeight((curChunkX << 4) + 7, (curChunkZ << 4) + 7, Heightmap.Types.WORLD_SURFACE_WG, world, noiseConfig);
                    maxTerrainHeight = Math.max(maxTerrainHeight, height);
                    minTerrainHeight = Math.min(minTerrainHeight, height);
                }
            }

            return maxTerrainHeight - minTerrainHeight <= heightRange;
        }
        return true;
    }

    @Override
    public StructureType<?> type() {
        return Structures.GENERIC;
    }


}
