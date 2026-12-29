package com.fluctlight.mc.ai;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.phys.Vec3;

/**
 * Signature emergent AI behaviors for Creeper, Wolf, and EnderMan.
 * Also hosts shared Anomaly Prism NBT curiosity target resolution.
 *
 * Step 0 fix: all periodic actions use absolute gameTime deadlines (no modulo tick throttling).
 */
public final class MobEmergenceHooks {
    public static final String NBT_PRISM_X = "fluctlight_prism_x";
    public static final String NBT_PRISM_Y = "fluctlight_prism_y";
    public static final String NBT_PRISM_Z = "fluctlight_prism_z";
    public static final String NBT_PRISM_UNTIL = "fluctlight_prism_until";

    private static final String NBT_ENDER_INIT = "fluctlight_ender_init";
    private static final String NBT_ENDER_BLINK_CD = "fluctlight_ender_blink_cd";
    private static final String NBT_ENDER_RESCUE_CD = "fluctlight_ender_rescue_cd";
    private static final String NBT_WOLF_POUNCE_CD = "fluctlight_wolf_pounce_cd";
    private static final String NBT_HOOK_NEXT_GROWL = "fluctlight_hook_next_growl";

    private MobEmergenceHooks() {
    }

    /**
     * Resolves an active Anomaly Prism lure coordinate from the shared NBT contract, or null if expired/absent.
     */
    public static Vec3 resolvePrismTarget(ServerLevel level, Mob mob) {
        CompoundTag data = mob.getPersistentData();
        if (!data.contains(NBT_PRISM_UNTIL)) {
            return null;
        }
        long until = data.getLong(NBT_PRISM_UNTIL);
        if (level.getGameTime() > until) {
            return null;
        }
        BlockPos pos = new BlockPos(data.getInt(NBT_PRISM_X), data.getInt(NBT_PRISM_Y), data.getInt(NBT_PRISM_Z));
        return Vec3.atCenterOf(pos);
    }

    /**
     * Ensures EnderMan initial curiosity profile and gaze-resonance truce
     * even when its IntentCommand is currently VANILLA_DEFAULT.
     */
    public static void ensureEnderManProfileAndTruce(Mob mob, FluctlightState s) {
        if (!(mob instanceof EnderMan enderman)) {
            return;
        }
        CompoundTag data = enderman.getPersistentData();
        if (!data.getBoolean(NBT_ENDER_INIT)) {
            s.c = Math.max(s.c, 0.45f);
            s.cPrev = s.c;
            data.putBoolean(NBT_ENDER_INIT, true);
        }
        LivingEntity target = enderman.getTarget();
        if (target != null && target.isAlive()) {
            float l = s.getLambda(target.getUUID().getMostSignificantBits(), target.getUUID().getLeastSignificantBits());
            if (l >= 0.25f) {
                BodyController.of(enderman).spare(target);
                enderman.setRemainingPersistentAngerTime(0);
                BodyController.of(enderman).lookAt(target, 20.0f, 20.0f);
            }
        }
    }

    /**
     * Handles specialized intent execution for Creeper, Wolf, and EnderMan.
     * Returns true if this hook handled the tick completely.
     */
    public static boolean tryHandleMobIntent(
            ServerLevel level,
            Mob mob,
            FluctlightState s,
            IntentCommand cmd,
            LivingEntity target
    ) {
        if (mob instanceof Creeper creeper) {
            return handleCreeper(level, creeper, s, cmd, target);
        }
        if (mob instanceof Wolf wolf) {
            return handleWolf(level, wolf, s, cmd, target);
        }
        if (mob instanceof EnderMan enderman) {
            return handleEnderMan(level, enderman, s, cmd, target);
        }
        return false;
    }

