package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.TierZeroGestureHooks;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.mind.GazeEase;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.social.SchoolTactics;
import com.fluctlight.mc.core.social.SwarmDefense;
import com.fluctlight.mc.mixin.PhantomAccessor;
import com.fluctlight.mc.mixin.PhantomStrategyAccessor;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.allay.AllayAi;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.Vec3;

/** Those who fly: the hive, the lookout, the roost, the companion and the pack in the night sky. */
public final class SkyConduct {
    private static final float FRIEND = 0.30f;

    private SkyConduct() {
    }

    static MonsterConduct of(Mob mob) {
        if (!mob.getType().is(Ecology.SKY_FLIERS)) {
            return null;
        }
        return switch (mob) {
            case Bee bee -> new Hive(bee);
            case Parrot parrot -> new Lookout(parrot);
            case Bat bat -> new Roost(bat);
            case Allay allay -> new Companion(allay);
            case Phantom phantom -> new Wing(phantom);
            default -> null;
        };
    }

    // ---- Bees -----------------------------------------------------------------------------------------

    /**
     * Whoever hurts a bee has the hive against them, one bee after the other, and nobody else ever has. Vanilla tells
     * all of them in the same tick; here each one takes notice when word of it has reached it.
     */
    public static final class Hive extends WildConduct {
        private static final long STARES = 12L;
        private static final int AT_ONCE = 5;

        private final Bee bee;
        private LivingEntity culprit;
        private long staresUntil;

        Hive(Bee bee) {
            super(bee);
            this.bee = bee;
        }

        @Override
        protected double earshot() {
            return SwarmDefense.HIVE;
        }

        @Override
        protected int delay(long occasion, double distance) {
            return SwarmDefense.riseDelay(seed, occasion, distance);
        }

        @Override
        void hurt(ServerLevel level, LivingEntity attacker, long now) {
            if (!(attacker instanceof Bee) && startle(level, attacker, 1, now)) {
                SocialVoice.HIVE_ALARM.utter(mob);
            }
        }

        @Override
        protected LivingEntity chooses(LivingEntity wanted, long now) {
            boolean itself = wanted == bee.getLastHurtByMob() || wanted.getUUID().equals(bee.getPersistentAngerTarget());
            return !itself && (isBracedFor(wanted, now) || isHearsay(wanted) || !SwarmDefense.rises(lambda(wanted), bee.hasStung()))
                    ? null : wanted;
        }

        /** Vanilla would have bees far beyond earshot rise at once, before those next to the one that was hurt. */
        private boolean isHearsay(LivingEntity wanted) {
            return wanted.getLastHurtMob() instanceof Bee victim && wanted.tickCount - wanted.getLastHurtMobTimestamp() <= AT_ONCE
                    && victim.distanceToSqr(bee) > SwarmDefense.HIVE * SwarmDefense.HIVE;
        }

