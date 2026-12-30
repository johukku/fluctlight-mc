package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.StrikeRhythm;
import com.fluctlight.mc.core.social.ArachnidTactics;
import com.fluctlight.mc.core.social.Observation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.phys.Vec3;

/**
 * Spiders do not run into a face. They go around until the prey looks elsewhere, leap, bite, and are off to the side
 * again. Cave spiders tell each other, almost without a sound, and come from opposite sides. In the light they are as
 * peaceful as ever.
 */
final class ArachnidConduct extends MonsterConduct {
    private enum Phase { STALK, LUNGE, SLIP }

    private static final double EARSHOT = 14.0;
    private static final double REACH = 16.0;
    private static final double STEEP = 2.5;
    private static final long KNOWN_FOR = 40L;
    private static final double SHY_OF_ARMADILLO = 6.0;
    private static final float BRIGHT = 0.5f;
    private static final double NEAREST_CIRCLE = 3.6;
    private static final double WIDEST_CIRCLE = 6.5;
    /** Nobody is circled forever, even one who keeps turning along. */
    private static final int PATIENCE = 60;
    /** One that is in its place waits so long for the others: they come all at once, or it goes alone. */
    private static final long WAITS = 30L;
    private static final long LUNGE = 40L;
    private static final long SLIP = 18L;
    private static final double LEAP_FROM = 1.9;
    private static final double LEAP_TO = 4.6;
    private static final double LEAP = 0.42;
    private static final double LEAP_UP = 0.36;

    private Phase phase = Phase.STALK;
    private int side;
    private long phaseUntil;
    private boolean leapt;
    private boolean armadilloNear;
    private long provokedUntil = Long.MIN_VALUE / 2;
    private long calmsAt = -1L;
    private long straightUntil;
    private long readySince = -1L;

    ArachnidConduct(Mob mob) {
        super(mob);
    }

    private boolean isCaveSpider() {
        return mob.getType() == EntityType.CAVE_SPIDER;
    }

    @Override
    protected boolean isMate(Mob other) {
        return other.getType() == mob.getType();
    }

    @Override
    protected double earshot() {
        return EARSHOT;
    }

    @Override
    protected void beginNotice() {
        armadilloNear = false;
    }

    @Override
    protected void notice(LivingEntity other) {
        armadilloNear |= other instanceof Armadillo a && !a.isScared() && a.distanceToSqr(mob) < SHY_OF_ARMADILLO * SHY_OF_ARMADILLO;
    }

    @SuppressWarnings("deprecation") // the very light by which vanilla decides
    private boolean isBright() {
        return mob.getLightLevelDependentMagicValue() >= BRIGHT;
    }

    @Override
    protected boolean accepts(LivingEntity enemy) {
        return !isBright() || enemy == mob.getLastHurtByMob();
    }

    @Override
    void hurt(ServerLevel level, LivingEntity attacker, long now) {
        provokedUntil = now + 200L;
    }

    @Override
    protected void onSpotted(ServerLevel level, LivingEntity enemy, long now) {
        phase = Phase.STALK;
        side = 0;
        if (isCaveSpider()) {
            call(level, muster(level, Muster.Kind.AMBUSH, enemy, now), enemy, Observation.Kind.CHARGE, SocialVoice.SPIDER_SKITTER, 1, now);
        }
    }

    @Override
    protected boolean engages(ServerLevel level, LivingEntity enemy, long now) {
        if (calmsDown(enemy, now)) {
            body.spare(enemy);
            return false;
        }
        boolean able = !armadilloNear && foe.knownWithin(now, KNOWN_FOR) && mob.distanceToSqr(enemy) <= REACH * REACH
                && Math.abs(enemy.getY() - mob.getY()) <= STEEP && !mob.isInWater();
        if (able) {
            muster(level, Muster.Kind.AMBUSH, enemy, now);
        }
        return able;
    }

