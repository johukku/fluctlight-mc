package com.fluctlight.mc.mixin;

import net.minecraft.world.entity.animal.Pufferfish;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The two clocks by which a pufferfish blows itself up and lets the air out again. */
@Mixin(Pufferfish.class)
public interface PufferfishAccessor {
    @Accessor("inflateCounter")
    int fluctlight$inflateCounter();

    @Accessor("inflateCounter")
    void fluctlight$setInflateCounter(int ticks);

    @Accessor("deflateTimer")
    void fluctlight$setDeflateTimer(int ticks);
}
