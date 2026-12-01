package io.github.frqnny.mostructures.gametest;

import io.github.frqnny.mostructures.MoStructures;
import io.github.frqnny.mostructures.processor.SimpleCobblestoneProcessor;
import io.github.frqnny.mostructures.processor.SimpleStoneStructureProcessor;
import io.github.frqnny.mostructures.structure.ModStructure;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import io.github.frqnny.mostructures.structure.ModStructurePlacement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.BuriedTreasurePieces;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement.FrequencyReductionMethod;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.gametest.framework.GameTest;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@GameTestHolder(MoStructures.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MoStructuresGameTests {
    private MoStructuresGameTests() {}

    @GameTest(template = "empty")
    public static void stoneAndCobbleProcessors(GameTestHelper helper) {
        var settings = new StructurePlaceSettings().setRandom(RandomSource.create(572));
        var stone = input(helper, new BlockPos(1, 0, 1), Blocks.STONE_BRICKS);
        var cobble = input(helper, new BlockPos(1, 0, 1), Blocks.COBBLESTONE);
        var stoneProcessor = new SimpleStoneStructureProcessor(1);
        var dryStone = new SimpleStoneStructureProcessor(0);
        var cobbleProcessor = new SimpleCobblestoneProcessor(0);
        var wetCobble = new SimpleCobblestoneProcessor(1);
        Set<Block> stoneOutputs = new HashSet<>();
        Set<Block> dryStoneOutputs = new HashSet<>();
        Set<Block> cobbleOutputs = new HashSet<>();
        for (int attempt = 0; attempt < 64; attempt++) {
            stoneOutputs.add(process(helper, stoneProcessor, stone, settings).state().getBlock());
            dryStoneOutputs.add(process(helper, dryStone, stone, settings).state().getBlock());
            cobbleOutputs.add(process(helper, cobbleProcessor, cobble, settings).state().getBlock());
            helper.assertTrue(process(helper, wetCobble, cobble, settings).state().is(Blocks.COBBLESTONE),
                    "Cobblestone processor must honor the alternate end of its mossiness threshold");
        }
        helper.assertTrue(stoneOutputs.equals(Set.of(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICK_STAIRS)),
                "Wet stone palette must include unchanged, mossy and mossy stair states");
        helper.assertTrue(dryStoneOutputs.equals(Set.of(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICK_STAIRS)),
                "Dry stone palette must include unchanged, cracked and stair states");
        helper.assertTrue(cobbleOutputs.equals(Set.of(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE)),
                "Cobblestone palette must include unchanged and mossy states");
        var glass = input(helper, new BlockPos(1, 0, 1), Blocks.GLASS);
        helper.assertTrue(process(helper, stoneProcessor, glass, settings) == glass
                        && process(helper, cobbleProcessor, glass, settings) == glass, "Unrelated blocks must stay unchanged");
        helper.succeed();
    }

    private static StructureBlockInfo input(GameTestHelper helper, BlockPos relative, Block block) {
        return new StructureBlockInfo(helper.absolutePos(relative), block.defaultBlockState(), null);
    }

    private static StructureBlockInfo process(GameTestHelper helper, StructureProcessor processor,
                                              StructureBlockInfo input, StructurePlaceSettings settings) {
        return processor.processBlock(helper.getLevel(), input.pos(), input.pos(), input, input, settings);
    }

    @GameTest(template = "empty")
    public static void airAndWaterProcessors(GameTestHelper helper) {
        var position = new BlockPos(1, 0, 1);
        helper.setBlock(position, Blocks.STONE);
        var air = input(helper, position, Blocks.AIR);
        process(helper, new io.github.frqnny.mostructures.processor.AirStructureProcessor(), air, new StructurePlaceSettings());
        helper.assertTrue(helper.getBlockState(position).isAir(), "Air processor must clear a solid block");

        helper.setBlock(position, Blocks.WATER);
        var slab = input(helper, position, Blocks.STONE_SLAB);
        process(helper, new io.github.frqnny.mostructures.processor.RemoveWaterloggedProcessor(), slab, new StructurePlaceSettings());
        helper.assertTrue(helper.getBlockState(position).is(Blocks.STONE_SLAB)
                && helper.getBlockState(position).getFluidState().isEmpty(), "A dry slab must displace water");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void structureExclusionAndFrequency(GameTestHelper helper) {
        var state = helper.getLevel().getChunkSource().getGeneratorState();
        var moai = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(MoStructures.id("moai"));
        helper.assertTrue(moai != null && moai.placement() instanceof ModStructurePlacement,
                "The saved Moai set must use the mod's placement type");
        var avoidAtOrigin = new StructureSet(moai.structures(), spread(16, 1, List.of()));
        var placement = spread(8, 1, List.of(Holder.direct(avoidAtOrigin)));
        helper.assertTrue(placement.shouldGenerateNoExclusionCheck(state, 0, 0), "Origin must be a placement candidate");
        helper.assertTrue(!placement.isStructureChunk(state, 0, 0), "An overlapping set must prevent generation");
        helper.assertTrue(placement.isStructureChunk(state, 8, 0) && placement.isStructureChunk(state, -8, 0),
                "Non-overlapping candidates on both sides of spawn must stay eligible");
        helper.assertTrue(!placement.isStructureChunk(state, 7, 0), "A chunk off the grid must stay ineligible");
        var villageLikePlacement = new RandomSpreadStructurePlacement(16, 15, RandomSpreadType.LINEAR, 731);
        var vanillaSet = new StructureSet(moai.structures(), villageLikePlacement);
        var avoidVanilla = spread(8, 1, List.of(Holder.direct(vanillaSet)));
        helper.assertTrue(!avoidVanilla.isStructureChunk(state, 0, 0) && avoidVanilla.isStructureChunk(state, 8, 0),
                "A vanilla placement must also participate in the exclusion radius");
        helper.assertTrue(!spread(8, 0, List.of()).isStructureChunk(state, 8, 0), "Zero frequency must prevent generation");
        helper.succeed();
    }

    private static ModStructurePlacement spread(int spacing, float frequency, List<Holder<StructureSet>> exclusions) {
        return new ModStructurePlacement(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT,
                frequency, 491, exclusions, spacing, spacing - 1, RandomSpreadType.LINEAR);
    }

    @GameTest(template = "empty")
    public static void structureRabbitVariant(GameTestHelper helper) {
        var world = helper.getLevel();
        var rabbit = helper.spawn(EntityType.RABBIT, new BlockPos(1, 0, 1));
        var spawnData = new net.minecraft.nbt.CompoundTag();
        spawnData.putInt("RabbitType", 99);
        rabbit.finalizeSpawn(world, world.getCurrentDifficultyAt(rabbit.blockPosition()), MobSpawnType.STRUCTURE, null, spawnData);
        helper.assertTrue(rabbit.getVariant() == Rabbit.Variant.EVIL, "A castle rabbit must spawn as a killer bunny");
        rabbit.discard();
        var origin = helper.absolutePos(new BlockPos(1, 0, 1));
        var template = world.getStructureManager().get(MoStructures.id("bunny/bunny")).orElseThrow();
        helper.assertTrue(template.placeInWorld(world, origin, origin,
                new StructurePlaceSettings().setFinalizeEntities(true), RandomSource.create(572), Block.UPDATE_CLIENTS),
                "Killer bunny template must place successfully");
        var spawned = world.getEntitiesOfClass(Rabbit.class, new net.minecraft.world.phys.AABB(origin).inflate(2));
        helper.assertTrue(spawned.size() == 1 && spawned.get(0).getVariant() == Rabbit.Variant.EVIL,
                "The rabbit in the shipped template must be a killer bunny");
        spawned.forEach(Rabbit::discard);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void killerRabbitRewards(GameTestHelper helper) {
        var world = helper.getLevel();
        var rabbit = helper.spawn(EntityType.RABBIT, new BlockPos(1, 0, 1));
        rabbit.setVariant(Rabbit.Variant.BROWN);
        rabbit.die(world.damageSources().generic());
        var bounds = rabbit.getBoundingBox().inflate(2);
        helper.assertTrue(world.getEntitiesOfClass(ItemEntity.class, bounds).stream().noneMatch(drop ->
                drop.getItem().is(Items.DIAMOND) || drop.getItem().is(Items.GOLD_INGOT)),
                "Ordinary rabbits must not drop castle treasure");

        var killer = helper.spawn(EntityType.RABBIT, new BlockPos(1, 0, 1));
        killer.setVariant(Rabbit.Variant.EVIL);
        killer.die(world.damageSources().generic());
        var drops = world.getEntitiesOfClass(ItemEntity.class, bounds);
        assertReward(helper, drops, Items.DIAMOND, 8);
        assertReward(helper, drops, Items.EMERALD, 10);
        assertReward(helper, drops, Items.IRON_INGOT, 18);
        assertReward(helper, drops, Items.GOLD_INGOT, 16);
        helper.succeed();
    }

    private static void assertReward(GameTestHelper helper, List<ItemEntity> drops, Item reward, int minimum) {
        int count = drops.stream().map(ItemEntity::getItem).filter(stack -> stack.is(reward))
                .mapToInt(stack -> stack.getCount()).sum();
        helper.assertTrue(count >= minimum && count <= minimum + 1,
                "Expected " + minimum + " or " + (minimum + 1) + " " + reward + ", got " + count);
    }

    @GameTest(template = "empty")
    public static void lakeProtection(GameTestHelper helper) {
        var world = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(1, 24, 1));
        var generator = world.getChunkSource().getGenerator();
        var chunk = world.getChunk(origin);
        var manager = world.structureManager();
        var moai = world.registryAccess().registryOrThrow(Registries.STRUCTURE).get(MoStructures.id("moai"));
        var section = SectionPos.of(origin);
        var previous = manager.getStartForStructure(section, moai, chunk);
        if (previous == null) previous = StructureStart.INVALID_START;
        var start = new StructureStart(moai, chunk.getPos(), 0,
                new PiecesContainer(List.of(new BuriedTreasurePieces.BuriedTreasurePiece(origin))));
        var minimum = origin.offset(-8, -8, -8);
        var maximum = origin.offset(16, 3, 16);
        BlockPos.betweenClosedStream(minimum, maximum).forEach(pos -> world.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE));
        var config = new LakeFeature.Configuration(BlockStateProvider.simple(Blocks.WATER),
                BlockStateProvider.simple(Blocks.STONE));
        var place = (java.util.function.BooleanSupplier) () ->
                Feature.LAKE.place(config, world, generator, RandomSource.create(66), origin);
        try {
            manager.setStartForStructure(section, moai, start, chunk);
            helper.assertTrue(!place.getAsBoolean(), "A valid Moai start must stop the lake feature");
            helper.assertTrue(BlockPos.betweenClosedStream(minimum, maximum)
                    .allMatch(pos -> world.getBlockState(pos).is(Blocks.STONE)), "Lake protection must keep the terrain intact");
        } finally {
            manager.setStartForStructure(section, moai, previous, chunk);
        }
        helper.assertTrue(place.getAsBoolean(), "The same lake must generate in the absence of a protected start");
        helper.assertTrue(BlockPos.betweenClosedStream(minimum, maximum)
                .anyMatch(pos -> world.getBlockState(pos).is(Blocks.WATER)), "The unprotected lake must place water");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void churchAdvancementRecognizesEveryVariant(GameTestHelper helper) {
        var world = helper.getLevel();
        var server = world.getServer();
        var manager = server.getAdvancements();
        for (String id : List.of("root", "abandoned_church", "barn_house", "big_pyramid", "ice_tower", "jungle_pyramid",
                "killer_bunny_castle", "lighthouse", "pillager_factory", "pirate_ship", "tavern",
                "the_castle_in_the_sky", "villager_market", "villager_tower")) {
            helper.assertTrue(manager.getAdvancement(MoStructures.id(id)) != null, "Missing advancement " + id);
        }

        var position = helper.absolutePos(new BlockPos(1, 0, 1));
        var player = new net.minecraft.server.level.ServerPlayer(server, world,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mostructures-test"));
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), player) {
            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet) {
                // Advancement packets have no client in this server test.
            }
        };
        player.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
        var churchAdvancement = manager.getAdvancement(MoStructures.id("abandoned_church"));
        var advancements = player.getAdvancements();
        net.minecraft.advancements.CriteriaTriggers.LOCATION.trigger(player);
        helper.assertTrue(!advancements.getOrStartProgress(churchAdvancement).isDone(),
                "The advancement must stay locked outside a church");

        var structures = world.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var structureManager = world.structureManager();
        var section = SectionPos.of(position);
        var chunk = world.getChunk(position);
        long packedChunk = chunk.getPos().toLong();
        for (String variant : List.of("desert", "plains", "savanna", "snowy", "taiga")) {
            var church = structures.get(MoStructures.id(variant + "_abandoned_church"));
            var oldStart = structureManager.getStartForStructure(section, church, chunk);
            var start = new StructureStart(church, chunk.getPos(), 0,
                    new PiecesContainer(List.of(new BuriedTreasurePieces.BuriedTreasurePiece(position))));
            structureManager.setStartForStructure(section, church, start, chunk);
            structureManager.addReferenceForStructure(section, church, packedChunk, chunk);
            try {
                net.minecraft.advancements.CriteriaTriggers.LOCATION.trigger(player);
                helper.assertTrue(advancements.getOrStartProgress(churchAdvancement).isDone(),
                        "Visiting the " + variant + " church must unlock the advancement");
                advancements.revoke(churchAdvancement, "church");
            } finally {
                chunk.getReferencesForStructure(church).remove(packedChunk);
                structureManager.setStartForStructure(section, church,
                        oldStart == null ? StructureStart.INVALID_START : oldStart, chunk);
            }
        }
        advancements.stopListening();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void terrainHeightLimits(GameTestHelper helper) {
        var world = helper.getLevel();
        var registries = world.registryAccess();
        var structures = registries.registryOrThrow(Registries.STRUCTURE);
        var barn = (ModStructure) structures.get(MoStructures.id("barn_house"));
        var balloon = (ModStructure) structures.get(MoStructures.id("air_balloon"));
        var settings = FlatLevelGeneratorSettings.getDefault(registries.lookupOrThrow(Registries.BIOME),
                registries.lookupOrThrow(Registries.STRUCTURE_SET), registries.lookupOrThrow(Registries.PLACED_FEATURE));
        var state = world.getChunkSource().randomState();
        var center = new ChunkPos(0, 0);
        helper.assertTrue(barn.canGenerate(terrainWithPeak(settings, 40), center, world, state),
                "A Barn House must allow the exact 40-block terrain range");
        var steepTerrain = terrainWithPeak(settings, 41);
        helper.assertTrue(!barn.canGenerate(steepTerrain, center, world, state),
                "A Barn House must reject a 41-block rise at the edge of its terrain check");
        helper.assertTrue(balloon.canGenerate(steepTerrain, center, world, state),
                "The unrestricted Air Balloon must allow the same terrain");
        helper.succeed();
    }

    private static FlatLevelSource terrainWithPeak(FlatLevelGeneratorSettings settings, int height) {
        return new FlatLevelSource(settings) {
            @Override
            public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor world, RandomState state) {
                // This sample is in the outer corner chunk of the 5-by-5 terrain check.
                return x == 39 && z == 39 ? 64 + height : 64;
            }
        };
    }

    @GameTest(template = "empty")
    public static void rotatedTemplateDecorations(GameTestHelper helper) {
        var world = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(1, 8, 1));
        var settings = new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90);
        var template = world.getStructureManager().get(MoStructures.id("tavern/cut_wood")).orElseThrow();
        helper.assertTrue(template.placeInWorld(world, origin, origin, settings, RandomSource.create(572), Block.UPDATE_CLIENTS),
                "The rotated tavern woodpile must place successfully");
        var anchor = origin.offset(StructureTemplate.calculateRelativePosition(settings, new BlockPos(2, 2, 2)));
        var frames = world.getEntitiesOfClass(ItemFrame.class, new AABB(anchor).inflate(1));
        helper.assertTrue(frames.size() == 1, "The rotated woodpile must contain exactly one item frame");
        var frame = frames.get(0);
        helper.assertTrue(frame.getPos().equals(anchor) && frame.survives() && frame.getItem().is(Items.STONE_AXE),
                "The item frame must attach to the rotated woodpile and retain its stone axe");
        frame.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void everyTemplatePlacesAllBlocks(GameTestHelper helper) {
        TemplatePlacementChecks.verify(helper);
    }

    @GameTest(template = "empty")
    public static void lighthousePaintingsStayMounted(GameTestHelper helper) {
        var world = helper.getLevel();
        var template = world.getStructureManager().get(MoStructures.id("lighthouse/lighthouse_1")).orElseThrow();
        var origin = helper.absolutePos(BlockPos.ZERO).atY(116);
        var placements = new java.util.EnumMap<Rotation, AABB>(Rotation.class);
        for (var rotation : Rotation.values()) {
            var settings = new StructurePlaceSettings().setRotation(rotation);
            helper.assertTrue(template.placeInWorld(world, origin, origin, settings,
                    RandomSource.create(572), Block.UPDATE_CLIENTS), "Lighthouse placement failed with rotation " + rotation);
            placements.put(rotation, new AABB(origin.getX() - 18, origin.getY() - 1, origin.getZ() - 18,
                    origin.getX() + 19, origin.getY() + 30, origin.getZ() + 19));
            origin = origin.above(44);
        }
        helper.succeedWhen(() -> {
            for (var placement : placements.entrySet()) {
                var paintings = world.getEntitiesOfClass(Painting.class, placement.getValue());
                long supported = paintings.stream().filter(Painting::survives).count();
                helper.assertTrue(paintings.size() == 16 && supported == 16,
                        "All sixteen lighthouse paintings must stay mounted with rotation " + placement.getKey()
                                + ", found " + paintings.size() + " with " + supported + " valid supports");
            }
        });
    }
}
