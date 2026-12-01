package io.github.frqnny.mostructures.gametest;

import io.github.frqnny.mostructures.MoStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.List;

final class TemplatePlacementChecks {
    private TemplatePlacementChecks() {}

    static void verify(GameTestHelper helper) {
        var world = helper.getLevel();
        var manager = world.getStructureManager();
        var ids = manager.listTemplates().filter(id -> id.getNamespace().equals(MoStructures.MOD_ID))
                .filter(id -> !id.getPath().equals("empty")).distinct().sorted().toList();
        helper.assertTrue(ids.size() == 116, "Expected 116 shipped templates, found " + ids.size());

        var arena = helper.absolutePos(BlockPos.ZERO).atY(180);
        var blockRegistry = world.registryAccess().lookupOrThrow(Registries.BLOCK);
        int checked = 0;
        int mismatches = 0;
        var examples = new ArrayList<String>();
        for (var id : ids) {
            var template = manager.get(id).orElseThrow();
            var data = template.save(new CompoundTag());
            var encodedPalettes = data.getList("palettes", Tag.TAG_LIST);
            List<ListTag> palettes = new ArrayList<>();
            for (var palette : encodedPalettes) palettes.add((ListTag) palette);
            if (palettes.isEmpty()) palettes.add(data.getList("palette", Tag.TAG_COMPOUND));
            for (var rotation : List.of(Rotation.NONE, Rotation.CLOCKWISE_90)) {
                var settings = new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true)
                        .setRotation(rotation).setRandom(RandomSource.create(572));
                int paletteIndex = RandomSource.create(572).nextInt(palettes.size());
                var palette = palettes.get(paletteIndex);
                var states = new ArrayList<BlockState>(palette.size());
                for (var tag : palette) states.add(NbtUtils.readBlockState(blockRegistry, (CompoundTag) tag).rotate(rotation));
                helper.assertTrue(template.placeInWorld(world, arena, arena, settings, RandomSource.create(572), Block.UPDATE_KNOWN_SHAPE),
                        "Template placement failed for " + id + " with rotation " + rotation);
                var entries = data.getList("blocks", Tag.TAG_COMPOUND);
                var placed = new ArrayList<BlockPos>(entries.size());
                for (int index = 0; index < entries.size(); index++) {
                    var entry = entries.getCompound(index);
                    var coordinates = entry.getList("pos", Tag.TAG_INT);
                    var local = new BlockPos(coordinates.getInt(0), coordinates.getInt(1), coordinates.getInt(2));
                    var position = arena.offset(StructureTemplate.calculateRelativePosition(settings, local));
                    var expected = states.get(entry.getInt("state"));
                    var actual = world.getBlockState(position);
                    // Redstone strength is recomputed by the world as nearby blocks are placed.
                    if (expected.is(Blocks.REDSTONE_WIRE) && actual.is(Blocks.REDSTONE_WIRE)) {
                        expected = expected.setValue(BlockStateProperties.POWER, actual.getValue(BlockStateProperties.POWER));
                    }
                    if (!actual.equals(expected)) {
                        mismatches++;
                        if (examples.size() < 12) examples.add(id + " at " + local + " (" + rotation
                                + "): expected " + expected + ", got " + actual);
                    }
                    if (!actual.isAir()) placed.add(position);
                    checked++;
                }
                placed.forEach(position -> world.setBlock(position, Blocks.AIR.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE));
            }
        }
        helper.assertTrue(mismatches == 0, mismatches + " wrong blocks: " + String.join("; ", examples));
        MoStructures.LOGGER.info("Verified {} placed block states across {} templates and two rotations", checked, ids.size());
        helper.succeed();
    }
}
