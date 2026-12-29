package com.fluctlight.mc.mixin;

import net.minecraft.world.entity.ai.goal.PanicGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PanicGoal.class)
public interface PanicGoalAccessor {
    @Accessor("speedModifier")
    double fluctlight$speedModifier();
}
