package com.fluctlight.mc.society;

import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.GazeEase;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.core.social.SchoolTactics;
import com.fluctlight.mc.core.social.SwarmDefense;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;

/** Those who guard the monument under one command, and the one in the deep whom nobody commands. */
public final class MonumentAndDeepConduct {
    private MonumentAndDeepConduct() {
    }

    static MonsterConduct of(Mob mob) {
        if (mob instanceof Warden warden) {
            return new Dread(warden);
        }
        return mob instanceof Guardian guardian && mob.getType().is(Ecology.WATER_GUARDIANS) ? new Garrison(guardian) : null;
    }

    // ---- The monument ---------------------------------------------------------------------------------

    /**
     * An elder guardian and those around it. It points out the intruder, they take their places on every side, and one
     * after the other opens its eye. Vanilla does the rest: this only keeps the attack waiting until they are there.
     */
    public static final class Garrison extends WildConduct {
        private static final double POST = 24.0;
        private static final long SETTLES = 50L;
        /** Once in place, they stay in place for a few shots. */
        private static final long SETTLE_PAUSE = 240L;
        private static final double IN_PLACE = 2.2;
        private static final long AVENGES = 600L;
        private static final double AVENGES_WITHIN = 32.0;
        private static final long ROUTS = 100L;
        private static final double ROUT_SPEED = 0.30;
        private static final double[] ROOM = {1.0, 0.75, 0.55};

        private final Guardian guardian;
        private final boolean elder;
        private final SchoolTactics.Vec place = new SchoolTactics.Vec();
        private final SchoolTactics.Vec off = new SchoolTactics.Vec();
        private Mob commander;
        private LivingEntity engaged;
        private long engagedAt;
        private long nextSettleAt = Long.MIN_VALUE / 2;
        private boolean settling;

        private LivingEntity nemesis;
        private long avengesUntil;
        private long routedUntil;

        Garrison(Guardian guardian) {
            super(guardian);
            this.guardian = guardian;
            elder = guardian instanceof ElderGuardian;
        }

        @Override
        protected boolean isWarlike() {
            return true;
        }

        @Override
        protected boolean isSwimmer() {
            return true;
        }

        @Override
        protected boolean isWeightless() {
            return mob.isInWater();
        }

        @Override
        protected boolean isMate(Mob other) {
            return other instanceof Guardian;
        }

        @Override
        protected double earshot() {
            return POST;
        }

        @Override
        protected double reach() {
            return POST;
        }

        // ---- Under one command ------------------------------------------------------------------------

        @Override
        protected void beginNotice() {
            super.beginNotice();
            commander = null;
        }

        @Override
        protected void notice(LivingEntity other) {
            super.notice(other);
            if (commander == null && other instanceof ElderGuardian boss) {
                commander = boss;
            }
        }

        @Override
        protected void endNotice(long now) {
            if (!(mob.level() instanceof ServerLevel level)) {
                return;
            }
            SocietyDirector director = SocietyDirector.of(level);
            FluctlightState s = SocietyDirector.heart(mob);
            Allegiance a = s.allegiance;
            boolean serves = a.belongs() && a.kind == CollectiveKind.GARRISON;
            if (elder) {
                if (serves) {
                    director.keep(mob, s, true, now);
                } else {
                    director.found(mob, s, CollectiveKind.GARRISON, now);
                }
            } else if (commander == null || !director.enlist(mob, s, commander, SwarmDefense.FEALTY, now)) {
                if (serves) {
                    director.keep(mob, s, false, now);
                }
            }
        }

        // ---- Someone is here --------------------------------------------------------------------------

        @Override
        protected LivingEntity chooses(LivingEntity wanted, long now) {
            return now < routedUntil || wanted instanceof Guardian ? null : wanted;
        }

        @Override
        protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
            if (guardian.getTarget() == null && now >= routedUntil && cause.isAlive() && guardian.canAttack(cause)) {
                SocietyDirector.of(level).glance(mob, cause, now + 10L, () -> {
                    if (guardian.getTarget() == null && guardian.canAttack(cause)) {
                        body.join(cause);
                    }
                });
            }
        }

        /** Holds back the attack while it takes its place, never one that has begun. */
        @Override
        protected boolean claimsBody(ServerLevel level, long now) {
            settling = false;
            LivingEntity target = guardian.getTarget();
            if (now < routedUntil) {
                return true;
            }
            if (target == null || !target.isAlive()) {
                return false; // between two shots it has none, by vanilla's own rule
            }
            Muster all = muster(level, Muster.Kind.GARRISON, target, now);
            if (target != engaged || now >= nextSettleAt) {
                engaged = target;
                engagedAt = now;
                nextSettleAt = now + SETTLE_PAUSE;
                if (elder) {
                    startle(level, target, 1, now); // it points them out
                }
            }
            if (guardian.hasActiveAttackTarget() || all.size() < 2 || now >= engagedAt + SETTLES || now < avengesUntil) {
                return false;
            }
            if (!findPlace(level, target, all)) {
                return false;
            }
            boolean there = mob.distanceToSqr(place.x, place.y, place.z) <= IN_PLACE * IN_PLACE;
            settling = !there;
            return !there || now < engagedAt + SwarmDefense.volley(all.placeOf(mob));
        }

