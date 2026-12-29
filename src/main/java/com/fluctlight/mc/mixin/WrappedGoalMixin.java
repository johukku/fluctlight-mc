package com.fluctlight.mc.mixin;

import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.ai.body.CortexMutable;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets a governing cortex keep the few vanilla goals it replaces from starting. Goals are never removed, so
 * switching the cortex off gives the vanilla animal back unchanged.
 */
@Mixin(WrappedGoal.class)
public abstract class WrappedGoalMixin implements CortexMutable {
    @Shadow
    @Final
    private Goal goal;

    @Shadow
    @Final
    private int priority;

    @Unique
    private Cortex fluctlight$cortex;

    @Override
    public void fluctlight$attachCortex(Cortex cortex) {
        fluctlight$cortex = cortex;
    }

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void fluctlight$muteReplacedGoal(CallbackInfoReturnable<Boolean> cir) {
        if (fluctlight$cortex != null && fluctlight$cortex.mutes(goal, priority)) {
            cir.setReturnValue(false);
        }
    }
}
