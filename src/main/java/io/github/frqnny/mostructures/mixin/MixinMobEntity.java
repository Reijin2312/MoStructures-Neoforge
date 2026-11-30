package io.github.frqnny.mostructures.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public class MixinMobEntity {

    @Inject(at = @At("TAIL"), method = "finalizeSpawn", cancellable = true)
    public void rabbitPlsWork(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data, @Nullable CompoundTag nbt, CallbackInfoReturnable<SpawnGroupData> info) {

        if (((Mob) (Object) this) instanceof Rabbit && nbt != null && nbt.contains("RabbitType") && reason != MobSpawnType.BREEDING) {
            ((Rabbit) (Object) this).setVariant(Rabbit.Variant.byId(nbt.getInt("RabbitType")));
        }
    }
}
