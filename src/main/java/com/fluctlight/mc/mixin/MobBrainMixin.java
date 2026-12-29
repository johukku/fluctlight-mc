package com.fluctlight.mc.mixin;

import com.fluctlight.mc.ai.BrainIntentHooks;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.ai.body.CortexHost;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives every mob its {@link Cortex} and lets Brain-driven species (villagers, goats, piglins, wardens...) act
 * right after their own Brain, before the move and look controls run. Goal-driven species act in their goals.
 */
@Mixin(Mob.class)
public abstract class MobBrainMixin implements CortexHost {
    @Unique
    private Cortex fluctlight$cortex;

    @Override
    public Cortex fluctlight$cortex() {
        if (fluctlight$cortex == null) {
            fluctlight$cortex = new Cortex((Mob) (Object) this);
        }
        return fluctlight$cortex;
    }

    @Shadow
    protected abstract float getEquipmentDropChance(EquipmentSlot slot);

    @Override
    public float fluctlight$handDropChance() {
        return getEquipmentDropChance(EquipmentSlot.MAINHAND);
    }

    // A preview in the crossed arms is not an extra item to keep when the chunk is saved.
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void fluctlight$omitPreview(CompoundTag tag, CallbackInfo ci) {
        if (fluctlight$cortex != null) {
            fluctlight$cortex.society().omitPreview(tag);
        }
    }

    // In the final serverAiStep: several species override customServerAiStep without calling super
    @Inject(
            method = "serverAiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;customServerAiStep()V", shift = At.Shift.AFTER)
    )
    private void fluctlight$actAfterBrain(CallbackInfo ci) {
        Mob mob = (Mob) (Object) this;
        if (mob.level() instanceof ServerLevel level) {
            BrainIntentHooks.afterBrain(level, mob);
        }
    }
}