        private boolean findPlace(ServerLevel level, LivingEntity target, Muster all) {
            double bearing = all.slotOf(mob, bearingFrom(target));
            for (double room : ROOM) {
                SwarmDefense.crossfire(target.getX(), target.getY(), target.getZ(), bearing, all.placeOf(mob), room, place);
                BlockPos at = BlockPos.containing(place.x, place.y, place.z);
                if (level.isLoaded(at) && level.getFluidState(at).is(FluidTags.WATER) && level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                    return true;
                }
            }
            return false;
        }

        @Override
        protected void live(ServerLevel level, long now) {
            if (now < routedUntil) {
                body.spare(guardian.getTarget());
                mob.getNavigation().stop();
                push(level, off, ROUT_SPEED, now);
                return;
            }
            Allegiance a = SocietyDirector.heart(mob).allegiance;
            if (a.stance == MoraleStance.ROUTED) {
                regroup(level, now);
            }
            if (nemesis != null) {
                avenge(now);
            }
            if (settling && engaged != null && body.walkTo(place.x, place.y, place.z, 1.2, 1.2, PathLane.COMPANION, now) == MindActionResult.BLOCKED) {
                engagedAt = now - SETTLES; // no way there: then from here
                settling = false;
            }
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            if (settling && engaged != null) {
                body.gaze(engaged.getX(), engaged.getEyeY(), engaged.getZ(), GazeEase.Urgency.CALL);
            }
        }

        // ---- The elder is dead ------------------------------------------------------------------------

        @Override
        protected void sawFall(ServerLevel level, LivingEntity dead, LivingEntity killer, boolean commander, long now) {
            if (!commander) {
                return;
            }
            FluctlightState s = SocietyDirector.heart(mob);
            MoraleStance stance = SwarmDefense.onCommanderLost(s);
            s.allegiance.stance = stance;
            if (stance == MoraleStance.AVENGING && killer != null && killer.isAlive()) {
                nemesis = killer;
                avengesUntil = now + AVENGES;
                SocietyDirector.remember(level, s, FactType.SWORE_VENGEANCE, killer.getName().getString());
                SocialVoice.GARRISON_VENGEANCE.utter(mob);
                if (guardian.getTarget() != killer && !guardian.hasActiveAttackTarget()) {
                    body.spare(guardian.getTarget());
                }
                return;
            }
            s.allegiance.stance = MoraleStance.ROUTED;
            routedUntil = now + ROUTS + Math.floorMod(seed, 80L);
            LivingEntity from = killer != null ? killer : dead;
            awayFrom(from.getX(), from.getY(), from.getZ(), now);
            off.set(way.x, way.y, way.z);
            alarmed(0.7f);
            body.spare(guardian.getTarget());
        }

        private void avenge(long now) {
            if (now >= avengesUntil || !nemesis.isAlive() || nemesis.level() != mob.level() || !guardian.canAttack(nemesis)) {
                nemesis = null;
                avengesUntil = 0L;
                SocietyDirector.heart(mob).allegiance.stance = MoraleStance.HOLDING;
                return;
            }
            if (guardian.getTarget() == null && mob.distanceToSqr(nemesis) <= AVENGES_WITHIN * AVENGES_WITHIN) {
                body.join(nemesis); // vanilla lets go after every shot; this one does not
            }
        }

        private void regroup(ServerLevel level, long now) {
            FluctlightState s = SocietyDirector.heart(mob);
            s.allegiance.stance = MoraleStance.HOLDING;
            SocietyDirector.remember(level, s, FactType.RALLIED, "");
            SocialVoice.GARRISON_RALLY.utter(mob);
            for (int i = 0; i < companySize; i++) {
                if (company[i].isAlive()) {
                    body.walkTo(company[i], 1.0, 3.0, PathLane.AMBIENT, now);
                    return;
                }
            }
        }

        @Override
        public boolean isSteering(long now) {
            return now < routedUntil || settling;
        }

        public boolean isAvenging(long now) {
            return nemesis != null && now < avengesUntil;
        }

        public boolean isRouted(long now) {
            return now < routedUntil;
        }
    }

    // ---- The deep -------------------------------------------------------------------------------------

    /**
     * Not one memory of a warden's Brain is touched here, and nothing of what it does. Its head is a moment ahead of
     * it, turned to whoever it is angriest at; and everyone around it feels that it is there.
     */
    public static final class Dread extends WildConduct {
        private final Warden warden;

        Dread(Warden warden) {
            super(warden);
            this.warden = warden;
        }

        @Override
        protected double earshot() {
            return SwarmDefense.DREAD;
        }

        @Override
        protected double reach() {
            return SwarmDefense.DREAD;
        }

        @Override
        protected boolean isWeightless() {
            return false;
        }

        @Override
        protected void notice(LivingEntity other) {
            if (other instanceof Mob m) {
                SocietyDirector.life(m).dread().feel(warden, mob.level().getGameTime());
            }
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            Pose pose = warden.getPose();
            if (pose == Pose.DIGGING || pose == Pose.EMERGING || pose == Pose.ROARING || pose == Pose.SNIFFING) {
                return;
            }
            warden.getEntityAngryAt().filter(LivingEntity::isAlive).ifPresent(who -> {
                Vec3 pace = who.getKnownMovement();
                body.gaze(who.getX() + pace.x * GazeEase.LEAD, who.getEyeY(), who.getZ() + pace.z * GazeEase.LEAD, GazeEase.Urgency.CRISIS);
            });
        }
    }
}