    private static boolean handleCreeper(ServerLevel level, Creeper creeper, FluctlightState s, IntentCommand cmd, LivingEntity target) {
        long gameTime = level.getGameTime();
        BodyController body = BodyController.of(creeper);

        switch (cmd) {
            case SHARE_OR_APPROACH -> {
                body.spare(target);
                body.swell(false);
                if (target != null) {
                    body.lookAt(target, 20.0f, 20.0f);
                    if (creeper.distanceToSqr(target) <= 256.0) {
                        body.walkTo(target, 1.0, 3.5, PathLane.COMPANION, gameTime);
                    }
                }
                return true;
            }
            case PROTECT_ALLY -> {
                if (target == null) {
                    body.swell(false);
                    return false;
                }
                float allyLambda = s.getLambda(target.getUUID().getMostSignificantBits(), target.getUUID().getLeastSignificantBits());
                if (allyLambda <= 0.35f) {
                    body.swell(false);
                    return false;
                }
                LivingEntity attacker = Cortex.of(creeper).culprit(level, target, gameTime);
                if (attacker != null) {
                    body.engage(attacker);
                    body.lookAt(attacker, 30.0f, 30.0f);
                    double dAttackerSq = creeper.distanceToSqr(attacker);
                    if (dAttackerSq < 12.25) {
                        // Hold back detonation while ally is within blast danger radius (4.5 m)
                        if (target.distanceToSqr(creeper) < 20.25) {
                            body.swell(false);
                            body.walkTo(attacker, 1.45, 1.0, PathLane.URGENT, gameTime);
                            // A creeper has no bite: it can only shove, and a shove is not a rescue to be counted
                            Vec3 push = attacker.position().subtract(target.position());
                            Vec3 dir = push.lengthSqr() > 1e-4 ? push.normalize() : attacker.position().subtract(creeper.position()).normalize();
                            body.shove(attacker, dir, 0.65, 0.25, gameTime);
                        } else {
                            swellAt(level, creeper, s, attacker);
                        }
                    } else {
                        body.swell(false);
                        body.walkTo(attacker, 1.45, 1.0, PathLane.URGENT, gameTime);
                    }
                } else {
                    body.swell(false);
                    body.disengage();
                    body.spare(target);
                    body.lookAt(target, 20.0f, 20.0f);
                    body.walkTo(target, 1.15, 3.5, PathLane.COMPANION, gameTime);
                }
                return true;
            }
            case STALK_AND_BETRAY -> {
                if (target == null) {
                    body.swell(false);
                    return false;
                }
                float l = s.getLambda(target.getUUID().getMostSignificantBits(), target.getUUID().getLeastSignificantBits());
                if (l >= -0.30f) {
                    body.swell(false);
                    return false;
                }
                body.lookAt(target, 30.0f, 30.0f);
                Vec3 toCreeper = creeper.position().subtract(target.position());
                double len = toCreeper.length();
                double dot = len > 1e-4 ? target.getLookAngle().dot(toCreeper.scale(1.0 / len)) : 0.0;
                double d2 = len * len;
                boolean victimWeak = (1.0f - target.getHealth() / Math.max(1.0f, target.getMaxHealth())) >= 0.45f;

                if (dot > 0.60 && !victimWeak && d2 > 20.25 && body.combat().stillWatches(target, s, gameTime)) {
                    // Red-light/green-light freeze when watched from afar, as long as its patience lasts
                    body.halt();
                    body.swell(false);
                } else {
                    body.engage(target);
                    body.walkTo(target, 1.45, 1.0, PathLane.COMPANION, gameTime);
                    if (d2 <= 10.24) {
                        swellAt(level, creeper, s, target);
                    } else {
                        body.swell(false);
                    }
                }
                return true;
            }
            default -> {
                body.swell(false);
                return false;
            }
        }
    }

    /** Lights the fuse only for someone in sight, and never with a friend in the blast. */
    private static void swellAt(ServerLevel level, Creeper creeper, FluctlightState s, LivingEntity foe) {
        BodyController body = BodyController.of(creeper);
        if (hasFriendInBlast(level, creeper, s, foe)) {
            body.swell(false);
            return;
        }
        Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(creeper, foe, true);
        if (sight != Sight.UNKNOWN) {
            body.swell(sight == Sight.VISIBLE);
        }
    }

