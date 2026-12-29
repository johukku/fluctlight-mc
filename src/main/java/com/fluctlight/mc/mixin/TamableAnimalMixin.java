package com.fluctlight.mc.mixin;

import com.fluctlight.mc.ai.body.Cortex;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Both vanilla teleports to the owner (FollowOwnerGoal and TamableAnimalPanicGoal) ask this question first.
 * For a pet with a mind the answer is the insurance rule; the others keep the vanilla 12 blocks.
 */
@Mixin(TamableAnimal.class)
public abstract class TamableAnimalMixin {
    @Inject(method = "shouldTryTeleportToOwner", at = @At("HEAD"), cancellable = true)
    private void fluctlight$guardOwnerTeleport(CallbackInfoReturnable<Boolean> cir) {
        TamableAnimal pet = (TamableAnimal) (Object) this;
        Cortex cortex = Cortex.of(pet);
        if (cortex.guardsWarp()) {
            cir.setReturnValue(cortex.mayWarpToOwner(pet));
        }
    }

    /** Whoever asks for it, in every cortex mode: one that let go is never brought back. */
    @Inject(method = "tryToTeleportToOwner", at = @At("HEAD"), cancellable = true)
    private void fluctlight$neverBringBackReleased(CallbackInfo ci) {
        if (!Cortex.of((TamableAnimal) (Object) this).mayFollowOwner()) {
            ci.cancel();
        }
    }
}
