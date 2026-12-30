package com.fluctlight.mc.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A slime only ever hops where its own control points; there is no other way to tell it where to go, and when. */
@Mixin(targets = "net.minecraft.world.entity.monster.Slime$SlimeMoveControl")
public interface SlimeMoveControlAccessor {
    @Accessor("yRot")
    void fluctlight$setDirection(float yRot);

    @Accessor("jumpDelay")
    int fluctlight$jumpDelay();

    @Accessor("jumpDelay")
    void fluctlight$setJumpDelay(int ticks);
}