    private static boolean hasFriendInBlast(ServerLevel level, Creeper creeper, FluctlightState s, LivingEntity foe) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, creeper.getBoundingBox().inflate(4.5), LivingEntity::isAlive)) {
            if (e != creeper && e != foe
                    && s.getLambda(e.getUUID().getMostSignificantBits(), e.getUUID().getLeastSignificantBits()) >= 0.35f) {
                return true;
            }
        }
        return false;
    }

    private static boolean handleWolf(ServerLevel level, Wolf wolf, FluctlightState s, IntentCommand cmd, LivingEntity target) {
        long gameTime = level.getGameTime();
        if (cmd == IntentCommand.STALK_AND_BETRAY && target != null && hatesEnoughToHunt(wolf, s, target)) {
            stalkAsWolf(wolf, s, target, target.position(), gameTime);
            return true;
        }

        if (cmd == IntentCommand.PROTECT_ALLY && target != null && s.stigmaLevel > 0) {
            // No HP/defense/speed buffs applied (v0.3 contract: zero artificial stat buffs).
            LivingEntity attacker = Cortex.of(wolf).culprit(level, target, gameTime);
            if (attacker != null) {
                BodyController body = BodyController.of(wolf);
                Vec3 dirToAttacker = attacker.position().subtract(target.position());
                double len = dirToAttacker.length();
                Vec3 guardPos = len > 1e-4
                        ? target.position().add(dirToAttacker.scale(1.6 / len))
                        : target.position();
                body.engage(attacker);
                body.lookAt(attacker, 30.0f, 30.0f);
                body.walkTo(guardPos.x, guardPos.y, guardPos.z, 1.35, 1.0, PathLane.URGENT, gameTime);
                if (body.strike(attacker, gameTime)) {
                    s.helpedCount++;
                }
                return true;
            }
        }
        return false;
    }

    /**
     * Malice carried out for one tick, for any species.
     *
     * @param at where the stalker believes the victim to be
     */
    public static MindActionResult stalk(Mob mob, FluctlightState s, LivingEntity victim, Vec3 at, long gameTime) {
        if (mob instanceof Wolf wolf && hatesEnoughToHunt(wolf, s, victim)) {
            return stalkAsWolf(wolf, s, victim, at, gameTime);
        }
        return FluctlightOverrideGoal.stalk(mob, s, victim, at, gameTime);
    }

    private static boolean hatesEnoughToHunt(Wolf wolf, FluctlightState s, LivingEntity target) {
        long most = target.getUUID().getMostSignificantBits();
        long least = target.getUUID().getLeastSignificantBits();
        // Released wolves never attack their partner; an order to sit binds even a wolf full of malice
        return !(s.bondReleased && s.isPartnerUuid(most, least))
                && !wolf.isOrderedToSit()
                && s.getLambda(most, least) < -0.30f;
    }

    /** Circles while watched, strikes when the back is turned, the prey is weak or its patience ends. */
    private static MindActionResult stalkAsWolf(Wolf wolf, FluctlightState s, LivingEntity target, Vec3 at, long gameTime) {
        CompoundTag data = wolf.getPersistentData();
        BodyController body = BodyController.of(wolf);
        body.lieDown(false);
        wolf.setRemainingPersistentAngerTime(40);
        body.lookAt(at.x, at.y + target.getEyeHeight(), at.z, 30.0f, 30.0f);

        Vec3 toWolf = wolf.position().subtract(at);
        double dist = toWolf.length();
        double lookDot = dist > 1e-4 ? target.getLookAngle().dot(toWolf.scale(1.0 / dist)) : 0.0;
        boolean backTurned = lookDot < -0.35;

        if (!FluctlightOverrideGoal.isWeak(target) && !backTurned && body.combat().stillWatches(target, s, gameTime)) {
            if (gameTime >= data.getLong(NBT_HOOK_NEXT_GROWL)) {
                wolf.playSound(SoundEvents.WOLF_GROWL, 0.8f, 0.9f);
                data.putLong(NBT_HOOK_NEXT_GROWL, gameTime + 60L);
            }
            Vec3 radial = dist > 1e-4 ? toWolf.scale(1.0 / dist) : new Vec3(1.0, 0.0, 0.0);
            Vec3 tangent = new Vec3(-radial.z, 0.0, radial.x);
            Vec3 dest = at.add(radial.scale(7.0)).add(tangent.scale(2.5));
            body.walkTo(dest.x, dest.y, dest.z, 1.05, 1.0, PathLane.COMPANION, gameTime);
            return MindActionResult.RUNNING;
        }
        body.engage(target);
        if (gameTime >= data.getLong(NBT_WOLF_POUNCE_CD) && dist >= 1.5 && dist <= 10.0) {
            Vec3 lunge = at.subtract(wolf.position()).normalize();
            body.nudge(lunge.x * 0.55, 0.28, lunge.z * 0.55);
            data.putLong(NBT_WOLF_POUNCE_CD, gameTime + 60L);
        }
        MindActionResult way = body.walkTo(at.x, at.y, at.z, 1.35, 1.0, PathLane.COMPANION, gameTime);
        if (body.strike(target, gameTime)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            s.harmedCount++;
        }
        return way == MindActionResult.BLOCKED ? way : MindActionResult.RUNNING;
    }

    private static boolean handleEnderMan(
            ServerLevel level,
            EnderMan enderman,
            FluctlightState s,
            IntentCommand cmd,
            LivingEntity target
    ) {
        ensureEnderManProfileAndTruce(enderman, s);
        long gameTime = level.getGameTime();
        BodyController body = BodyController.of(enderman);
        CompoundTag data = enderman.getPersistentData();

        if (cmd == IntentCommand.INVESTIGATE_CURIOSITY) {
            Vec3 goal = resolvePrismTarget(level, enderman);
            if (goal == null) {
                LivingEntity nearest = level.getNearestPlayer(enderman, 16.0);
                if (nearest != null) {
                    goal = nearest.position();
                }
            }
            if (goal != null) {
                body.lookAt(goal.x, goal.y + 0.5, goal.z, 25.0f, 25.0f);
                double d2 = enderman.position().distanceToSqr(goal);
                if (d2 >= 49.0 && gameTime >= data.getLong(NBT_ENDER_BLINK_CD)) {
                    Vec3 dir = goal.subtract(enderman.position()).normalize();
                    Vec3 dest = enderman.position().add(dir.scale(4.5));
                    if (trySafeShortTeleport(level, enderman, dest)) {
                        data.putLong(NBT_ENDER_BLINK_CD, gameTime + 80L);
                    }
                } else {
                    body.walkTo(goal.x, goal.y, goal.z, 1.0, 4.5, PathLane.AMBIENT, gameTime);
                }
                return true;
            }
        }

        if (cmd == IntentCommand.PROTECT_ALLY && target != null) {
            long most = target.getUUID().getMostSignificantBits();
            long least = target.getUUID().getLeastSignificantBits();
            float allyLambda = s.getLambda(most, least);
            float allyX = s.getOtherDeficit(most, least);
            LivingEntity attacker = Cortex.of(enderman).culprit(level, target, gameTime);

            if (allyLambda > 0.40f && attacker != null) {
                boolean urgent = allyX > 0.70f || target.hurtTime > 0 || attacker.distanceToSqr(target) < 36.0;
                double dAttackerSq = enderman.distanceToSqr(attacker);
                if (urgent && dAttackerSq >= 16.0 && dAttackerSq <= 256.0 && gameTime >= data.getLong(NBT_ENDER_RESCUE_CD)) {
                    Vec3 awayFromAlly = attacker.position().subtract(target.position());
                    Vec3 dir = awayFromAlly.lengthSqr() > 1e-4 ? awayFromAlly.normalize() : new Vec3(1.0, 0.0, 0.0);
                    Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
                    Vec3 dest = attacker.position().add(side.scale(1.5));
                    if (trySafeShortTeleport(level, enderman, dest)) {
                        if (body.strike(attacker, gameTime)) {
                            s.helpedCount++;
                            attacker.push(dir.x * 0.9, 0.35, dir.z * 0.9);
                            attacker.hurtMarked = true;
                        }
                        data.putLong(NBT_ENDER_RESCUE_CD, gameTime + 80L);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean trySafeShortTeleport(ServerLevel level, EnderMan enderman, Vec3 approxDest) {
        BlockPos base = BlockPos.containing(approxDest);
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos pos = base.offset(0, dy, 0);
            if (level.getBlockState(pos).isAir()
                    && level.getBlockState(pos.above()).isAir()
                    && !level.getBlockState(pos.below()).isAir()) {
                double oldX = enderman.getX();
                double oldY = enderman.getY() + 1.0;
                double oldZ = enderman.getZ();
                enderman.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                level.sendParticles(ParticleTypes.PORTAL, oldX, oldY, oldZ, 12, 0.3, 0.5, 0.3, 0.1);
                level.sendParticles(ParticleTypes.PORTAL, enderman.getX(), enderman.getY() + 1.0, enderman.getZ(), 16, 0.3, 0.5, 0.3, 0.1);
                enderman.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0f, 1.0f);
                return true;
            }
        }
        return false;
    }
}
