package com.fluctlight.mc.mixin;

import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FollowOwnerGoal.class)
public interface FollowOwnerGoalAccessor {
    @Accessor("speedModifier")
    double fluctlight$speedModifier();

    @Accessor("tamable")
    TamableAnimal fluctlight$tamable();
}
