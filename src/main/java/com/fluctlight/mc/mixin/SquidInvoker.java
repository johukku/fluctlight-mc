package com.fluctlight.mc.mixin;

import net.minecraft.world.entity.animal.Squid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Ink in the color and with the sound of its species. */
@Mixin(Squid.class)
public interface SquidInvoker {
    @Invoker("spawnInk")
    void fluctlight$spawnInk();
}
