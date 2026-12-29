package com.fluctlight.mc.ai;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.NightChoiceOutcome;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.UUID;

/**
 * Priority-0 override goal injected into every Mob's GoalSelector: the v0.3 path for hostile and unsupported
 * species, and for everyone in patch/shadow mode. Animals governed by a {@link Cortex} never use it.
 * Activates when Fluctlight Core emits a non-default IntentCommand
 * or when a Tier-1 Wolf requires companion control (rescue, laggard wait, farewell, safe resting distance).
 *
 * Step 0 fix: requiresUpdateEveryTick() = true and strictly uses absolute gameTime deadlines
 * (no modulo tick throttling) to eliminate odd-entityId attack failures.
 */
public class FluctlightOverrideGoal extends Goal {
    private final Mob mob;
    private final BodyController body;
    private long nextFleeTick;
    private Vec3 fleeTo;

    public FluctlightOverrideGoal(Mob mob) {
        this.mob = mob;
        this.body = BodyController.of(mob);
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
        // One writer per body: the cortex, or the Brain, or this goal. Reflexes always belong to vanilla.
        Cortex cortex = Cortex.of(mob);
        if (cortex.governs() || body.isBrainDriven() || cortex.mustYieldBody(IntentCommand.VANILLA_DEFAULT)) {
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
            // The owner's sit order wins over every intent, friendly or not (this goal would stand the pet up).
            if (pet.isOrderedToSit()) {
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
        fleeTo = null;
        body.release();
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
        if (Cortex.of(mob).mustYieldBody(IntentCommand.VANILLA_DEFAULT)) {
            body.release(); // caught fire, was told to sit, leashed... since the last selector pass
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

        // Signature hooks for Creeper, Wolf, and EnderMan.
        if (MobEmergenceHooks.tryHandleMobIntent(level, mob, s, cmd, target)) {
            return;
        }

        switch (cmd) {
            case FLEE -> tickFlee(target, gameTime);
            case PROTECT_ALLY -> tickProtectAlly(s, target, gameTime);
            case STALK_AND_BETRAY -> {
                if (target != null) {
                    stalk(mob, s, target, target.position(), gameTime);
                }
            }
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
        body.spare(threat);
        if (threat != null && gameTime >= nextFleeTick) {
            nextFleeTick = gameTime + 12L;
            fleeTo = awayFrom(mob, threat, 10.0);
        }
        if (fleeTo != null) {
            body.walkTo(fleeTo.x, fleeTo.y, fleeTo.z, 1.35, 1.5, PathLane.URGENT, gameTime);
        }
    }

    private void tickProtectAlly(FluctlightState s, LivingEntity ally, long gameTime) {
        if (ally == null) {
            return;
        }
        LivingEntity attacker = ally.getLastHurtByMob();
        if (attacker != null && attacker.isAlive() && attacker != mob && !mob.isAlliedTo(attacker)) {
            body.engage(attacker);
            body.lookAt(attacker, 30.0f, 30.0f);
            body.walkTo(attacker, 1.25, 1.0, PathLane.URGENT, gameTime);
            if (body.strike(attacker, gameTime)) {
                s.helpedCount++;
            }
        } else {
            body.lookAt(ally, 20.0f, 20.0f);
            body.walkTo(ally, 1.15, 3.4, PathLane.COMPANION, gameTime);
        }
    }

    /**
     * Shadowing someone from afar, closing in once they are weak or near.
     *
     * @param at where the stalker believes the victim to be
     */
    static MindActionResult stalk(Mob mob, FluctlightState s, LivingEntity victim, Vec3 at, long gameTime) {
        BodyController body = BodyController.of(mob);
        body.lookAt(at.x, at.y + victim.getEyeHeight(), at.z, 30.0f, 30.0f);
        double d2 = mob.distanceToSqr(at);
        if (isWeak(victim) || d2 < 25.0) {
            body.engage(victim);
            MindActionResult way = body.walkTo(at.x, at.y, at.z, 1.25, 1.0, PathLane.COMPANION, gameTime);
            if (body.strike(victim, gameTime)) {
                s.harmedCount++;
            }
            return way == MindActionResult.BLOCKED ? way : MindActionResult.RUNNING;
        }
        if (d2 > 49.0) {
            return body.walkTo(at.x, at.y, at.z, 0.90, 6.0, PathLane.COMPANION, gameTime);
        }
        return MindActionResult.RUNNING;
    }

    private void tickApproach(LivingEntity friend, long gameTime) {
        if (friend == null) {
            return;
        }
        body.spare(friend);
        body.lookAt(friend, 20.0f, 20.0f);
        if (mob.distanceToSqr(friend) <= 256.0) {
            body.walkTo(friend, 1.0, 3.5, PathLane.COMPANION, gameTime);
        }
    }

    private void tickCuriosity(ServerLevel level, long gameTime) {
        Vec3 prismPos = MobEmergenceHooks.resolvePrismTarget(level, mob);
        if (prismPos != null) {
            body.lookAt(prismPos.x, prismPos.y + 0.5, prismPos.z, 25.0f, 25.0f);
            body.walkTo(prismPos.x, prismPos.y, prismPos.z, 1.0, 3.5, PathLane.AMBIENT, gameTime);
            return;
        }
        Entity interesting = level.getNearestPlayer(mob, 16.0);
        if (interesting != null) {
            body.lookAt(interesting, 25.0f, 25.0f);
            body.walkTo(interesting, 0.95, 4.5, PathLane.AMBIENT, gameTime);
        }
    }

    static boolean isWeak(LivingEntity victim) {
        return 1.0f - victim.getHealth() / Math.max(1.0f, victim.getMaxHealth()) >= 0.45f;
    }

    static Vec3 awayFrom(Mob mob, Entity threat, double distance) {
        Vec3 away = mob.position().subtract(threat.position()).multiply(1.0, 0.0, 1.0);
        Vec3 dir = away.lengthSqr() > 1e-4 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
        return mob.position().add(dir.scale(distance));
    }

    /**
     * The only way Fluctlight ever hurts anyone with a mob's own body. Reach is checked here once more;
     * callers ({@link BodyController#strike}) have already checked real line of sight.
     */
    public static boolean safeAttack(Mob mob, LivingEntity target) {
        if (!mob.isWithinMeleeAttackRange(target)) {
            return false;
        }
        if (mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) {
            return mob.doHurtTarget(target);
        }
        return target.hurt(mob.damageSources().mobAttack(mob), 2.0f);
    }
}