    /** Vanilla lets a spider in the light lose interest sooner or later. So does this, unless it means this very one. */
    private boolean calmsDown(LivingEntity enemy, long now) {
        if (!isBright() || now < provokedUntil || lambda(SocietyDirector.heart(mob), enemy) < -0.30f) {
            calmsAt = -1L;
            return false;
        }
        if (calmsAt < 0L) {
            calmsAt = now + 40L + mob.getRandom().nextInt(160);
        }
        return now >= calmsAt;
    }

    private void begin(Phase next, long until) {
        phase = next;
        phaseUntil = until;
        leapt = false;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now) {
        double gaze = gazeOf(enemy);
        double own = bearingFrom(enemy);
        double distance = distanceTo(enemy);
        if (side == 0) {
            side = ArachnidTactics.side(gaze, own, handedness());
            begin(Phase.STALK, now + PATIENCE + mob.getRandom().nextInt(20));
        }
        switch (phase) {
            case STALK -> stalk(level, enemy, at, purpose, gaze, own, distance, now);
            case LUNGE -> lunge(enemy, at, purpose, distance, now);
            case SLIP -> slip(enemy, at, purpose, gaze, own, now);
        }
    }

    private void stalk(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, double gaze, double own,
                       double distance, long now) {
        Muster swarm = muster(level, Muster.Kind.AMBUSH, enemy, now);
        double wanted = swarm.size() > 1 ? swarm.slotOf(mob, own) : ArachnidTactics.flank(gaze, own, side);
        boolean seen = Math.cos(own - gaze) > ArachnidTactics.GAZE;
        boolean ready = distance <= WIDEST_CIRCLE + 1.0 && ArachnidTactics.onStation(own, wanted) && !seen;
        readySince = !ready ? -1L : readySince < 0L ? now : readySince;
        boolean together = swarm.isEveryoneReady(mob, ready);
        if (ready && (together || now - readySince >= WAITS) || now >= phaseUntil || now < straightUntil) {
            begin(Phase.LUNGE, now + LUNGE);
            lunge(enemy, at, purpose, distance, now);
            return;
        }
        double radius = Math.max(NEAREST_CIRCLE, Math.min(WIDEST_CIRCLE, distance * 0.85));
        ArachnidTactics.circle(at.x, at.z, gaze, own, wanted, radius, spot);
        if (body.combat().press(enemy, at, spot, 1.0, PathLane.COMPANION, purpose, now) == MindActionResult.BLOCKED) {
            straightUntil = now + 60L;
        }
    }

    private void lunge(LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, double distance, long now) {
        body.combat().press(enemy, at, null, 1.0, PathLane.COMPANION, purpose, now);
        if (!leapt && foe.visible() && mob.onGround() && distance >= LEAP_FROM && distance <= LEAP_TO) {
            leapt = true;
            Vec3 v = mob.getDeltaMovement();
            body.nudge((enemy.getX() - mob.getX()) / distance * LEAP - v.x * 0.8, LEAP_UP, (enemy.getZ() - mob.getZ()) / distance * LEAP - v.z * 0.8);
        }
        if (body.strikePhase(now) == StrikeRhythm.Phase.FOLLOW) {
            begin(Phase.SLIP, now + SLIP);
        } else if (now >= phaseUntil) {
            side = 0;
        }
    }

    /** Away from the bite, toward the side where nobody looks. */
    private void slip(LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, double gaze, double own, long now) {
        int away = ArachnidTactics.side(gaze, own, side);
        ArachnidTactics.circle(at.x, at.z, gaze, own, ArachnidTactics.flank(gaze, own, away) + away * 0.5, NEAREST_CIRCLE + 1.0, spot);
        if (now >= phaseUntil || body.combat().press(enemy, at, spot, 1.15, PathLane.COMPANION, purpose, now) == MindActionResult.BLOCKED) {
            side = 0;
        }
    }

    boolean isLunging() {
        return phase == Phase.LUNGE;
    }
}
