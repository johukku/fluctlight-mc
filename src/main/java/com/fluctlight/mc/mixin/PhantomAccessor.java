package com.fluctlight.mc.mixin;

import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A phantom flies to this point and knows no other navigation. */
@Mixin(Phantom.class)
public interface PhantomAccessor {
    @Accessor("moveTargetPoint")
    Vec3 fluctlight$moveTargetPoint();

    @Accessor("moveTargetPoint")
    void fluctlight$setMoveTargetPoint(Vec3 point);
}
