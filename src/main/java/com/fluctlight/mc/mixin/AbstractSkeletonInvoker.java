package com.fluctlight.mc.mixin;

import net.minecraft.world.entity.monster.AbstractSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The pause between two shots is the species' own: a bogged is slower than a skeleton. */
@Mixin(AbstractSkeleton.class)
public interface AbstractSkeletonInvoker {
    @Invoker("getAttackInterval")
    int fluctlight$attackInterval();

    @Invoker("getHardAttackInterval")
    int fluctlight$hardAttackInterval();
}
