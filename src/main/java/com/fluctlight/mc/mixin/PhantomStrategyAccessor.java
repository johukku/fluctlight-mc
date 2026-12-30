package com.fluctlight.mc.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How long until a phantom dives. Counted by its goal, in every other tick, and only while it circles. */
@Mixin(targets = "net.minecraft.world.entity.monster.Phantom$PhantomAttackStrategyGoal")
public interface PhantomStrategyAccessor {
    @Accessor("nextSweepTick")
    int fluctlight$nextSweepTick();

    @Accessor("nextSweepTick")
    void fluctlight$setNextSweepTick(int ticks);
}
