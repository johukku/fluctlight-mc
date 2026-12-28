package com.fluctlight.mc.mixin;

import com.fluctlight.mc.ai.MobEmergenceHooks;
import com.fluctlight.mc.ai.VillagerEmergenceHooks;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Injects Fluctlight IntentCommand overrides into Brain-based mobs
 * (Villagers, Piglins, Wardens, Breeze, etc.) right after customServerAiStep().
 */
@Mixin(Mob.class)
public abstract class MobBrainMixin {

    @Inject(method = "customServerAiStep", at = @At("TAIL"))
    private void fluctlight$applyBrainIntent(CallbackInfo ci) {
        Mob mob = (Mob) (Object) this;
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        if (!s.initialized) {
            return;
        }
        // Apply EnderMan initial curiosity profile and gaze-resonance truce even in VANILLA_DEFAULT.
        MobEmergenceHooks.ensureEnderManProfileAndTruce(mob, s);

        IntentCommand cmd = s.command();
        if (cmd == IntentCommand.VANILLA_DEFAULT || s.isCommandExpired(level.getGameTime())) {
            return;
        }

        LivingEntity target = null;
        if (s.targetUuidMost != 0L || s.targetUuidLeast != 0L) {
            Entity e = level.getEntity(new UUID(s.targetUuidMost, s.targetUuidLeast));
            if (e instanceof LivingEntity living && living.isAlive()) {
                target = living;
            }
        }

        if (mob instanceof Villager villager
                && (cmd == IntentCommand.STALK_AND_BETRAY || cmd == IntentCommand.PROTECT_ALLY)) {
            VillagerEmergenceHooks.tickVillager(level, villager, s, cmd, target);
            return;
        }

        Brain<?> brain = mob.getBrain();
        if (brain == null) {
            return;
        }

        switch (cmd) {
            case FLEE -> {
                LivingEntity threat = mob.getLastHurtByMob();
                if (threat == null) threat = target;
                if (threat != null) {
                    brain.setMemory(MemoryModuleType.AVOID_TARGET, threat);
                    brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
                }
            }
            case PROTECT_ALLY -> {
                if (target != null) {
                    LivingEntity attacker = target.getLastHurtByMob();
                    if (attacker != null && attacker.isAlive() && attacker != mob) {
                        brain.setMemory(MemoryModuleType.ATTACK_TARGET, attacker);
                        brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(attacker, true));
                        brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(attacker, 1.2f, 2));
                    } else {
                        brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
                        brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(target, 1.0f, 3));
                    }
                }
            }
            case STALK_AND_BETRAY -> {
                if (target != null) {
                    brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
                    boolean weak = (1.0f - target.getHealth() / Math.max(1.0f, target.getMaxHealth())) >= 0.45f;
                    if (weak || mob.distanceToSqr(target) < 25.0) {
                        brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
                    } else {
                        brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(target, 0.9f, 6));
                    }
                }
            }
            case SHARE_OR_APPROACH -> {
                if (target != null && mob.distanceToSqr(target) > 12.25) {
                    brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
                    brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(target, 0.9f, 3));
                }
            }
            case INVESTIGATE_CURIOSITY -> {
                Vec3 prismPos = MobEmergenceHooks.resolvePrismTarget(level, mob);
                if (prismPos != null) {
                    BlockPos pos = BlockPos.containing(prismPos);
                    brain.setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(pos));
                    brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(pos, 1.0f, 3));
                } else {
                    LivingEntity nearest = level.getNearestPlayer(mob, 16.0);
                    if (nearest != null) {
                        brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(nearest, true));
                    }
                }
            }
            default -> {
            }
        }
    }
}
