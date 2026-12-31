package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.FormationDoctrine;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.LineStandoff;
import com.fluctlight.mc.core.legion.VolleyDrill;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.registry.ModSounds;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * What each arm does with its feet and its weapon when it fights on foot. When a blow lands and whom it hurts is the
 * same for all of them and stands in {@link LegionConduct}.
 */
abstract class LegionArms {
    private static final long NEVER = Long.MIN_VALUE / 2;
    private static final double SHIELD_UP_WITHIN = 10.0;
    private static final long SHOT_AT = 60L;

    final LegionConduct self;
    final RetainerEntity soldier;
    final BodyController body;
    final HerdTactics.Spot spot = new HerdTactics.Spot();

    private LegionArms(LegionConduct self) {
        this.self = self;
        soldier = self.soldier;
        body = self.body;
    }

    static LegionArms of(LegionConduct self) {
        return switch (self.soldier.legionClass()) {
            case LAMPBEARER_LANCER -> new Sword(self);
            case VIGIL_SHIELD -> new Vigil(self);
            case BELL_ARCHER -> new Archer(self);
            case OBSIDIAN_VANGUARD -> new Vanguard(self);
            case IRONGATE_HALBERDIER -> new Halberd(self);
            case OBSIDIAN_CLEAVER -> new Cleaver(self);
            case SILENT_VOLLEY -> new Volley(self);
            case STANDARD_BEARER -> new Sidearm(self);
        };
    }

    /** What anyone does who has a great banner in both hands. */
    static LegionArms withBanner(LegionConduct self) {
        return new Bearer(self);
    }

