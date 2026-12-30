package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.social.Observation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.phys.Vec3;

/**
 * Archers without a banner. Those who shoot at the same one open their line, so that nobody stands behind another, and
 * hardly ever shoot twice from the same spot: a step to the side, or behind a corner and out again. A stray keeps its
 * distance and gives ground to whoever comes near. A bogged that has hit is gone the next moment.
 */
final class ArcherConduct extends MonsterConduct {
    private static final double EARSHOT = 16.0;
    private static final long KNOWN_FOR = 100L;
    private static final double WOLF_NEAR = 6.0;
    private static final double STRAY_KITES = 6.0;
    private static final double STRAY_NEAR = 10.0;
    private static final double OUT_OF_LINE = Math.toRadians(8.0);
    private static final long STEP_PAUSE = 12L;
    private static final double SHIFT = 2.6;
    private static final double AWAY_AFTER_HIT = 3.6;
    /** Between two shots it does not stand still either. While it draws, it does. */
    private static final double SWAY = 1.6;
    private static final long SWAY_PAUSE = 24L;
    private static final long DUCK_MAX = 70L;
    private static final long LURK = 16L;

    private final CoverSense cover;
    private boolean wolfNear;
    private int shotsSeen;
    private int hitsSeen;
    private int sinceCover;
    private double shift;
    private int side = handedness();
    private long nextStepAt;
    private long nextSwayAt;

    private boolean ducks;
    private long duckUntil;
    private long lurkUntil;

    ArcherConduct(Mob mob) {
        super(mob);
        cover = new CoverSense(mob);
    }

    @Override
    protected boolean isMate(Mob other) {
        return other.getType().is(Ecology.ARCHER_SQUAD);
    }

    @Override
    protected double earshot() {
        return EARSHOT;
    }

    @Override
    protected void beginNotice() {
        wolfNear = false;
    }

    @Override
    protected void notice(LivingEntity other) {
        wolfNear |= other instanceof Wolf && other.distanceToSqr(mob) < WOLF_NEAR * WOLF_NEAR;
    }

    private boolean isStray() {
        return mob.getType() == EntityType.STRAY;
    }

    private boolean isBogged() {
        return mob.getType() == EntityType.BOGGED;
    }

    @Override
    protected void onSpotted(ServerLevel level, LivingEntity enemy, long now) {
        call(level, muster(level, Muster.Kind.ARCHERS, enemy, now), enemy, Observation.Kind.CHARGE, SocialVoice.ARCHER_RATTLE, 1, now);
    }

    @Override
    protected boolean engages(ServerLevel level, LivingEntity enemy, long now) {
        // Dogs, the sun and a sword are matters that vanilla has settled for them
        boolean able = !wolfNear && foe.knownWithin(now, KNOWN_FOR) && mob.isHolding(i -> i.getItem() instanceof BowItem)
                && !isSunny(level, mob.getX(), mob.getY(), mob.getZ());
        if (!able) {
            ducks = false;
        }
        return able;
    }

    private static boolean isSunny(ServerLevel level, double x, double y, double z) {
        return level.isDay() && level.canSeeSky(BlockPos.containing(x, y + 0.5, z));
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now) {
        CombatActuator combat = body.combat();
        Muster line = muster(level, Muster.Kind.ARCHERS, enemy, now);
        cover.seek(level, foe.x, foe.y + enemy.getEyeHeight(), foe.z, now);
        if (ducks && stayDown(enemy, now)) {
            return;
        }
        combat.attack(enemy, at, 1.0, PathLane.COMPANION, purpose, now);
        if (combat.shotsFired() != shotsSeen) {
            shotsSeen = combat.shotsFired();
            sinceCover++;
            shift = SHIFT;
            nextStepAt = now;
            if (sinceCover >= 2 && !isStray()) {
                duck(level, now);
            }
        }
        if (combat.hitsLanded() != hitsSeen) {
            hitsSeen = combat.hitsLanded();
            if (isBogged()) {
                shift = AWAY_AFTER_HIT;
                nextStepAt = now;
                duck(level, now);
            }
        }
        if (!ducks && foe.visible() && now >= nextStepAt) {
            reposition(level, enemy, line, now);
        }
    }

    private void duck(ServerLevel level, long now) {
        if (cover.isFound() && !cover.isThere() && !isSunny(level, cover.x(), cover.y(), cover.z())) {
            ducks = true;
            duckUntil = now + DUCK_MAX;
            lurkUntil = 0L;
            sinceCover = 0;
        }
    }

    /** @return false once it is time to come out again */
    private boolean stayDown(LivingEntity enemy, long now) {
        body.lookAt(foe, 30.0f, 30.0f, now);
        if (now >= duckUntil || lurkUntil != 0L && (now >= lurkUntil && !body.combat().isReloading(now) || foe.visible())) {
            ducks = false;
        } else if (cover.isThere()) {
            body.halt();
            if (lurkUntil == 0L) {
                foe.look(com.fluctlight.mc.core.mind.Sight.HIDDEN, foe.most, foe.least, 0.0, 0.0, 0.0, 0.0, 0.0, now);
                lurkUntil = now + LURK;
            }
        } else if (body.walkTo(cover.x(), cover.y(), cover.z(), 1.15, 0.7, PathLane.COMPANION, now) == MindActionResult.BLOCKED) {
            cover.blocked(now + 100L);
            ducks = false;
        }
        if (!ducks) {
            cover.forget(); // the next one is another one
        }
        return ducks;
    }

    private void reposition(ServerLevel level, LivingEntity enemy, Muster line, long now) {
        double distance = distanceTo(enemy);
        double own = bearingFrom(enemy);
        nextStepAt = now + STEP_PAUSE;
        if (isStray() && (distance < STRAY_KITES || distance < STRAY_NEAR && body.combat().isReloading(now))) {
            for (double turn : new double[]{0.0, side * 0.9, side * -0.9}) {
                if (step(level, enemy, mob.getX() + Math.cos(own + turn) * 3.2, mob.getZ() + Math.sin(own + turn) * 3.2, now)) {
                    nextStepAt = now + 6L;
                    return;
                }
            }
            return;
        }
        double turn = line.size() > 1 ? TacticalMind.wrap(line.slotOf(mob, own) - own) : 0.0;
        if (Math.abs(turn) > OUT_OF_LINE) {
            double arc = Math.copySign(Math.min(Math.abs(turn), 3.0 / Math.max(3.0, distance)), turn);
            if (along(level, enemy, own + arc, distance, now)) {
                side = turn > 0.0 ? 1 : -1;
                shift = 0.0;
                return;
            }
        }
        if (shift == 0.0 && now >= nextSwayAt && body.combat().isReloading(now + STEP_PAUSE)) {
            shift = SWAY;
        }
        if (shift > 0.0) {
            nextSwayAt = now + SWAY_PAUSE;
            double arc = side * shift / Math.max(3.0, distance);
            if (along(level, enemy, own + arc, distance, now) || along(level, enemy, own - arc, distance, now)) {
                shift = 0.0;
            }
            side = -side; // to and fro, or it would walk all the way around
        }
    }

    private boolean along(ServerLevel level, LivingEntity enemy, double bearing, double distance, long now) {
        return step(level, enemy, enemy.getX() + Math.cos(bearing) * distance, enemy.getZ() + Math.sin(bearing) * distance, now);
    }

    private boolean step(ServerLevel level, LivingEntity enemy, double x, double z, long now) {
        return !isSunny(level, x, mob.getY(), z) && body.combat().stepTo(level, x, z, enemy, now);
    }

    /** For tests and tools. */
    boolean isDucking() {
        return ducks;
    }
}
