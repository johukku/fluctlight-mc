package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.mind.Waypoint;
import com.fluctlight.mc.core.social.HordeTactics;
import com.fluctlight.mc.core.social.Observation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Zombies and their like. The first to see someone stops, raises its arms and groans; whoever hears it comes, and all
 * of them close in from every side at once. A zombie that is falling apart falters. A husk never does. A drowned with
 * a trident stays back and throws past the others.
 */
final class HordeConduct extends MonsterConduct {
    private static final double EARSHOT = 18.0;
    private static final double BEGINS = 16.0;
    private static final double ENDS = 20.0;
    private static final double STEEP = 3.0;
    private static final long KNOWN_FOR = 60L;
    private static final long GROAN = 14L;
    private static final long STRAIGHT = 60L;
    private static final long LAST_STEPS = 20L;
    private static final double AT_ARMS_LENGTH = 0.6;
    /** In tatters: it hangs back once, as long as there are others to hide behind. */
    private static final float TATTERED = 0.35f;
    private static final long FALTERS = 70L;
    private static final double FALTER_RING = 5.0;
    private static final long SWIM = 20L;

    private final Waypoint aside = new Waypoint();
    private boolean leads;
    private long groansUntil = Long.MIN_VALUE / 2;
    private long straightUntil;
    private boolean faltered;
    private long faltersUntil;
    private long swimsUntil;

    HordeConduct(Mob mob) {
        super(mob);
    }

    @Override
    protected boolean isMate(Mob other) {
        return other.getType().is(Ecology.HORDE_MEMBERS);
    }

    @Override
    protected double earshot() {
        return EARSHOT;
    }

    private boolean isHusk() {
        return mob.getType() == EntityType.HUSK;
    }

    @Override
    protected boolean isRelentless() {
        return isHusk() && leads;
    }

    @Override
    protected boolean accepts(LivingEntity enemy) {
        return !(mob instanceof Drowned drowned) || drowned.okTarget(enemy); // by day it does not leave the water
    }

    private boolean isThrower() {
        return mob instanceof Drowned && mob.getMainHandItem().is(Items.TRIDENT);
    }

    @Override
    protected void onSpotted(ServerLevel level, LivingEntity enemy, long now) {
        if (accepts(enemy) && call(level, muster(level, Muster.Kind.HORDE, enemy, now), enemy, Observation.Kind.CHARGE,
                SocialVoice.HORDE_GROAN, 1, now)) {
            groansUntil = now + GROAN;
        }
    }

    @Override
    protected boolean engages(ServerLevel level, LivingEntity enemy, long now) {
        double reach = leads ? ENDS : BEGINS;
        leads = false;
        if (!accepts(enemy) || !foe.knownWithin(now, KNOWN_FOR) || mob.distanceToSqr(enemy) > reach * reach) {
            return false;
        }
        boolean thrower = isThrower();
        if (!thrower && (Math.abs(enemy.getY() - mob.getY()) > STEEP || mob.isInWater() || enemy.isInWater())) {
            return false; // climbing and swimming are done as ever
        }
        Muster horde = muster(level, Muster.Kind.HORDE, enemy, now);
        leads = thrower || isHusk() || horde.size() > 1 || now < groansUntil;
        return leads;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now) {
        CombatActuator combat = body.combat();
        if (now < groansUntil && !mob.isWithinMeleeAttackRange(enemy)) {
            combat.threaten(enemy, at, now);
            return;
        }
        if (isThrower()) {
            throwPast(enemy, at, purpose, now);
            return;
        }
        Muster horde = muster(level, Muster.Kind.HORDE, enemy, now);
        double own = bearingFrom(enemy);
        double distance = distanceTo(enemy);
        double slot = horde.slotOf(mob, own);
        if (!faltered && !isHusk() && horde.size() >= 3 && distance < FALTER_RING + 1.5
                && SocietyDirector.share(mob) < TATTERED) {
            faltered = true;
            faltersUntil = now + FALTERS;
        }
        double ring = now < faltersUntil ? FALTER_RING
                : isHusk() ? HordeTactics.RING : HordeTactics.radius(horde.placeOf(mob), horde.size());
        boolean waits = ring > HordeTactics.RING;
        if (!waits && !HordeTactics.onStation(own, slot) && mob.isWithinMeleeAttackRange(enemy)) {
            // Whoever has got hold of them does not let go, but shuffles aside for the others
            double arm = (mob.getBbWidth() + enemy.getBbWidth()) * 0.5 + AT_ARMS_LENGTH;
            HordeTactics.approach(at.x, at.z, own, arm, slot, arm, spot);
            combat.pressAround(enemy, at, spot, 1.0, PathLane.COMPANION, purpose, now);
            return;
        }
        if (now < straightUntil || !waits && HordeTactics.onStation(own, slot)) {
            combat.press(enemy, at, null, 1.0, PathLane.COMPANION, purpose, now);
            return;
        }
        if (waits && HordeTactics.onStation(own, slot) && Math.abs(distance - ring) < 1.0) {
            combat.threaten(enemy, at, now); // in the second row, until there is a gap
            return;
        }
        HordeTactics.approach(at.x, at.z, own, distance, slot, ring, spot);
        MindActionResult way = combat.press(enemy, at, spot, 1.0, PathLane.COMPANION, purpose, now);
        if (way == MindActionResult.BLOCKED) {
            straightUntil = now + STRAIGHT; // no way around here
        } else if (way == MindActionResult.SUCCEEDED && !waits) {
            straightUntil = now + LAST_STEPS;
        }
    }

    /** From dry ground it steps aside by itself; in the water there is no ground to step on, so it swims. */
    private void throwPast(LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now) {
        CombatActuator combat = body.combat();
        if (now >= swimsUntil && mob.isInWater() && combat.isHoldingFire()) {
            swimsUntil = now + SWIM;
            TacticalMind.sidestep(mob.getX(), mob.getZ(), enemy.getX(), enemy.getZ(), handedness(), 3.0, aside);
        }
        if (now < swimsUntil) {
            body.lookAt(at.x, at.y + enemy.getEyeHeight(), at.z, 30.0f, 30.0f);
            if (body.walkTo(aside.x, mob.getY(), aside.z, 1.0, 0.8, PathLane.COMPANION, now) != MindActionResult.RUNNING) {
                swimsUntil = now;
            }
            return;
        }
        combat.attack(enemy, at, 1.0, PathLane.COMPANION, purpose, now);
    }
}