    /** One tick of a fight. It is neither staggered nor braced. */
    abstract void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now);

    /** Every tick, whether it fights or not. */
    void tend(ServerLevel level, long now) {
    }

    /** Every tick in which it does not fight. */
    void rest(long now) {
        lowerShield();
    }

    /** Whatever it is in the middle of, it is over. */
    void drop(long now) {
        rest(now);
    }

    /** Its turn to shoot came. */
    void loosed(boolean flew, long now) {
    }

    /** A horse has run upon its point. */
    void receivedCharge(long now) {
    }

    final double distanceTo(Vec3 at) {
        double dx = at.x - soldier.getX();
        double dz = at.z - soldier.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** @return whether its ordinary blow begins now */
    final boolean blow(LivingEntity enemy, long now) {
        return self.isRested(now) && soldier.isWithinMeleeAttackRange(enemy) && self.sees(enemy, now)
                && self.begin(soldier.legionClass().blow(), enemy, now);
    }

    // ---- In the line ----------------------------------------------------------------------------------

    /** So far to either side of where the line looks an enemy is before it, and not beside or behind it. */
    private static final double BEFORE_THE_LINE = 80.0;

    /**
     * The nearest enemy before the line that its weapon reaches from its place, or with a step no longer than the leash.
     * Whoever rides past is struck if they come this near, and let go if they do not.
     *
     * @param place where it stands in the line
     */
    final LivingEntity before(LegionLine line, HerdTactics.Spot place, LivingEntity enemy, double leash) {
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (int i = -1; i < self.strangerCount(); i++) {
            LivingEntity foe = i < 0 ? enemy : self.foeNearby(i);
            if (foe == null || Math.abs(foe.getY() - soldier.getY()) > 3.0) {
                continue;
            }
            double dx = foe.getX() - place.x;
            double dz = foe.getZ() - place.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            boolean ahead = d < 0.5 || (dx * line.faceX(place) + dz * line.faceZ(place)) / d >= Math.cos(Math.toRadians(BEFORE_THE_LINE));
            // Nobody takes a step after someone on a horse that runs
            double leave = isRunning(foe) ? 0.0 : leash;
            if (ahead && d < nearest && !Double.isNaN(FormationDoctrine.Profile.stepOut(d, soldier.reach(), leave))) {
                nearest = d;
                best = foe;
            }
        }
        return best;
    }

    /** On a horse, and the horse is not standing. */
    static boolean isRunning(LivingEntity who) {
        return who.getVehicle() instanceof WarhorseEntity steed && steed.pace() > STANDS;
    }

    /** Slower than this a horse has been stopped. */
    private static final double STANDS = 0.10;
    /** From the edge of its reach it comes this much nearer, so that the blow does not fall short. */
    private static final double SURELY = 0.5;

    /**
     * Stands in its place, or as far out of it toward someone as the leash allows and the weapon needs.
     *
     * @param toward null if there is no reason to leave the place
     * @return whether it stands in its place and looks where the line looks
     */
    final boolean keepPlace(LegionLine line, HerdTactics.Spot place, LivingEntity toward, double leash, LivingEntity enemy, double speed, long now) {
        double step = 0.0;
        float ahead = LegionConduct.yawOf(line.faceX(place), line.faceZ(place));
        if (toward != null) {
            double dx = toward.getX() - place.x;
            double dz = toward.getZ() - place.z;
            double d = Math.max(1.0e-3, Math.sqrt(dx * dx + dz * dz));
            step = Math.min(leash, Math.max(0.0, d - soldier.reach() + SURELY));
            place.x += dx / d * step;
            place.z += dz / d * step;
        }
        boolean there = self.goTo(place.x, place.z, toward == null ? enemy : toward, speed, now);
        if (!there || step > 0.0) {
            return false;
        }
        self.turnTo(ahead, 12.0f);
        return true;
    }

    /**
     * Goes for the one enemy everybody goes for, as long as that one is not farther from its place than the leash: up
     * to them, one blow after the other, and on to the next. Nobody runs after a horse.
     *
     * @param place where it stands in the line
     * @return whether there is such an enemy, and it is on its way there
     */
    final boolean hunts(LegionLine line, HerdTactics.Spot place, double speed, long now) {
        LivingEntity strayed = line.focusFor(self, now);
        if (strayed == null || isRunning(strayed)
                || Math.hypot(strayed.getX() - place.x, strayed.getZ() - place.z) > line.profile().reserveLeashRadius() + soldier.reach()) {
            return false;
        }
        if (soldier.distanceToSqr(strayed) <= (soldier.reach() - 0.3) * (soldier.reach() - 0.3) && blow(strayed, now)) {
            body.hold(now);
        } else {
            self.approach(strayed, strayed.position(), soldier.reach() - 0.9, Math.max(1.15, speed), now);
        }
        return true;
    }

    /** Hand to hand a shield steps out this far to strike, a halberd not quite as far. Against horses nobody does. */
    static final double SHIELD_PRESSES = 1.8;
    static final double HALBERD_PRESSES = 1.2;

    /** Has just come to a line that others hold: it waits for its place, and does not run ahead of them. */
    final boolean awaitsPlace(LegionLine line, LivingEntity enemy, long now) {
        if (!line.isHeld()) {
            return false;
        }
        body.hold(now);
        blow(enemy, now);
        return true;
    }

    /** Up when there is something to stop, and out of the way of its own blade. */
    final void guard(double distance, boolean ordered, long now) {
        long age = soldier.beatAge(now);
        WeaponBeat beat = soldier.weaponBeat();
        boolean striking = (beat == WeaponBeat.GLADIUS_STAB || beat == WeaponBeat.LONGSWORD_SLASH) && !beat.isOver(age)
                && age >= beat.firstHit() - 2L && age <= beat.firstHit() + 6L;
        boolean needed = ordered || distance <= SHIELD_UP_WITHIN || self.menaceDistance(now) <= SHIELD_UP_WITHIN
                || soldier.getLastHurtByMob() != null && soldier.tickCount - soldier.getLastHurtByMobTimestamp() < SHOT_AT;
        boolean up = needed && !striking && !soldier.isShieldBeaten();
        if (soldier.isShieldRaised() != up) {
            soldier.setShieldRaised(up);
        }
    }

    final void lowerShield() {
        if (soldier.isShieldRaised()) {
            soldier.setShieldRaised(false);
        }
    }

    // ---- The lancer without a horse -------------------------------------------------------------------

    private static final class Sword extends LegionArms {
        /** On foot the lance is of no use, but nobody throws it away before it has to be. */
        private static final double DRAWS_WITHIN = 4.5;

        Sword(LegionConduct self) {
            super(self);
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            if (!soldier.isLanceSpent()) {
                if (distanceTo(at) <= DRAWS_WITHIN && self.isFree(now)) {
                    soldier.setLanceSpent(true);
                    soldier.startBeat(WeaponBeat.SWORD_DRAW, now);
                    self.sound(ModSounds.LEGION_SWORD_DRAW, 0.8f);
                }
            } else {
                blow(enemy, now);
            }
            self.approach(enemy, at, 1.9, Math.max(1.05, speed), now);
        }
    }

    // ---- The one with the banner ----------------------------------------------------------------------

    /** No weapon and no hand for one: it stands behind the others, where all of them can see it, and comes along. */
    private static final class Bearer extends LegionArms {
        private static final double BEHIND = 2.6;
        private static final double SHIES_AT = 5.0;
        private static final double WITH_THEM = 14.0;

        Bearer(LegionConduct self) {
            super(self);
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            if (self.line(level, now).middle(spot)) {
                if (self.goTo(spot.x, spot.z, enemy, Math.max(1.0, speed), now)) {
                    self.turnTo(self.yawTo(at.x, at.z), 10.0f); // nowhere is it safer than inside the ring
                }
                return;
            }
            if (distanceTo(at) < SHIES_AT && self.backOff(enemy, 3.0, 1.0, now)) {
                return;
            }
            double x = 0.0;
            double z = 0.0;
            int n = 0;
            for (int i = 0; i < self.companySize(); i++) {
                RetainerEntity mate = self.companion(i);
                if (mate != null && !mate.isPassenger() && mate.distanceToSqr(soldier) < WITH_THEM * WITH_THEM) {
                    x += mate.getX();
                    z += mate.getZ();
                    n++;
                }
            }
            double dx = n == 0 ? 0.0 : at.x - x / n;
            double dz = n == 0 ? 0.0 : at.z - z / n;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 0.5) {
                body.hold(now);
                self.turnTo(self.yawTo(at.x, at.z), 10.0f);
            } else if (self.goTo(x / n - dx / d * BEHIND, z / n - dz / d * BEHIND, enemy, Math.max(1.0, speed), now)) {
                self.turnTo(self.yawTo(at.x, at.z), 10.0f);
            }
        }
    }

    /** The same one after it has lost it. */
    private static final class Sidearm extends LegionArms {
        Sidearm(LegionConduct self) {
            super(self);
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            blow(enemy, now);
            self.approach(enemy, at, 1.9, Math.max(1.0, speed), now);
        }
    }

    // ---- Black: the wall ------------------------------------------------------------------------------

    private static final class Vanguard extends LegionArms {
        private static final double BRAWLS_WITHIN = 4.5;
        /** What a single push has to be so that friction ends it one step further. */
        private static final double PUSH = 0.454;
        private static final float TURNED = 30.0f;

        private long tapped = NEVER;
        private boolean stepped;
        private double stepX;
        private double stepZ;

        Vanguard(LegionConduct self) {
            super(self);
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            LegionLine line = self.line(level, now);
            double distance = distanceTo(at);
            long age = line.drillAge(now);
            boolean drills = age >= 0L && age < VolleyDrill.CLOSES_AT + 4L;
            line.reportShield(self, enemy, at, now);
            if (!line.isHeld() && line.bolts() == 0 && distance < BRAWLS_WITHIN && !drills) {
                stepped = false; // nobody left to hold a line with
                guard(distance, false, now);
                blow(enemy, now);
                self.approach(enemy, at, 1.8, Math.max(1.0, speed), now);
                return;
            }
            guard(distance, line.bolts() > 0 || line.hearsHooves(), now);
            if (drills) {
                drill(line, age, now);
                return;
            }
            stepped = false;
            if (!line.shieldPlace(soldier, spot)) {
                body.hold(now); // has just come, and nobody makes room for it yet
                blow(enemy, now);
                return;
            }
            double leash = LineStandoff.pressLeash(line.profile().frontPursuitLeash(), SHIELD_PRESSES, line.isPressing(now));
            LivingEntity near = before(line, spot, enemy, leash);
            boolean there = keepPlace(line, spot, near, leash, enemy, Math.max(1.0, speed), now);
            if (!(near != null && blow(near, now)) && there && distance > LineStandoff.NO_VOLLEY_WITHIN && line.isDrillDue(now) && self.isRested(now)) {
                line.knock(soldier, now);
                tap(now);
            }
        }

        private void tap(long now) {
            if (self.begin(WeaponBeat.SHIELD_TAP, null, now)) {
                tapped = now;
            }
        }

        /** Two knocks, half a pace apart, and back again when the last rank has shot. */
        private void drill(LegionLine line, long age, long now) {
            body.hold(now);
            if (age <= 2L && now - tapped > 4L) {
                tap(now);
            }
            if (!stepped && age >= VolleyDrill.OPENS_AT && age < VolleyDrill.FIRST_SHOT && soldier.onGround()) {
                stepped = true;
                line.openingStep(soldier, spot);
                stepX = spot.x;
                stepZ = spot.z;
                body.nudge(stepX * PUSH, 0.0, stepZ * PUSH);
                if (line.isKnocker(soldier)) {
                    self.sound(ModSounds.LEGION_SHIELD_OPEN, 1.0f);
                }
            } else if (stepped && age >= VolleyDrill.CLOSES_AT) {
                stepped = false;
                body.nudge(-stepX * PUSH, 0.0, -stepZ * PUSH);
            }
            float ahead = LegionConduct.yawOf(line.faceX(), line.faceZ());
            boolean right = -line.faceZ() * stepX + line.faceX() * stepZ > 0.0;
            self.turnTo(stepped ? ahead + (right ? TURNED : -TURNED) : ahead, 10.0f);
        }
    }

    // ---- Black: the crossbows behind it ---------------------------------------------------------------

    private static final class Volley extends LegionArms {
        private static final double HANDS_ON = 3.2;
        private static final double KNEELS_WITHIN = 0.9;
        private static final long RELOAD = 50L;
        private static final long CRANK_AFTER = 12L;
        /** So often it may find the way blocked before it looks for another place on its own. Behind a wall it never does. */
        private static final int PATIENCE = 2;
        private static final long ON_ITS_OWN = 60L;
        /** On its own time it shoots no farther than this, and looks so often for someone to shoot at. */
        private static final double AT_WILL = 26.0;
        private static final long LOOKS_AGAIN = 5L;
        private static final int LOOKS_AT_MOST = 4;
        /** From inside the ring it shoots outward, and not across it past everybody's back. */
        private static final double OUTWARD = Math.cos(Math.toRadians(100.0));
        /** Shields that are near but not in its line yet get so long to come. */
        private static final long WAITS_FOR_WALL = 100L;

        private long loadedAt;
        private long crankAt = NEVER;
        private int missed;
        private long unshieldedSince = NEVER;
        private long aloneUntil = NEVER;
        private long looksAt;
        private int blocked;
        private int lean;

        Volley(LegionConduct self) {
            super(self);
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            LegionLine line = self.line(level, now);
            double distance = distanceTo(at);
            boolean shooting = soldier.weaponBeat() == WeaponBeat.CROSSBOW_SHOT && !soldier.isBeatOver(now);
            if (shooting) {
                body.hold(now);
                line.reportBolt(self, false, enemy, at, now);
                return;
            }
            if (distance < HANDS_ON) {
                self.kneel(false);
                if (line.shields() > 0) {
                    // Whoever got through the wall is met where it stands: the others need it back in its place
                    line.reportBolt(self, false, enemy, at, now);
                    if (!blow(enemy, now) && line.boltPlace(soldier, spot)) {
                        keepPlace(line, spot, null, 0.0, enemy, 1.0, now);
                    }
                    return;
                }
                line.leave(soldier);
                if (!blow(enemy, now) && !(distance < 2.0 && self.backOff(enemy, 1.5, 1.0, now))) {
                    body.hold(now);
                }
                return;
            }
            if (now < aloneUntil && line.shields() == 0) {
                self.kneel(false);
                line.leave(soldier);
                self.approach(enemy, at, 7.0, speed, now);
                return;
            }
            if (!line.isVolleyDrill() && line.shields() > 0) {
                shootAtWill(level, line, enemy, at, speed, now);
                return;
            }
            boolean ready = false;
            if (line.boltPlace(soldier, spot)) {
                boolean settled = soldier.isCrouching() && Math.hypot(spot.x - soldier.getX(), spot.z - soldier.getZ()) <= KNEELS_WITHIN;
                boolean there = settled || self.goTo(spot.x, spot.z, enemy, speed, now);
                self.kneel(there);
                if (there) {
                    body.hold(now);
                    self.turnTo(self.yawTo(at.x, at.z), 12.0f);
                }
                ready = there && now >= loadedAt;
            }
            line.reportBolt(self, ready, enemy, at, now);
            if (!ready) {
                return;
            }
            if (line.shields() > 0 || !hasWallNearby()) {
                unshieldedSince = NEVER;
            } else if (unshieldedSince == NEVER) {
                unshieldedSince = now;
            }
            boolean waits = unshieldedSince != NEVER && now - unshieldedSince < WAITS_FOR_WALL;
            if (line.shields() == 0 && !waits && line.isDrillDue(now)) {
                line.knock(soldier, now); // nobody stands before them: they keep time themselves
            }
            long due = VolleyDrill.shotAt(line.rankOf(soldier)) - WeaponBeat.CROSSBOW_SHOT.firstHit();
            long age = line.drillAge(now);
            if (age >= due && age <= due + 1L && self.isRested(now)) {
                self.begin(WeaponBeat.CROSSBOW_SHOT, enemy, now);
            }
        }

        /** Without the knock of the shields: whoever has a bolt on the string and someone before it without a friend in between. */
        private void shootAtWill(ServerLevel level, LegionLine line, LivingEntity enemy, Vec3 at, double speed, long now) {
            self.kneel(false);
            boolean placed = line.boltPlace(soldier, lean, spot);
            double outX = line.faceX(spot);
            double outZ = line.faceZ(spot);
            if (!placed) {
                body.hold(now);
            } else if (self.goTo(spot.x, spot.z, enemy, Math.max(1.0, speed), now)) {
                self.turnTo(LegionConduct.yawOf(outX, outZ), 12.0f);
            }
            line.reportBolt(self, false, enemy, at, now);
            if (!placed || now < loadedAt || now < looksAt || !self.isRested(now)) {
                return;
            }
            looksAt = now + LOOKS_AGAIN;
            LivingEntity target = line.focusFor(self, now);
            boolean ring = line.isRing();
            if (target == null || !isClear(level, target, now)) {
                target = null;
                double past = 0.0;
                for (int looks = 0; looks < LOOKS_AT_MOST && target == null; looks++) {
                    LivingEntity next = null;
                    double nearest = AT_WILL * AT_WILL;
                    for (LivingEntity foe : line.foes()) {
                        double d = soldier.distanceToSqr(foe);
                        if (d > past && d < nearest && foe.isAlive()
                                && (!ring || (foe.getX() - soldier.getX()) * outX + (foe.getZ() - soldier.getZ()) * outZ >= OUTWARD * Math.sqrt(d))) {
                            nearest = d;
                            next = foe;
                        }
                    }
                    if (next == null) {
                        break;
                    }
                    past = nearest;
                    target = isClear(level, next, now) ? next : null;
                }
            }
            if (target == null) {
                if (++blocked > PATIENCE) {
                    blocked = 0;
                    lean = lean > 0 ? -lean : lean < 0 ? 0 : 1; // half a step aside, then to the other side, and back
                }
                return;
            }
            blocked = 0;
            self.turnTo(self.yawTo(target.getX(), target.getZ()), 180.0f);
            self.begin(WeaponBeat.CROSSBOW_SHOT, target, now);
        }

        private boolean isClear(ServerLevel level, LivingEntity target, long now) {
            return self.isFoe(target) && soldier.distanceToSqr(target) <= AT_WILL * AT_WILL && self.sees(target, now) && self.isLaneClear(level, target);
        }

        private boolean hasWallNearby() {
            for (int i = 0; i < self.companySize(); i++) {
                RetainerEntity mate = self.companion(i);
                if (mate != null && mate.legionClass() == LegionClass.OBSIDIAN_VANGUARD && mate.distanceToSqr(soldier) < 100.0) {
                    return true;
                }
            }
            return false;
        }

        @Override
        void loosed(boolean flew, long now) {
            if (flew) {
                missed = 0;
                loadedAt = now + RELOAD;
                crankAt = now + CRANK_AFTER;
            } else if (++missed >= PATIENCE) {
                missed = 0;
                aloneUntil = now + ON_ITS_OWN;
            }
        }

        @Override
        void tend(ServerLevel level, long now) {
            if (crankAt != NEVER && now >= crankAt) {
                crankAt = NEVER;
                self.sound(ModSounds.LEGION_CRANK, 0.7f);
            }
        }
    }

    // ---- Black: the halberd ---------------------------------------------------------------------------

    private static final class Halberd extends LegionArms {
        private static final double KEEPS = 3.0;
        private static final double TOO_NEAR = 2.2;
        private static final double HOOVES_WITHIN = 28.0;
        /** One that has set its halberd lets go when the horse is this much farther away than it was then. */
        private static final double TURNED_AWAY = 3.0;
        private static final double COMES_WITHIN = 3.5;
        /** Planted no sooner than so long before the horse arrives: nobody can turn while it stands. */
        private static final double ARRIVES_IN = 45.0;
        private static final long STANDS_FOR = 60L;
        private static final long STANDS_AT_MOST = 100L;
        private static final long LETS_GO = 20L;
        private static final long PAUSE = 15L;
        /** Hooves behind its back are noticed too late. */
        private static final float NOTICES = 70.0f;

        private LegionConduct comer;
        private long plantedAt = NEVER;
        private long releaseAt;
        private long againAt;
        private float fixedYaw;

        Halberd(LegionConduct self) {
            super(self);
        }

        private boolean isPlanted() {
            return plantedAt != NEVER;
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            if (isPlanted()) {
                body.hold(now);
                return;
            }
            LegionLine line = self.line(level, now);
            line.reportHalberd(self, enemy, at, now);
            double distance = distanceTo(at);
            boolean waits = distance > 2.5 && comer(level, line, HOOVES_WITHIN) != null;
            if (line.halberdPlace(soldier, spot)) {
                if (!waits && hunts(line, spot, speed, now)) {
                    return;
                }
                // Over and between the shields, from where it stands: nobody else can keep the horses off them
                double leash = waits ? 0.0 : LineStandoff.pressLeash(0.0, HALBERD_PRESSES, line.isPressing(now));
                LivingEntity near = waits ? null : before(line, spot, enemy, leash);
                keepPlace(line, spot, leash > 0.0 ? near : null, leash, enemy, Math.max(1.0, speed), now);
                if (near != null) {
                    blow(near, now);
                }
                return;
            }
            if (waits) {
                body.hold(now); // a thrust now, and the point would be somewhere else when the horse is here
                return;
            }
            if (awaitsPlace(line, enemy, now)) {
                return;
            }
            blow(enemy, now);
            if (distance >= TOO_NEAR || !self.isFree(now) || !self.backOff(enemy, 1.0, 0.9, now)) {
                self.approach(enemy, at, KEEPS, Math.max(1.0, speed), now);
            }
        }

        @Override
        void tend(ServerLevel level, long now) {
            if (!isPlanted()) {
                if (soldier.isBraceActive() && !soldier.isNoAi()) {
                    soldier.setBraceActive(false);
                }
                if (LegionField.of(level).chargers().isEmpty() || now < againAt || self.isStaggered(now) || soldier.isPassenger()) {
                    return;
                }
                LegionConduct next = calledFor(level, self.line(level, now), now);
                if (next == null) {
                    return;
                }
                self.dropBlow(now);
                if (!self.isFree(now)) {
                    return; // has just struck, and pays for it
                }
                comer = next;
                plantedAt = now;
                releaseAt = Long.MAX_VALUE;
                soldier.startBeat(WeaponBeat.HALBERD_BRACE, now);
            }
            long age = now - plantedAt;
            LegionLine line = self.line(level, now);
            WarhorseEntity steed = steedOf(comer);
            boolean gone = steed == null || !comer.isCharging() || !self.isFoe(comer.soldier)
                    || !line.profile().bracesAt(steed.distanceTo(soldier) - TURNED_AWAY);
            boolean comes = !gone && comesHere(line, steed);
            if (gone || now >= releaseAt || !comes && releaseAt == Long.MAX_VALUE || age > STANDS_AT_MOST || age > STANDS_FOR && steed.pace() < 0.05) {
                release(now);
                return;
            }
            body.hold(now);
            if (comes && line.halberdPlace(soldier, spot)) {
                line.keepHedge(comer, now);
            }
            if (age < CavalryCharge.BRACE_SET) {
                fixedYaw = yawToMeet(steed);
                self.turnTo(fixedYaw, 30.0f);
            } else {
                if (!soldier.isBraceActive()) {
                    soldier.setBraceActive(true);
                    self.sound(ModSounds.LEGION_BRACE, 1.0f);
                }
                self.turnTo(fixedYaw, 30.0f);
            }
            double yaw = Math.toRadians(fixedYaw);
            body.lookAt(soldier.getX() - Math.sin(yaw) * 6.0, soldier.getEyeY(), soldier.getZ() + Math.cos(yaw) * 6.0, 30.0f, 30.0f);
        }

        private static WarhorseEntity steedOf(LegionConduct rider) {
            return rider == null ? null : rider.soldier.steed();
        }

        /** The horse is not headed for everyone in the hedge: the point goes to where it will be within reach, not to where it is. */
        private float yawToMeet(WarhorseEntity steed) {
            double yaw = Math.toRadians(steed.getYRot());
            double fx = -Math.sin(yaw);
            double fz = Math.cos(yaw);
            double dx = soldier.getX() - steed.getX();
            double dz = soldier.getZ() - steed.getZ();
            double aside = fx * dz - fz * dx;
            double reach = soldier.reach();
            double before = Math.abs(aside) >= reach ? 0.0 : Math.sqrt(reach * reach - aside * aside);
            double way = Math.max(0.0, dx * fx + dz * fz - before);
            return self.yawTo(steed.getX() + fx * way, steed.getZ() + fz * way);
        }

        /** Hooves before it; in a ring those on the whole side from which they come. */
        private boolean notices(LegionLine line, WarhorseEntity steed) {
            return line.isRing() && line.halberdPlace(soldier, spot) ? line.isOnItsSide(spot, steed) : self.isTurnedTo(steed, NOTICES);
        }

        /** Against whom it goes down now: a horse it has seen itself, or one that somebody else of the hedge has. */
        private LegionConduct calledFor(ServerLevel level, LegionLine line, long now) {
            LegionConduct next = comer(level, line, line.profile().braceTriggerDistance());
            if (next != null && steedOf(next).distanceTo(soldier) <= ARRIVES_IN * steedOf(next).pace()) {
                return next;
            }
            next = line.halberdPlace(soldier, spot) ? line.hedgeAgainst(now) : null;
            return next != null && self.isFoe(next.soldier) && notices(line, steedOf(next)) && comesHere(line, steedOf(next)) ? next : null;
        }

        /** The nearest horse that is ridden at it or its line, or right past. */
        private LegionConduct comer(ServerLevel level, LegionLine line, double within) {
            LegionConduct best = null;
            double nearest = within * within;
            for (LegionConduct c : LegionField.of(level).chargers()) {
                WarhorseEntity steed = c.soldier.steed();
                double d = steed.distanceToSqr(soldier);
                if (d < nearest && steed.pace() > 0.05 && self.isFoe(c.soldier) && comesHere(line, steed) && notices(line, steed)) {
                    nearest = d;
                    best = c;
                }
            }
            return best;
        }

        /** In a hedge the whole line is meant: all of them go down for one horse, and stand until it is past them all. */
        private boolean comesHere(LegionLine line, WarhorseEntity steed) {
            double yaw = Math.toRadians(steed.getYRot());
            double fx = -Math.sin(yaw);
            double fz = Math.cos(yaw);
            double dx = soldier.getX() - steed.getX();
            double dz = soldier.getZ() - steed.getZ();
            return dx * fx + dz * fz > -0.5 && (Math.abs(fx * dz - fz * dx) < COMES_WITHIN
                    || line.halberdPlace(soldier, spot) && line.isRiddenAtLine(steed, COMES_WITHIN));
        }

        private void release(long now) {
            if (isPlanted()) {
                plantedAt = NEVER;
                comer = null;
                againAt = now + PAUSE;
            }
            soldier.setBraceActive(false);
        }

        @Override
        void receivedCharge(long now) {
            releaseAt = now + LETS_GO;
        }

        @Override
        void drop(long now) {
            release(now);
        }
    }

    // ---- Black: the cleaver ---------------------------------------------------------------------------

    /**
     * In a line it is the one who goes out: to whoever the wall and the points have stopped, one blow or two, and back.
     * What runs is left to the others.
     */
    private static final class Cleaver extends LegionArms {
        private static final double SNAPS_BACK = 1.25;

        Cleaver(LegionConduct self) {
            super(self);
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            LegionLine line = self.line(level, now);
            line.reportReserve(self, enemy, at, now);
            if (!soldier.isBeatOver(now)) {
                body.hold(now); // the weight of the blade keeps it where it is
                return;
            }
            if (line.reservePlace(soldier, spot)) {
                if (hunts(line, spot, speed, now)) {
                    return;
                }
                // The long leash is for the one who has strayed; for all the others it is as short as ever
                double leash = Math.min(line.profile().reserveLeashRadius(), FormationDoctrine.DEFAULT.profile().reserveLeashRadius());
                LivingEntity caught = caught(level, enemy, leash);
                if (caught != null && distanceTo(caught.position()) <= soldier.reach() - 0.1 && blow(caught, now)) {
                    body.hold(now);
                    return;
                }
                keepPlace(line, spot, caught, leash, enemy, Math.max(SNAPS_BACK, speed), now);
                return;
            }
            if (awaitsPlace(line, enemy, now)) {
                return;
            }
            if (distanceTo(at) <= soldier.reach() - 0.3 && blow(enemy, now)) {
                body.hold(now);
                return;
            }
            self.approach(enemy, at, soldier.reach() - 0.9, Math.max(1.0, speed), now);
        }

        /** The nearest to its place of those who stand, on foot or on a horse that was stopped, and within the leash. */
        private LivingEntity caught(ServerLevel level, LivingEntity enemy, double leash) {
            LivingEntity best = nearer(null, enemy, leash);
            for (int i = 0; i < self.strangerCount(); i++) {
                best = nearer(best, self.foeNearby(i), leash);
            }
            for (LegionConduct c : LegionField.of(level).chargers()) {
                if (c.soldier.chargeStage() == CavalryCharge.Stage.HALTED && self.isFoe(c.soldier)) {
                    best = nearer(best, c.soldier, leash);
                }
            }
            return best;
        }

        private LivingEntity nearer(LivingEntity best, LivingEntity other, double leash) {
            if (other == null || isRunning(other)) {
                return best;
            }
            double d = Math.hypot(other.getX() - spot.x, other.getZ() - spot.z);
            return Double.isNaN(FormationDoctrine.Profile.stepOut(d, soldier.reach() - SURELY, leash))
                    || best != null && d >= Math.hypot(best.getX() - spot.x, best.getZ() - spot.z) ? best : other;
        }
    }

    // ---- White: the shield over the wounded -----------------------------------------------------------

    private static final class Vigil extends LegionArms {
        private static final double WARDS_WITHIN = 14.0;
        private static final double BEFORE_THEM = 1.5;
        private static final double SIDE_BY_SIDE = 0.6;
        private static final long LOOKS_AGAIN = 10L;

        private RetainerEntity ward;
        private boolean shared;
        private long lookAt;

        Vigil(LegionConduct self) {
            super(self);
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            LegionLine line = self.line(level, now);
            double distance = distanceTo(at);
            guard(distance, line.hearsHooves(), now);
            if (now >= lookAt) {
                lookAt = now + LOOKS_AGAIN;
                findWard(now);
            }
            boolean wards = ward != null && ward.isAlive();
            if (wards) {
                line.leave(soldier);
            } else {
                line.reportShield(self, enemy, at, now);
                if (line.isHeld() && line.shieldPlace(soldier, spot)) {
                    double leash = LineStandoff.pressLeash(line.profile().frontPursuitLeash(), SHIELD_PRESSES, line.isPressing(now));
                    LivingEntity near = before(line, spot, enemy, leash);
                    keepPlace(line, spot, near, leash, enemy, Math.max(1.0, speed), now);
                    if (near != null) {
                        blow(near, now);
                    }
                    return;
                }
            }
            blow(enemy, now);
            if (!wards) {
                self.approach(enemy, at, 1.9, Math.max(1.0, speed), now);
                return;
            }
            double dx = at.x - ward.getX();
            double dz = at.z - ward.getZ();
            double d = Math.max(1e-3, Math.sqrt(dx * dx + dz * dz));
            dx /= d;
            dz /= d;
            double before = Math.min(BEFORE_THEM, d * 0.5);
            double beside = 0.0;
            if (shared) {
                double side = -dz * (soldier.getX() - ward.getX()) + dx * (soldier.getZ() - ward.getZ());
                beside = side >= 0.0 ? SIDE_BY_SIDE : -SIDE_BY_SIDE;
            }
            self.goTo(ward.getX() + dx * before - dz * beside, ward.getZ() + dz * before + dx * beside, enemy, Math.max(1.15, speed), now);
        }

        /** Whoever needs it most: hurt badly, or out of heart. */
        private void findWard(long now) {
            ward = null;
            shared = false;
            double least = 0.5;
            for (int i = 0; i < self.companySize(); i++) {
                RetainerEntity mate = self.companion(i);
                if (mate == null || mate.isPassenger() || mate.distanceToSqr(soldier) > WARDS_WITHIN * WARDS_WITHIN) {
                    continue;
                }
                double left = mate.getHealth() / mate.getMaxHealth();
                double need = SocietyDirector.life(mate).squad().isSteady(now) ? left : Math.min(left, 0.49);
                if (need < least) {
                    least = need;
                    ward = mate;
                }
            }
            for (int i = 0; ward != null && i < self.companySize(); i++) {
                RetainerEntity mate = self.companion(i);
                shared |= mate != null && mate != ward && mate.legionClass() == soldier.legionClass() && mate.distanceToSqr(ward) < 25.0;
            }
        }
    }

    // ---- White: the bow and the bell ------------------------------------------------------------------

    private static final class Archer extends LegionArms {
        private static final double AT_ARMS = 3.0;
        private static final double NEAREST = 10.0;
        private static final double FARTHEST = 16.0;
        private static final double IN_RANGE = 22.0;
        private static final long PAUSE = 45L;
        private static final long STEPS_ASIDE = 25L;
        private static final long BELL_PAUSE = 100L;

        private long shootAt;
        private long asideUntil = NEVER;
        private int side = 1;
        private long bellAt;

        Archer(LegionConduct self) {
            super(self);
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            LegionLine line = self.line(level, now);
            line.reportBolt(self, false, enemy, at, now);
            double distance = distanceTo(at);
            if (!soldier.isBeatOver(now)) {
                body.hold(now);
                return;
            }
            if (distance < AT_ARMS && blow(enemy, now)) {
                return;
            }
            LivingEntity target = coverFor(enemy);
            double range = soldier.distanceTo(target);
            if (now >= shootAt && now >= asideUntil && range > AT_ARMS && range <= IN_RANGE && self.isRested(now) && self.sees(target, now)) {
                if (self.isLaneClear(level, target)) {
                    shootAt = now + PAUSE;
                    self.turnTo(self.yawTo(target.getX(), target.getZ()), 180.0f);
                    self.begin(WeaponBeat.BOW_SHOT, target, now);
                    body.hold(now);
                    return;
                }
                asideUntil = now + STEPS_ASIDE;
                side = -side;
            }
            if (now < asideUntil && ServerTickBudgets.tryConsumeFloorChecks(2)) {
                double dx = (at.x - soldier.getX()) / Math.max(0.1, distance);
                double dz = (at.z - soldier.getZ()) / Math.max(0.1, distance);
                if (body.sidle(soldier.getX() - dz * 2.0 * side, soldier.getZ() + dx * 2.0 * side, enemy, 1.0, now) != MindActionResult.BLOCKED) {
                    return;
                }
                side = -side;
            }
            if (line.shields() > 0 && line.boltPlace(soldier, spot)) {
                keepPlace(line, spot, null, 0.0, enemy, Math.max(1.0, speed), now); // behind the shields is far enough away
                return;
            }
            if (distance < NEAREST - 1.0 && self.backOff(enemy, 2.0, 1.0, now)) {
                return;
            }
            self.approach(enemy, at, FARTHEST - 1.0, speed, now);
        }

        /** Rather the one who is after a wounded friend than the one it was after itself. */
        private LivingEntity coverFor(LivingEntity enemy) {
            for (int i = 0; i < self.companySize(); i++) {
                RetainerEntity mate = self.companion(i);
                if (mate == null || mate.getHealth() >= mate.getMaxHealth() * 0.5f) {
                    continue;
                }
                LivingEntity after = mate.getLastHurtByMob();
                if (after != null && after != enemy && self.isFoe(after) && after.distanceToSqr(mate) < enemy.distanceToSqr(mate)
                        && after.distanceToSqr(soldier) <= IN_RANGE * IN_RANGE) {
                    return after;
                }
            }
            return enemy;
        }

        /** The bell tells those who run where the others are. */
        @Override
        void tend(ServerLevel level, long now) {
            if (now < bellAt) {
                return;
            }
            boolean routed = SocietyDirector.heart(soldier).allegiance.stance == MoraleStance.ROUTED;
            for (int i = 0; !routed && i < self.companySize(); i++) {
                RetainerEntity mate = self.companion(i);
                routed = mate != null && SocietyDirector.heart(mate).allegiance.stance == MoraleStance.ROUTED;
            }
            bellAt = now + (routed ? BELL_PAUSE : 10L);
            if (routed) {
                self.sound(ModSounds.LEGION_BELL, 1.5f);
            }
        }
    }
}