        @Override
        protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
            culprit = cause;
            staresUntil = now + STARES;
            if (cause.isAlive() && bee.getTarget() == null && !bee.isBaby() && bee.canAttack(cause)
                    && SwarmDefense.rises(lambda(cause), bee.hasStung())) {
                alarmed(0.4f);
                body.join(cause);
            }
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            if (culprit != null && now < staresUntil && culprit.isAlive()) {
                body.gaze(culprit.getX(), culprit.getEyeY(), culprit.getZ(), GazeEase.Urgency.CRISIS);
            } else {
                culprit = null;
            }
        }
    }

    // ---- Parrots --------------------------------------------------------------------------------------

    /** Sees everything first, and says so. Would rather sit near someone it likes. */
    public static final class Lookout extends WildConduct {
        private static final double SIGHT = 12.0;
        private static final long STARES = 40L;
        private static final long SAID_SO = 120L;
        private static final double CLOSE = 4.0;
        private static final long VISIT = 60L;
        private static final long VISIT_PAUSE = 80L;

        private final Parrot parrot;
        private Mob monster;
        private Mob nearest;
        private double nearestAt;
        private LivingEntity dear;
        private float dearest;
        private LivingEntity stare;
        private long staresUntil;
        private long quietUntil;
        private long visitUntil;
        private long nextVisitAt;
        private int warnings;

        Lookout(Parrot parrot) {
            super(parrot);
            this.parrot = parrot;
        }

        @Override
        protected double earshot() {
            return SIGHT;
        }

        @Override
        protected void beginNotice() {
            super.beginNotice();
            nearest = null;
            nearestAt = SIGHT * SIGHT;
            dear = null;
            dearest = 0.35f;
        }

        @Override
        protected void notice(LivingEntity other) {
            super.notice(other);
            double d = other.distanceToSqr(mob);
            float l = lambda(other);
            if (other instanceof Mob m && other instanceof Enemy && d <= nearestAt && l < FRIEND) {
                nearest = m;
                nearestAt = d;
            } else if (l >= dearest && !other.isSpectator()) {
                dear = other;
                dearest = l;
            }
        }

        @Override
        protected void endNotice(long now) {
            Mob seen = nearest;
            if (seen == null || seen == monster && now < quietUntil || !(mob.level() instanceof ServerLevel level)) {
                return;
            }
            SocietyDirector.of(level).glance(mob, seen, now + 8L, () -> warn(level, seen, level.getGameTime()));
        }

        private void warn(ServerLevel level, Mob seen, long now) {
            if (seen == monster && now < quietUntil) {
                return;
            }
            monster = seen;
            quietUntil = now + SAID_SO;
            warnings++;
            SocialVoice.PARROT_WARNING.utter(mob);
            startle(level, seen, 1, now);
            stareAt(seen, now);
            for (LivingEntity e : SocietyDirector.of(level).around(mob, SIGHT)) {
                if (e instanceof Mob friend && !(e instanceof Enemy) && Math.max(lambda(e), lambda(SocietyDirector.heart(friend), mob)) >= FRIEND) {
                    Cortex.of(friend).hearken(seen.getX(), seen.getEyeY(), seen.getZ(), false, true, now);
                }
            }
        }

        private void stareAt(LivingEntity who, long now) {
            stare = who;
            staresUntil = now + STARES;
            alarmed(0.35f);
        }

        @Override
        protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
            stareAt(cause, now);
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            if (stare == null) {
                return;
            }
            if (now >= staresUntil || !stare.isAlive()) {
                stare = null;
                return;
            }
            if (!parrot.isInSittingPose()) {
                mob.getNavigation().stop();
            }
            Vec3 pace = stare.getDeltaMovement();
            face(stare.getX() + pace.x * GazeEase.LEAD, stare.getEyeY(), stare.getZ() + pace.z * GazeEase.LEAD, GazeEase.Urgency.CRISIS);
        }

        private boolean isVisiting(long now) {
            return now < visitUntil && dear != null && dear.isAlive() && mob.distanceToSqr(dear) > CLOSE * CLOSE;
        }

        @Override
        protected boolean claimsBody(ServerLevel level, long now) {
            if (stare != null || parrot.isInSittingPose()) {
                return stare != null; // stays where it is and looks
            }
            if (now >= nextVisitAt && dear != null && dear.isAlive() && mob.distanceToSqr(dear) > CLOSE * CLOSE
                    && ServerTickBudgets.tryConsumePathfind(mob, PathLane.AMBIENT)) {
                nextVisitAt = now + VISIT + VISIT_PAUSE;
                if (mob.getNavigation().moveTo(dear.getX(), dear.getY() + 1.0, dear.getZ(), 1.0)) {
                    visitUntil = now + VISIT;
                }
            }
            return isVisiting(now);
        }

        /** How many warnings it has given, for tests and tools. */
        public int warnings() {
            return warnings;
        }

        /** Whom it stares at, or null. */
        public LivingEntity staresAt() {
            return stare;
        }
    }

    // ---- Bats -----------------------------------------------------------------------------------------

    /** Hangs there until someone draws a blade, runs up or hurts one of them; then the whole roost is in the air. */
    public static final class Roost extends WildConduct {
        private static final double WARY = 7.0;
        private static final long FLUTTERS = 30L;
        private static final double SPEED = 0.42;
        /** Faster than anyone walks, and slower than anyone runs. */
        private static final double RUSH = 0.24;
        private static final long SAMPLE = 5L;

        private final Bat bat;
        private LivingEntity stranger;
        private LivingEntity closest;
        private double closestAt;
        private double strangerAt;
        private long sampledAt;
        private long fliesUntil;
        private final SchoolTactics.Vec off = new SchoolTactics.Vec();

        Roost(Bat bat) {
            super(bat);
            this.bat = bat;
        }

        @Override
        protected double earshot() {
            return 10.0;
        }

        @Override
        protected void beginNotice() {
            super.beginNotice();
            closest = null;
            closestAt = 2.0 * WARY * 2.0 * WARY;
        }

        @Override
        protected void notice(LivingEntity other) {
            super.notice(other);
            double d = other.distanceToSqr(mob);
            if (d < closestAt && !(other instanceof Bat) && !other.isSpectator() && lambda(other) < FRIEND) {
                closest = other;
                closestAt = d;
            }
        }

        @Override
        void hurt(ServerLevel level, LivingEntity attacker, long now) {
            startle(level, attacker, 1, now);
        }

        @Override
        protected void live(ServerLevel level, long now) {
            if (now >= fliesUntil) {
                listen(level, now);
            }
            if (now < fliesUntil) {
                bat.setResting(false);
                push(level, off, SPEED, now);
            }
        }

        private void listen(ServerLevel level, long now) {
            LivingEntity drawn = TierZeroGestureHooks.whoDrew(level, mob, WARY, now);
            if (drawn != null && lambda(drawn) < FRIEND && ServerTickBudgets.hasLineOfSightBudgeted(mob, drawn, false) == Sight.VISIBLE) {
                startle(level, drawn, 1, now);
                return;
            }
            if (closest == null || !closest.isAlive()) {
                stranger = null;
                return;
            }
            double d = mob.distanceTo(closest);
            if (closest != stranger) {
                stranger = closest;
                strangerAt = d;
                sampledAt = now;
            } else if (now - sampledAt >= SAMPLE) {
                // While it flies about by itself, it is not the other one that comes closer
                boolean rushed = d <= WARY && (strangerAt - d) / (now - sampledAt) > RUSH
                        && (bat.isResting() || closest.getDeltaMovement().horizontalDistance() > 0.1);
                strangerAt = d;
                sampledAt = now;
                if (rushed && ServerTickBudgets.hasLineOfSightBudgeted(mob, closest, false) == Sight.VISIBLE) {
                    startle(level, closest, 1, now);
                }
            }
        }

        @Override
        protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
            if (bat.isResting()) {
                bat.setResting(false);
                level.levelEvent(null, 1025, bat.blockPosition(), 0);
            }
            fliesUntil = now + FLUTTERS;
            awayFrom(x, y, z, occasion);
            off.set(way.x, way.y, way.z);
            alarmed(0.5f);
        }

        @Override
        public boolean isSteering(long now) {
            return now < fliesUntil;
        }
    }

    // ---- Allays ---------------------------------------------------------------------------------------

    /**
     * Loves whoever gave it something, and soon. When one it loves is hurt and it has nothing to carry, it stays above
     * them and sings.
     */
    public static final class Companion extends WildConduct {
        private static final double NEAR = 16.0;
        private static final float DEVOTED = 0.75f;
        private static final float WOUNDED = 0.8f;
        private static final long SONG = 25L;
        private static final long STAYS = 20L;

        private final Allay allay;
        private LivingEntity hurting;
        private float worst;
        private long comfortsUntil;
        private long nextSongAt;
        private int songs;

        Companion(Allay allay) {
            super(allay);
            this.allay = allay;
        }

        @Override
        protected double earshot() {
            return NEAR;
        }

        @Override
        protected void beginNotice() {
            super.beginNotice();
            hurting = null;
            worst = WOUNDED;
        }

        @Override
        protected void notice(LivingEntity other) {
            super.notice(other);
            float health = SocietyDirector.share(other);
            if (health < worst && !other.isSpectator() && lambda(other) >= FRIEND) {
                hurting = other;
                worst = health;
            }
        }

        @Override
        protected void endNotice(long now) {
            AllayAi.getLikedPlayer(allay).ifPresent(liked -> {
                if (liked.distanceToSqr(mob) <= NEAR * NEAR) {
                    warmTo(liked, 0.25f, DEVOTED);
                    if (hurting == null && SocietyDirector.share(liked) < WOUNDED) {
                        hurting = liked;
                    }
                }
            });
        }

        /** Something to fetch or to bring comes first: that is what it was asked for. */
        private boolean isOnErrand() {
            return !allay.getInventory().isEmpty() || allay.hasItemInHand()
                    && allay.getBrain().hasMemoryValue(MemoryModuleType.NEAREST_VISIBLE_WANTED_ITEM);
        }

        @Override
        protected void live(ServerLevel level, long now) {
            if (hurting == null || !hurting.isAlive() || SocietyDirector.share(hurting) >= WOUNDED || isOnErrand()) {
                if (now < comfortsUntil) {
                    comfortsUntil = now;
                    body.halt();
                }
                return;
            }
            comfortsUntil = now + STAYS;
            double y = hurting.getY() + hurting.getBbHeight() + 0.6;
            body.walkTo(hurting.getX(), y, hurting.getZ(), 1.6, 1.5, PathLane.COMPANION, now);
            if (now >= nextSongAt && mob.distanceToSqr(hurting) < 4.0 * 4.0) {
                nextSongAt = now + SONG;
                songs++;
                SocialVoice.ALLAY_COMFORT.utter(mob);
                level.sendParticles(ParticleTypes.HEART, hurting.getX(), hurting.getY() + hurting.getBbHeight() + 0.3, hurting.getZ(),
                        1, 0.3, 0.1, 0.3, 0.0);
            }
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            if (now < comfortsUntil && hurting != null) {
                body.gaze(hurting.getX(), hurting.getEyeY(), hurting.getZ(), GazeEase.Urgency.CALL);
            }
        }

        @Override
        public boolean isSteering(long now) {
            return now < comfortsUntil;
        }

        /** How often it has sung for someone, for tests and tools. */
        public int songs() {
            return songs;
        }
    }

    // ---- Phantoms -------------------------------------------------------------------------------------

    /**
     * Those above the same one share out the sky around them, and never dive two at a time. Vanilla still decides that
     * they dive, and how; this moves the moment, and the side from which they come.
     */
    public static final class Wing extends WildConduct {
        private static final double PACK = 24.0;
        private static final double RING = 13.0;
        private static final double HEIGHT = 11.0;
        private static final double FLOOR_APART = 1.6;
        private static final long DIVES_APART = 26L;
        private static final long SCATTERS = 34L;
        /** Nobody dives before it is about where it should come from, but nobody waits forever for that either. */
        private static final double ASTRAY = Math.toRadians(40.0);
        private static final long WAITS = 100L;
        private static final long NOT_YET = 8L;

        private final Phantom phantom;
        private PhantomStrategyAccessor strategy;
        private boolean diving;
        private long circlesSince = -1L;
        private long scattersUntil;
        private double scatterX;
        private double scatterY;
        private double scatterZ;
        private int dives;
        private long divedAt = -1L;
        private double divedFrom;

        Wing(Phantom phantom) {
            super(phantom);
            this.phantom = phantom;
        }

        @Override
        protected boolean isWarlike() {
            return true;
        }

        @Override
        protected double earshot() {
            return PACK;
        }

        @Override
        protected double reach() {
            return PACK;
        }

        @Override
        protected boolean mourns(Mob dead) {
            return dead instanceof Phantom;
        }

        @Override
        protected void sawFall(ServerLevel level, LivingEntity dead, LivingEntity killer, boolean commander, long now) {
            awayFrom(dead.getX(), dead.getY(), dead.getZ(), now);
            scattersUntil = now + SCATTERS;
            scatterX = mob.getX() + way.x * PACK;
            scatterY = mob.getY() + 7.0;
            scatterZ = mob.getZ() + way.z * PACK;
            alarmed(0.6f);
        }

        @Override
        protected void live(ServerLevel level, long now) {
            PhantomAccessor flight = (PhantomAccessor) phantom;
            if (now < scattersUntil) {
                flight.fluctlight$setMoveTargetPoint(new Vec3(scatterX, scatterY, scatterZ));
                return;
            }
            LivingEntity prey = phantom.getTarget();
            if (prey == null || !prey.isAlive()) {
                diving = false;
                circlesSince = -1L;
                return;
            }
            Muster wing = muster(level, Muster.Kind.WING, prey, now);
            // While it dives, vanilla points it at the middle of its prey, and at nothing else
            boolean dives = flight.fluctlight$moveTargetPoint().distanceToSqr(prey.getX(), prey.getY(0.5), prey.getZ()) < 2.0;
            if (dives) {
                if (!diving) {
                    this.dives++;
                    divedAt = now;
                    divedFrom = bearingFrom(prey);
                    wing.dived(mob, now);
                }
                diving = true;
                circlesSince = -1L;
                return;
            }
            diving = false;
            circlesSince = circlesSince < 0L ? now : circlesSince;
            double own = bearingFrom(prey);
            double slot = wing.slotOf(mob, own);
            boolean astray = wing.size() > 1 && now - circlesSince < WAITS && Math.abs(TacticalMind.wrap(slot - own)) > ASTRAY;
            SchoolTactics.circle(own, slot, RING, way);
            flight.fluctlight$setMoveTargetPoint(new Vec3(prey.getX() + way.x,
                    prey.getY() + HEIGHT + wing.placeOf(mob) * FLOOR_APART, prey.getZ() + way.z));
            waitForTurn(wing, astray, now);
        }

        /** Vanilla counts only every other tick. */
        private void waitForTurn(Muster wing, boolean astray, long now) {
            PhantomStrategyAccessor plan = strategy();
            if (plan == null) {
                return;
            }
            long planned = now + plan.fluctlight$nextSweepTick() * 2L;
            long granted = wing.turn(mob, astray ? Math.max(planned, now + NOT_YET) : planned, DIVES_APART);
            if (granted > planned) {
                plan.fluctlight$setNextSweepTick((int) ((granted - now + 1L) / 2L));
            }
        }

        private PhantomStrategyAccessor strategy() {
            if (strategy == null) {
                for (WrappedGoal wrapped : phantom.goalSelector.getAvailableGoals()) {
                    if (wrapped.getGoal() instanceof PhantomStrategyAccessor plan) {
                        strategy = plan;
                    }
                }
            }
            return strategy;
        }

        public boolean isScattering(long now) {
            return now < scattersUntil;
        }

        public int dives() {
            return dives;
        }

        /** When its last dive began, and from which side, for tests and tools. */
        public long divedAt() {
            return divedAt;
        }

        public double divedFrom() {
            return divedFrom;
        }
    }
}
