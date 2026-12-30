package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.core.mind.GroundScore;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.StrikeRhythm;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.core.social.HordeTactics;
import com.fluctlight.mc.core.social.Observation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * One silverfish hurt, and the whole nest is up: the alarm runs from one to the next, all of them burst apart, and then
 * they dart in and out from every side. One that is hurt and has nobody left creeps back into the dark.
 */
public final class SilverfishConduct extends MonsterConduct {
    private static final double EARSHOT = 10.0;
    private static final long KNOWN_FOR = 60L;
    private static final double REACH = 14.0;
    private static final double RING = 3.2;
    private static final double SCATTER = 0.32;
    private static final double HOP = 0.24;
    private static final long SCATTERS = 12L;
    private static final long DARTS_OUT = 12L;
    private static final long STRAIGHT = 20L;
    private static final long RIPPLE = 60L;
    private static final long HIDES = 160L;

    private final CoverSense cover;
    private long scattersUntil;
    private double scatterX;
    private double scatterZ;
    private long dartsOutUntil;
    private long straightUntil;
    private long alarmReadyAt;
    private long hidesUntil;
    private boolean hides;
    private int alarms;

    SilverfishConduct(Mob mob) {
        super(mob);
        cover = new CoverSense(mob, GroundScore.Taste.CREEP_AWAY);
    }

    @Override
    protected boolean isMate(Mob other) {
        return other.getType() == EntityType.SILVERFISH;
    }

    @Override
    protected double earshot() {
        return EARSHOT;
    }

    @Override
    void hurt(ServerLevel level, LivingEntity attacker, long now) {
        if (now >= alarmReadyAt && isAnEnemy(attacker)) {
            join(attacker, now); // the others look at whom it is after
            alarm(level, attacker, now);
        }
    }

    @Override
    protected void onSpotted(ServerLevel level, LivingEntity enemy, long now) {
        if (now >= alarmReadyAt) {
            alarm(level, enemy, now);
        }
    }

    private boolean isAnEnemy(LivingEntity who) {
        return mob.canAttack(who) && !(who instanceof Mob m && isMate(m));
    }

    private void alarm(ServerLevel level, LivingEntity about, long now) {
        if (call(level, muster(level, Muster.Kind.SWARM, about, now), about, Observation.Kind.DANGER, SocialVoice.SILVERFISH_ALARM, 2, now)) {
            alarmReadyAt = now + RIPPLE;
            alarms++;
            scatter(about.getX(), about.getZ(), now);
        }
    }

    @Override
    protected void onCall(ServerLevel level, Observation what, Mob caller, long now) {
        if (now < alarmReadyAt) {
            return;
        }
        alarmReadyAt = now + RIPPLE;
        alarms++;
        scatter(caller.getX(), caller.getZ(), now);
        if (what.mayBePassedOn(now)) {
            SocietyDirector.of(level).callAmong(mob, what, SocialVoice.SILVERFISH_ALARM, EARSHOT, Muster.Kind.SWARM.max, now, this::isMate);
        }
    }

    /** Off in any direction but that one. */
    private void scatter(double fromX, double fromZ, long now) {
        double turn = (mob.getRandom().nextDouble() - 0.5) * Math.PI * 0.9;
        HerdTactics.fanOut(mob.getX(), mob.getZ(), fromX, fromZ, turn, 3.0, spot);
        scatterX = spot.x;
        scatterZ = spot.z;
        scattersUntil = now + SCATTERS;
        body.nudge((spot.x - mob.getX()) / 3.0 * SCATTER, HOP, (spot.z - mob.getZ()) / 3.0 * SCATTER);
    }

    @Override
    protected boolean engages(ServerLevel level, LivingEntity enemy, long now) {
        hides = mates == 0 && SocietyDirector.share(mob) < 0.5f && now >= hidesUntil;
        if (hides) {
            return true;
        }
        return foe.knownWithin(now, KNOWN_FOR) && mob.distanceToSqr(enemy) <= REACH * REACH
                && (now < scattersUntil || muster(level, Muster.Kind.SWARM, enemy, now).size() > 1);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now) {
        if (hides) {
            creepAway(level, enemy, now);
            return;
        }
        if (now < scattersUntil) {
            body.walkTo(scatterX, mob.getY(), scatterZ, 1.25, 0.6, PathLane.URGENT, now);
            return;
        }
        CombatActuator combat = body.combat();
        double own = bearingFrom(enemy);
        double slot = muster(level, Muster.Kind.SWARM, enemy, now).slotOf(mob, own);
        if (body.strikePhase(now) == StrikeRhythm.Phase.FOLLOW && now >= dartsOutUntil) {
            dartsOutUntil = now + DARTS_OUT;
        }
        boolean out = now < dartsOutUntil;
        if (!out && (now < straightUntil || HordeTactics.onStation(own, slot))) {
            combat.press(enemy, at, null, 1.15, PathLane.COMPANION, purpose, now);
            return;
        }
        HordeTactics.approach(at.x, at.z, own, distanceTo(enemy), slot, RING, spot);
        MindActionResult way = combat.press(enemy, at, spot, 1.15, PathLane.COMPANION, purpose, now);
        if (way == MindActionResult.BLOCKED || way == MindActionResult.SUCCEEDED && !out) {
            straightUntil = now + STRAIGHT;
        }
    }

    /** Once it is out of sight it is after nobody any more; the next stone does the rest. */
    private void creepAway(ServerLevel level, LivingEntity enemy, long now) {
        boolean knows = cover.seek(level, foe.x, foe.y + enemy.getEyeHeight(), foe.z, now);
        if (knows && cover.isThere() && !foe.visible() || foe.known() && !foe.knownWithin(now, KNOWN_FOR)) {
            isSafe(enemy, now);
            return;
        }
        if (!knows) {
            HerdTactics.away(mob.getX(), mob.getZ(), foe.known() ? foe.x : enemy.getX(), foe.known() ? foe.z : enemy.getZ(), 6.0, spot);
        }
        MindActionResult way = body.walkTo(knows ? cover.x() : spot.x, knows ? cover.y() : mob.getY(), knows ? cover.z() : spot.z,
                1.25, 0.5, PathLane.URGENT, now);
        if (way == MindActionResult.BLOCKED) {
            cover.blocked(now + 60L);
            hidesUntil = now + 60L; // with its back to the wall it bites
        } else if (way == MindActionResult.SUCCEEDED && knows) {
            cover.forget(); // seen even here: another corner, then
        }
    }

    private void isSafe(LivingEntity enemy, long now) {
        hidesUntil = now + HIDES;
        hides = false;
        cover.forget();
        body.halt();
        body.spare(enemy);
    }

    /** How often it took part in an alarm, for tests and tools. */
    public int alarms() {
        return alarms;
    }
}
