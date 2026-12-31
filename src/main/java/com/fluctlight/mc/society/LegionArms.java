package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.LegionClass;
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
        private static final double NO_DRILL_WITHIN = 3.5;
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
            if (line.bolts() == 0 && distance < BRAWLS_WITHIN && !drills) {
                line.leave(soldier);
                stepped = false;
                guard(distance, false, now);
                blow(enemy, now);
                self.approach(enemy, at, 1.8, Math.max(1.0, speed), now);
                return;
            }
            line.reportShield(soldier, at.x, at.z, now);
            guard(distance, line.bolts() > 0, now);
            if (drills) {
                drill(line, age, now);
                return;
            }
            stepped = false;
            boolean there = line.shieldPlace(soldier, spot) && self.goTo(spot.x, spot.z, enemy, Math.max(1.0, speed), now);
            if (there) {
                self.turnTo(LegionConduct.yawOf(line.faceX(), line.faceZ()), 12.0f);
            }
            if (!blow(enemy, now) && there && distance > NO_DRILL_WITHIN && line.isDrillDue(now) && self.isRested(now)) {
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
        /** So often it may find the way blocked before it looks for another place on its own. */
        private static final int PATIENCE = 2;
        private static final long ON_ITS_OWN = 60L;
        /** Shields that are near but not in its line yet get so long to come. */
        private static final long WAITS_FOR_WALL = 100L;

        private long loadedAt;
        private long crankAt = NEVER;
        private int missed;
        private long unshieldedSince = NEVER;
        private long aloneUntil = NEVER;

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
                line.reportBolt(soldier, false, at.x, at.z, now);
                return;
            }
            if (distance < HANDS_ON) {
                self.kneel(false);
                line.leave(soldier);
                if (!blow(enemy, now) && !(distance < 2.0 && self.backOff(enemy, 1.5, 1.0, now))) {
                    body.hold(now);
                }
                return;
            }
            if (now < aloneUntil) {
                self.kneel(false);
                line.leave(soldier);
                self.approach(enemy, at, 7.0, speed, now);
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
            line.reportBolt(soldier, ready, at.x, at.z, now);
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
            double distance = distanceTo(at);
            boolean waits = distance > 2.5 && comer(level, HOOVES_WITHIN) != null;
            if (waits) {
                body.hold(now); // a thrust now, and the point would be somewhere else when the horse is here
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
                LegionConduct next = now < againAt || self.isStaggered(now) || soldier.isPassenger() ? null : comer(level, CavalryCharge.BRACE_RANGE);
                if (next == null || steedOf(next).distanceTo(soldier) > ARRIVES_IN * steedOf(next).pace()) {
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
            WarhorseEntity steed = steedOf(comer);
            boolean gone = steed == null || !comer.isCharging() || !self.isFoe(comer.soldier) || steed.distanceTo(soldier) > CavalryCharge.BRACE_RANGE + 3.0;
            boolean comes = !gone && comesHere(steed);
            if (gone || now >= releaseAt || !comes && releaseAt == Long.MAX_VALUE || age > STANDS_AT_MOST || age > STANDS_FOR && steed.pace() < 0.05) {
                release(now);
                return;
            }
            body.hold(now);
            if (age < CavalryCharge.BRACE_SET) {
                fixedYaw = self.yawTo(steed.getX(), steed.getZ());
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

        /** The nearest horse that is ridden at it or right past it. */
        private LegionConduct comer(ServerLevel level, double within) {
            LegionConduct best = null;
            double nearest = within * within;
            for (LegionConduct c : LegionField.of(level).chargers()) {
                WarhorseEntity steed = c.soldier.steed();
                double d = steed.distanceToSqr(soldier);
                if (d < nearest && steed.pace() > 0.05 && self.isFoe(c.soldier) && comesHere(steed) && self.isTurnedTo(steed, NOTICES)) {
                    nearest = d;
                    best = c;
                }
            }
            return best;
        }

        private boolean comesHere(WarhorseEntity steed) {
            double yaw = Math.toRadians(steed.getYRot());
            double fx = -Math.sin(yaw);
            double fz = Math.cos(yaw);
            double dx = soldier.getX() - steed.getX();
            double dz = soldier.getZ() - steed.getZ();
            return dx * fx + dz * fz > -0.5 && Math.abs(fx * dz - fz * dx) < COMES_WITHIN;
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

    private static final class Cleaver extends LegionArms {
        Cleaver(LegionConduct self) {
            super(self);
        }

        @Override
        void fight(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, long now) {
            if (!soldier.isBeatOver(now) || distanceTo(at) <= soldier.reach() - 0.3 && blow(enemy, now)) {
                body.hold(now); // the weight of the blade keeps it where it is
                return;
            }
            self.approach(enemy, at, soldier.reach() - 0.9, Math.max(1.0, speed), now);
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
            double distance = distanceTo(at);
            guard(distance, false, now);
            blow(enemy, now);
            if (now >= lookAt) {
                lookAt = now + LOOKS_AGAIN;
                findWard(now);
            }
            if (ward == null || !ward.isAlive()) {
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
