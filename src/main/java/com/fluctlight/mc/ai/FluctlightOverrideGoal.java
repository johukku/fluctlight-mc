package com.fluctlight.mc.ai;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.UUID;

/**
 * Priority-0 override goal injected into every Mob's GoalSelector.
 * Activates only when Fluctlight Core emits a non-default IntentCommand.
 */
public class FluctlightOverrideGoal extends Goal {
    private final Mob mob;
    private int retargetCooldown;

    public FluctlightOverrideGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!(mob.level() instanceof ServerLevel)) {
            return false;
        }
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        return s.initialized && s.command() != IntentCommand.VANILLA_DEFAULT;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void tick() {
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        IntentCommand cmd = s.command();
        if (retargetCooldown > 0) {
            retargetCooldown--;
        }

        LivingEntity target = resolveTarget(level, s);

        // Villager mimicry/sabotage/healing are handled by VillagerEmergenceHooks via MobBrainMixin.
        if (mob instanceof Villager && (cmd == IntentCommand.STALK_AND_BETRAY || cmd == IntentCommand.PROTECT_ALLY)) {
            return;
        }

        // Signature v0.2 hooks for Creeper, Wolf, and EnderMan.
        if (MobEmergenceHooks.tryHandleMobIntent(level, mob, s, cmd, target)) {
            return;
        }

        switch (cmd) {
            case FLEE -> tickFlee(target);
            case PROTECT_ALLY -> tickProtectAlly(s, target);
            case STALK_AND_BETRAY -> tickStalkAndBetray(s, target);
            case SHARE_OR_APPROACH -> tickApproach(target);
            case INVESTIGATE_CURIOSITY -> tickCuriosity(level);
            default -> {
            }
        }
    }

    private LivingEntity resolveTarget(ServerLevel level, FluctlightState s) {
        if (s.targetUuidMost == 0L && s.targetUuidLeast == 0L) {
            return null;
        }
        Entity e = level.getEntity(new UUID(s.targetUuidMost, s.targetUuidLeast));
        return (e instanceof LivingEntity living && living.isAlive()) ? living : null;
    }

    private void tickFlee(LivingEntity target) {
        LivingEntity threat = mob.getLastHurtByMob();
        if (threat == null || !threat.isAlive()) {
            threat = target;
        }
        if (threat == null) {
            threat = mob.level().getNearestPlayer(mob, 12.0);
        }
        mob.setTarget(null);
        if (threat != null && retargetCooldown <= 0) {
            Vec3 away = mob.position().subtract(threat.position());
            double len = away.length();
            Vec3 dir = len > 1e-4 ? away.scale(1.0 / len) : new Vec3(mob.getRandom().nextDouble() - 0.5, 0, mob.getRandom().nextDouble() - 0.5).normalize();
            Vec3 dest = mob.position().add(dir.scale(10.0));
            mob.getNavigation().moveTo(dest.x, dest.y, dest.z, 1.35);
            retargetCooldown = 12;
        }
    }

    private void tickProtectAlly(FluctlightState s, LivingEntity ally) {
        if (ally == null) {
            return;
        }
        LivingEntity attacker = ally.getLastHurtByMob();
        if (attacker != null && attacker.isAlive() && attacker != mob) {
            mob.setTarget(attacker);
            mob.getLookControl().setLookAt(attacker, 30.0f, 30.0f);
            if (retargetCooldown <= 0) {
                mob.getNavigation().moveTo(attacker, 1.25);
                retargetCooldown = 10;
            }
            if (mob.distanceToSqr(attacker) < 9.0 && mob.tickCount % 20 == 0) {
                safeAttack(mob, attacker);
                s.helpedCount++;
            }
        } else {
            double d2 = mob.distanceToSqr(ally);
            mob.getLookControl().setLookAt(ally, 20.0f, 20.0f);
            if (d2 > 12.0 && retargetCooldown <= 0) {
                mob.getNavigation().moveTo(ally, 1.15);
                retargetCooldown = 12;
            }
        }
    }

    private void tickStalkAndBetray(FluctlightState s, LivingEntity victim) {
        if (victim == null) {
            return;
        }
        mob.getLookControl().setLookAt(victim, 30.0f, 30.0f);
        double d2 = mob.distanceToSqr(victim);
        boolean victimWeak = (1.0f - victim.getHealth() / Math.max(1.0f, victim.getMaxHealth())) >= 0.45f;

        if (victimWeak || d2 < 25.0) {
            mob.setTarget(victim);
            if (retargetCooldown <= 0) {
                mob.getNavigation().moveTo(victim, 1.25);
                retargetCooldown = 8;
            }
            if (d2 < 6.25 && mob.tickCount % 20 == 0) {
                safeAttack(mob, victim);
                s.harmedCount++;
            }
        } else if (d2 > 49.0 && retargetCooldown <= 0) {
            mob.getNavigation().moveTo(victim, 0.90);
            retargetCooldown = 16;
        }
    }

    private void tickApproach(LivingEntity friend) {
        if (friend == null) {
            return;
        }
        mob.setTarget(null);
        mob.getLookControl().setLookAt(friend, 20.0f, 20.0f);
        double d2 = mob.distanceToSqr(friend);
        if (d2 > 12.25 && d2 <= 256.0 && retargetCooldown <= 0) {
            mob.getNavigation().moveTo(friend, 1.0);
            retargetCooldown = 15;
        }
    }

    private void tickCuriosity(ServerLevel level) {
        Vec3 prismPos = MobEmergenceHooks.resolvePrismTarget(level, mob);
        if (prismPos != null) {
            mob.getLookControl().setLookAt(prismPos.x, prismPos.y + 0.5, prismPos.z, 25.0f, 25.0f);
            double d2 = mob.position().distanceToSqr(prismPos);
            if (d2 > 12.25 && retargetCooldown <= 0) {
                mob.getNavigation().moveTo(prismPos.x, prismPos.y, prismPos.z, 1.0);
                retargetCooldown = 16;
            }
            return;
        }
        Entity interesting = level.getNearestPlayer(mob, 16.0);
        if (interesting != null) {
            mob.getLookControl().setLookAt(interesting, 25.0f, 25.0f);
            double d2 = mob.distanceToSqr(interesting);
            if (d2 > 20.0 && retargetCooldown <= 0) {
                mob.getNavigation().moveTo(interesting, 0.95);
                retargetCooldown = 20;
            }
        }
    }

    static boolean safeAttack(Mob mob, LivingEntity target) {
        if (mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) {
            return mob.doHurtTarget(target);
        }
        return target.hurt(mob.damageSources().mobAttack(mob), 2.0f);
    }
}
