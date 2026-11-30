package io.github.frqnny.mostructures.init;

import io.github.frqnny.mostructures.MoStructures;
import io.github.frqnny.mostructures.structure.ModStructurePlacement;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.event.server.ServerAboutToStartEvent;

public final class Events {
    public static void applyConfig(ServerAboutToStartEvent event) {
        var structures = event.getServer().registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        for (var entry : structures.entrySet()) {
            var id = entry.getKey().location();
            var config = MoStructures.CONFIG.get(id.getPath());
            if (config != null && entry.getValue().placement() instanceof ModStructurePlacement placement) {
                placement.applyConfig(id, config);
            }
        }
    }
}
