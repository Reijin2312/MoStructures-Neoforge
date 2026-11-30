package io.github.frqnny.mostructures.mixin;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WorldGenRegion.class)
public interface ChunkRegionAccessor {
    @Accessor(value = "structureManager")
    StructureManager getStructureAccessor();
}
