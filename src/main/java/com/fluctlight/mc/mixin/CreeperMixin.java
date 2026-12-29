package com.fluctlight.mc.mixin;

import com.fluctlight.mc.ai.body.BodyController;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * A creeper that Fluctlight set off never breaks a block, whatever the game rules say. One that acts on its own,
 * or was lit by a player, stays vanilla.
 */
@Mixin(Creeper.class)
public abstract class CreeperMixin {
    @ModifyArg(
            method = "explodeCreeper",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;"),
            index = 5
    )
    private Level.ExplosionInteraction fluctlight$spareBlocks(Level.ExplosionInteraction interaction) {
        Creeper creeper = (Creeper) (Object) this;
        return BodyController.of(creeper).litFuse() ? Level.ExplosionInteraction.NONE : interaction;
    }
}
