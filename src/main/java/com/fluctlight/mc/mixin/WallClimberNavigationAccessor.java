package com.fluctlight.mc.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A spider keeps crawling to the end of its last path even after stop(). */
@Mixin(WallClimberNavigation.class)
public interface WallClimberNavigationAccessor {
    @Accessor("pathToPosition")
    BlockPos fluctlight$pathToPosition();

    @Accessor("pathToPosition")
    void fluctlight$setPathToPosition(BlockPos pos);
}
