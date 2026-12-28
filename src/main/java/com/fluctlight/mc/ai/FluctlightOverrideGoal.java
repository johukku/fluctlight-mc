package com.fluctlight.mc.ai;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.NightChoiceOutcome;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.UUID;

/**
 * Priority-0 override goal injected into every Mob's GoalSelector.
 * Activates when Fluctlight Core emits a non-default IntentCommand
 * or when a Tier-1 Wolf requires companion control (rescue, laggard wait, farewell, safe resting distance).
 *
 * Step 0 fix: requiresUpdateEveryTick() = true and strictly uses absolute gameTime deadlines
 * (no modulo tick throttling) to eliminate odd-entityId attack failures.
 */
public class FluctlightOverrideGoal extends Goal {
    private final Mob mob;
    private long nextMoveTick;
    private long nextAttackTick;

    public FluctlightOverrideGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.TARGET));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        if (!(mob.level() instanceof ServerLevel level)) {
            return false;
        }
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);
        if (!s.initialized) {
            return false;
        }
        long gameTime = level.getGameTime();
        if (mob instanceof Wolf wolf && WolfCompanionDirector.needsGoalControl(level, wolf, s, gameTime)) {
            return true;
        }
        return hasActionableIntent(s, gameTime);
    }

    /**
     * Whether the generic intent may take MOVE/LOOK away from vanilla goals right now.
     */
    private boolean hasActionableIntent(FluctlightState s, long gameTime) {
        IntentCommand cmd = s.command();
        if (cmd == IntentCommand.VANILLA_DEFAULT || s.isCommandExpired(gameTime)) {
            return false;
        }
        if (mob instanceof TamableAnimal pet && pet.isTame()) {
            // The owner's sit order wins over every friendly intent (this goal would stand the pet up).
            if (pet.isOrderedToSit() && cmd != IntentCommand.STALK_AND_BETRAY) {
                return false;
            }
            // Vanilla follow/combat already keeps a pet with its owner; holding it here would disable both.
            UUID ownerId = pet.getOwnerUUID();
            if (cmd == IntentCommand.SHARE_OR_APPROACH && ownerId != null
                    && ownerId.getMostSignificantBits() == s.targetUuidMost
                    && ownerId.getLeastSignificantBits() == s.targetUuidLeast) {
                return false;
            }
        }
        if (mob instanceof Wolf && s.isPartnerUuid(s.targetUuidMost, s.targetUuidLeast)) {
            // A wolf that averts its gaze or let go answers a partner's crisis only through WolfCompanionDirector,
            // and one that let go never turns on its former partner.
            boolean averting = s.nightChoiceOutcome() == NightChoiceOutcome.AVERT;
            return !(cmd == IntentCommand.PROTECT_ALLY && (s.bondReleased || averting))
                    && !(cmd == IntentCommand.STALK_AND_BETRAY && s.bondReleased);
        }
        return true;
    }

    @Override
    public void stop() {
        if (mob instanceof Wolf wolf && wolf.isInSittingPose() && !wolf.isOrderedToSit()) {
            wolf.setInSittingPose(false);
        }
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
        long gameTime = level.getGameTime();
        FluctlightState s = mob.getData(FluctlightAttachments.FLUCTLIGHT);

        // Tier-1 Wolf companion behaviors take priority over generic intent execution.
        if (mob instanceof Wolf wolf && WolfCompanionDirector.tryTickWolfGoal(level, wolf, s, gameTime)) {
            return;
        }

        if (!hasActionableIntent(s, gameTime)) {
            return;
        }
        IntentCommand cmd = s.command();

        LivingEntity target = resolveTarget(level, s);

        // Villager mimicry/sabotage/healing are handled by VillagerEmergenceHooks via MobBrainMixin.
        if (mob instanceof Villager && (cmd == IntentCommand.STALK_AND_BETRAY || cmd == IntentCommand.PROTECT_ALLY)) {
            return;
        }

        // Signature hooks for Creeper, Wolf, and EnderMan.
        if (MobEmergenceHooks.tryHandleMobIntent(level, mob, s, cmd, target)) {
            return;
        }

        switch (cmd) {
            case FLEE -> tickFlee(target, gameTime);
            case PROTECT_ALLY -> tickProtectAlly(s, target, gameTime);
            case STALK_AND_BETRAY -> tickStalkAndBetray(s, target, gameTime);
            case SHARE_OR_APPROACH -> tickApproach(target, gameTime);
            case INVESTIGATE_CURIOSITY -> tickCuriosity(level, gameTime);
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

    private void tickFlee(LivingEntity target, long gameTime) {
        LivingEntity threat = mob.getLastHurtByMob();
        if (threat == null || !threat.isAlive()) {
            threat = target;
        }
        if (threat == null) {
            threat = mob.level().getNearestPlayer(mob, 12.0);
        }
        mob.setTarget(null);
        if (threat != null && gameTime >= nextMoveTick && ServerTickBudgets.tryConsumePathfind(false)) {
            Vec3 away = mob.position().subtract(threat.position());
            double len = away.length();
            Vec3 dir = len > 1e-4
                    ? away.scale(1.0 / len)
                    : new Vec3(mob.getRandom().nextDouble() - 0.5, 0, mob.getRandom().nextDouble() - 0.5).normalize();
            Vec3 dest = mob.position().add(dir.scale(10.0));
            mob.getNavigation().moveTo(dest.x, dest.y, dest.z, 1.35);
            nextMoveTick = gameTime + 12L;
        }
    }

    private void tickProtectAlly(FluctlightState s, LivingEntity ally, long gameTime) {
        if (ally == null) {
            return;
        }
        LivingEntity attacker = ally.getLastHurtByMob();
        if (attacker != null && attacker.isAlive() && attacker != mob && !mob.isAlliedTo(attacker)) {
            mob.setTarget(attacker);
            mob.getLookControl().setLookAt(attacker, 30.0f, 30.0f);
            if (gameTime >= nextMoveTick && ServerTickBudgets.tryConsumePathfind(true)) {
                mob.getNavigation().moveTo(attacker, 1.25);
                nextMoveTick = gameTime + 10L;
            }
            if (mob.distanceToSqr(attacker) < 9.0 && gameTime >= nextAttackTick) {
                if (safeAttack(mob, attacker)) {
                    s.helpedCount++;
                }
                nextAttackTick = gameTime + 20L;
            }
        } else {
            double d2 = mob.distanceToSqr(ally);
            mob.getLookControl().setLookAt(ally, 20.0f, 20.0f);
            if (d2 > 12.0 && gameTime >= nextMoveTick && ServerTickBudgets.tryConsumePathfind(false)) {
                mob.getNavigation().moveTo(ally, 1.15);
                nextMoveTick = gameTime + 12L;
            }
        }
    }

    private void tickStalkAndBetray(FluctlightState s, LivingEntity victim, long gameTime) {
        if (victim == null) {
            return;
        }
        mob.getLookControl().setLookAt(victim, 30.0f, 30.0f);
        double d2 = mob.distanceToSqr(victim);
        boolean victimWeak = (1.0f - victim.getHealth() / Math.max(1.0f, victim.getMaxHealth())) >= 0.45f;

        if (victimWeak || d2 < 25.0) {
            mob.setTarget(victim);
            if (gameTime >= nextMoveTick && ServerTickBudgets.tryConsumePathfind(false)) {
                mob.getNavigation().moveTo(victim, 1.25);
                nextMoveTick = gameTime + 8L;
            }
            if (d2 < 6.25 && gameTime >= nextAttackTick) {
                if (safeAttack(mob, victim)) {
                    s.harmedCount++;
                }
                nextAttackTick = gameTime + 20L;
            }
        } else if (d2 > 49.0 && gameTime >= nextMoveTick && ServerTickBudgets.tryConsumePathfind(false)) {
            mob.getNavigation().moveTo(victim, 0.90);
            nextMoveTick = gameTime + 16L;
        }
    }

    private void tickApproach(LivingEntity friend, long gameTime) {
        if (friend == null) {
            return;
        }
        mob.setTarget(null);
        mob.getLookControl().setLookAt(friend, 20.0f, 20.0f);
        double d2 = mob.distanceToSqr(friend);
        if (d2 > 12.25 && d2 <= 256.0 && gameTime >= nextMoveTick && ServerTickBudgets.tryConsumePathfind(false)) {
            mob.getNavigation().moveTo(friend, 1.0);
            nextMoveTick = gameTime + 15L;
        }
    }

    private void tickCuriosity(ServerLevel level, long gameTime) {
        Vec3 prismPos = MobEmergenceHooks.resolvePrismTarget(level, mob);
        if (prismPos != null) {
            mob.getLookControl().setLookAt(prismPos.x, prismPos.y + 0.5, prismPos.z, 25.0f, 25.0f);
            double d2 = mob.position().distanceToSqr(prismPos);
            if (d2 > 12.25 && gameTime >= nextMoveTick && ServerTickBudgets.tryConsumePathfind(false)) {
                mob.getNavigation().moveTo(prismPos.x, prismPos.y, prismPos.z, 1.0);
                nextMoveTick = gameTime + 16L;
            }
            return;
        }
        Entity interesting = level.getNearestPlayer(mob, 16.0);
        if (interesting != null) {
            mob.getLookControl().setLookAt(interesting, 25.0f, 25.0f);
            double d2 = mob.distanceToSqr(interesting);
            if (d2 > 20.0 && gameTime >= nextMoveTick && ServerTickBudgets.tryConsumePathfind(false)) {
                mob.getNavigation().moveTo(interesting, 0.95);
                nextMoveTick = gameTime + 20L;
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
