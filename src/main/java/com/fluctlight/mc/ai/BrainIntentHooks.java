package com.fluctlight.mc.ai;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.PathLane;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * The one place where Fluctlight drives Brain-driven species. Governed ones are handed to their
 * {@link Cortex}; the others (piglins, wardens, patch mode...) get the v0.3 intents as memories.
 */
public final class BrainIntentHooks {
    private BrainIntentHooks() {
    }

    /** Every mob, every tick: first what its mind wants, then what its body still has to finish. */
    public static void afterBrain(ServerLevel level, Mob mob) {
        drive(level, mob);
        Cortex cortex = Cortex.of(mob);
        if (cortex.society().conduct() != null) {
            if (cortex.mustYieldBody(IntentCommand.VANILLA_DEFAULT)) {
                cortex.society().conduct().whileHeld(level, level.getGameTime());
            } else {
                cortex.society().conduct().afterGoals(level, level.getGameTime());
            }
        }
        cortex.finish(level, level.getGameTime());
    }

    private static void drive(ServerLevel level, Mob mob) {
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        if (!s.initialized) {
            return;
        }
        // Gaze-resonance truce applies even in VANILLA_DEFAULT
        MobEmergenceHooks.ensureEnderManProfileAndTruce(mob, s);

        Cortex cortex = Cortex.of(mob);
        if (!cortex.body().isBrainDriven() || mob instanceof Warden) {
            return; // not one word to the Brain of a warden, whatever its heart may say
        }
        long now = level.getGameTime();
        if (cortex.governs()) {
            cortex.actThroughBrain(level, now);
            return;
        }
        IntentCommand cmd = s.command();
        if (!cortex.mustYieldBody(IntentCommand.VANILLA_DEFAULT) && cortex.society().dread().makesRoom(now)) {
            cortex.society().dread().step(now);
            return;
        }
        if (cortex.society().conduct() != null && cortex.society().conduct().isSteering(now)) {
            return; // it has something of its own to do
        }
        if (cmd == IntentCommand.VANILLA_DEFAULT || s.isCommandExpired(now) || cortex.mustYieldBody(cmd)) {
            // Nothing to say, or trade, work, restocking, sleep, danger...: only our own memories are cleared
            cortex.body().release();
        } else {
            applyIntent(level, mob, cortex.body(), s, cmd, resolveTarget(level, s), now);
            cortex.body().combat().settle(now);
        }
    }

    private static LivingEntity resolveTarget(ServerLevel level, FluctlightState s) {
        if (s.targetUuidMost == 0L && s.targetUuidLeast == 0L) {
            return null;
        }
        Entity e = level.getEntity(new UUID(s.targetUuidMost, s.targetUuidLeast));
        return e instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    private static void applyIntent(ServerLevel level, Mob mob, BodyController body, FluctlightState s,
                                    IntentCommand cmd, LivingEntity target, long now) {
        if (mob instanceof Villager villager
                && (cmd == IntentCommand.STALK_AND_BETRAY || cmd == IntentCommand.PROTECT_ALLY)) {
            if (target != null) {
                VillagerEmergenceHooks.tickVillager(level, villager, s, cmd, target, target.position());
            }
            return;
        }
        Brain<?> brain = mob.getBrain();
        switch (cmd) {
            case FLEE -> {
                LivingEntity threat = mob.getLastHurtByMob();
                if (threat == null) {
                    threat = target;
                }
                if (threat != null) {
                    body.spare(threat);
                    if (brain.checkMemory(MemoryModuleType.AVOID_TARGET, MemoryStatus.REGISTERED)) {
                        brain.setMemory(MemoryModuleType.AVOID_TARGET, threat);
                    } else if (mob.distanceToSqr(threat) < 144.0) {
                        Vec3 away = FluctlightOverrideGoal.awayFrom(mob, threat, 8.0);
                        body.walkTo(away.x, away.y, away.z, 1.0, 1.5, PathLane.URGENT, now);
                    }
                }
            }
            case PROTECT_ALLY -> {
                if (target != null) {
                    LivingEntity attacker = Cortex.of(mob).culprit(level, target, now);
                    if (attacker != null) {
                        body.lookAt(attacker, 30.0f, 30.0f);
                        attack(body, attacker, 1.2, CombatActuator.Purpose.GUARD, now);
                    } else {
                        body.lookAt(target, 30.0f, 30.0f);
                        body.walkTo(target, 1.0, 3.0, PathLane.COMPANION, now);
                    }
                }
            }
            case STALK_AND_BETRAY -> {
                if (target != null) {
                    body.lookAt(target, 30.0f, 30.0f);
                    if (FluctlightOverrideGoal.isWeak(target) || mob.distanceToSqr(target) < 25.0
                            || body.combat().isFighting(target, now) || !body.combat().stillWatches(target, s, now)) {
                        attack(body, target, 1.0, CombatActuator.Purpose.BETRAY, now);
                    } else {
                        body.walkTo(target, 0.9, 6.0, PathLane.COMPANION, now);
                    }
                }
            }
            case SHARE_OR_APPROACH -> {
                if (target != null && mob.distanceToSqr(target) > 12.25) {
                    body.lookAt(target, 30.0f, 30.0f);
                    body.walkTo(target, 0.9, 3.0, PathLane.COMPANION, now);
                }
            }
            case INVESTIGATE_CURIOSITY -> {
                Vec3 prismPos = MobEmergenceHooks.resolvePrismTarget(level, mob);
                if (prismPos != null) {
                    body.lookAt(prismPos.x, prismPos.y, prismPos.z, 30.0f, 30.0f);
                    body.walkTo(prismPos.x, prismPos.y, prismPos.z, 1.0, 3.0, PathLane.AMBIENT, now);
                } else {
                    LivingEntity nearest = level.getNearestPlayer(mob, 16.0);
                    if (nearest != null) {
                        body.lookAt(nearest, 30.0f, 30.0f);
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Species with an attack behavior of their own get a target; for the others the body itself strikes. */
    private static void attack(BodyController body, LivingEntity victim, double speed, CombatActuator.Purpose purpose, long now) {
        if (body.usesAttackMemory()) {
            body.engage(victim);
        } else {
            body.combat().attack(victim, victim.position(), speed, PathLane.COMPANION, purpose, now);
        }
    }
}
