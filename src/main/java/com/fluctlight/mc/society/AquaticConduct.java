package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.MobEmergenceHooks;
import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.GazeEase;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.core.social.Observation;
import com.fluctlight.mc.core.social.SchoolTactics;
import com.fluctlight.mc.mixin.PufferfishAccessor;
import com.fluctlight.mc.mixin.SquidInvoker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Those of the water and its shores: schools, squid, the pod, the axolotl, the turtle and the frog. */
public final class AquaticConduct {
    private static final float FRIEND = 0.30f;

    private AquaticConduct() {
    }

    static MonsterConduct of(Mob mob) {
        EntityType<?> type = mob.getType();
        if (type.is(Ecology.WATER_SCHOOL)) {
            return new School(mob);
        }
        if (type.is(Ecology.WATER_CEPHALOPODS) && mob instanceof Squid squid) {
            return new Jet(squid);
        }
        return switch (mob) {
            case Dolphin dolphin -> new Pod(dolphin);
            case Axolotl axolotl -> new Ally(axolotl);
            case Turtle turtle -> new Matriarch(turtle);
            case Frog frog -> new Ambusher(frog);
            default -> null;
        };
    }

    /** Whether small ones in the water have reason to be afraid of this one. */
    private static boolean isHunter(LivingEntity other) {
        return other.getType().is(Ecology.AQUATIC_HUNTERS) || other.getType().is(Ecology.WATER_GUARDIANS);
    }

    /** Those who swim, and are only led while they do. */
    private abstract static class Swimmer extends WildConduct {
        Swimmer(Mob mob) {
            super(mob);
        }

        @Override
        protected final boolean isSwimmer() {
            return true;
        }

        @Override
        protected boolean isWeightless() {
            return mob.isInWater();
        }

        @Override
        protected double earshot() {
            return 10.0;
        }
    }

    // ---- Schools --------------------------------------------------------------------------------------

    /**
     * Each looks at the others a little later than the next one, so that a turn runs through the school, and a fright
     * too. A pufferfish hears the same alarm and does not run: it makes itself large, and turns to whoever it is.
     */
    public static final class School extends Swimmer {
        private static final double TOO_CLOSE = 5.0;
        private static final long DARTS = 24L;
        private static final double DART = 0.42;
        private static final long HOLDS = 40L;
        private static final double DRIFT = 0.012;
        /** Vanilla goes from half to full size at 40. A few ticks of that are enough here. */
        private static final int HALF_BLOWN = 24;

        private final SchoolTactics.Flock flock = new SchoolTactics.Flock();
        private final SchoolTactics.Vec turn = new SchoolTactics.Vec();
        private final SchoolTactics.Vec off = new SchoolTactics.Vec();
        private final int lag;
        private long turnAt;
        private long dartsUntil;
        private long holdsUntil;
        private double heldX;
        private double heldY;
        private double heldZ;
        private LivingEntity hunter;
        private double hunterAt;

        School(Mob mob) {
            super(mob);
            lag = SchoolTactics.lag(seed);
        }

        private boolean stands() {
            return mob instanceof Pufferfish;
        }

        @Override
        protected boolean passesOnTo(Mob other) {
            return other.getType().is(Ecology.WATER_SCHOOL);
        }

        @Override
        protected void beginNotice() {
            super.beginNotice();
            hunter = null;
            hunterAt = TOO_CLOSE * TOO_CLOSE;
        }

        @Override
        protected void notice(LivingEntity other) {
            super.notice(other);
            double d = other.distanceToSqr(mob);
            if (d < hunterAt && isHunter(other) && lambda(other) < FRIEND) {
                hunter = other;
                hunterAt = d;
            }
        }

        @Override
        protected void endNotice(long now) {
            if (hunter != null && mob.level() instanceof ServerLevel level) {
                startle(level, hunter, 1, now);
            }
        }

        @Override
        void hurt(ServerLevel level, LivingEntity attacker, long now) {
            startle(level, attacker, 1, now);
        }

        @Override
        protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
            alarmed(0.5f);
            if (stands()) {
                holdsUntil = now + HOLDS;
                heldX = x;
                heldY = y;
                heldZ = z;
                return;
            }
            dartsUntil = now + DARTS;
            awayFrom(x, y, z, occasion);
            off.set(way.x, way.y, way.z);
        }

        @Override
        protected void live(ServerLevel level, long now) {
            if (holdsUntil > 0L) {
                standGround(now);
                return;
            }
            if (!mob.isInWater()) {
                return;
            }
            if (now < dartsUntil) {
                mob.getNavigation().stop();
                push(level, off, DART, now);
                return;
            }
            if (stands()) {
                return;
            }
            if (now >= turnAt) {
                turnAt = now + lag;
                flock.begin(mob.getX(), mob.getY(), mob.getZ());
                for (int i = 0; i < companySize; i++) {
                    Mob other = company[i];
                    if (other.isAlive() && other.isInWater()) {
                        Vec3 v = other.getDeltaMovement();
                        flock.add(other.getX(), other.getY(), other.getZ(), v.x, v.y, v.z);
                    }
                }
                flock.steer(1.0, turn);
                if (turn.y > 0.0 && !level.isWaterAt(mob.blockPosition().above())) {
                    turn.y = 0.0;
                }
            }
            if (flock.count() > 0) {
                mob.setDeltaMovement(mob.getDeltaMovement().add(turn.x * DRIFT, turn.y * DRIFT * 0.5, turn.z * DRIFT));
            }
        }

        private void standGround(long now) {
            PufferfishAccessor air = (PufferfishAccessor) mob;
            if (now >= holdsUntil) {
                holdsUntil = 0L;
                air.fluctlight$setInflateCounter(0); // vanilla lets the air out by itself
                air.fluctlight$setDeflateTimer(0);
                return;
            }
            if (air.fluctlight$inflateCounter() == 0) {
                air.fluctlight$setInflateCounter(HALF_BLOWN);
                air.fluctlight$setDeflateTimer(0);
            }
            mob.getNavigation().stop();
            Vec3 v = mob.getDeltaMovement();
            mob.setDeltaMovement(v.x * 0.5, v.y, v.z * 0.5);
            float yaw = (float) Math.toDegrees(Mth.atan2(heldZ - mob.getZ(), heldX - mob.getX())) - 90.0f;
            mob.setYRot(Mth.approachDegrees(mob.getYRot(), yaw, 20.0f));
            mob.yBodyRot = mob.getYRot();
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            if (now < holdsUntil) {
                body.gaze(heldX, heldY, heldZ, GazeEase.Urgency.CRISIS);
            }
        }

        @Override
        public boolean isSteering(long now) {
            return now < dartsUntil || now < holdsUntil;
        }

        public boolean holdsGround(long now) {
            return now < holdsUntil;
        }
    }

    // ---- Squid ----------------------------------------------------------------------------------------

    /** Ink, and gone. One that glows cannot stay away from a light. */
    public static final class Jet extends Swimmer {
        private static final double TOO_CLOSE = 5.0;
        private static final long JETS = 16L;
        private static final double JET = 0.55;
        private static final double SIGHT = 10.0;
        private static final long LOOK_FOR_LIGHT = 30L;
        private static final double CLOSE_ENOUGH = 2.5;
        private static final double DRIFT = 0.09;
        private static final int FEELER = 4;

        private final Squid squid;
        private final SchoolTactics.Vec off = new SchoolTactics.Vec();
        private LivingEntity hunter;
        private LivingEntity bearer;
        private long jetsUntil;
        private long lookAt;
        private Vec3 light;
        private int inks;

        Jet(Squid squid) {
            super(squid);
            this.squid = squid;
        }

        @Override
        protected boolean passesOnTo(Mob other) {
            return other.getType().is(Ecology.WATER_CEPHALOPODS);
        }

        @Override
        protected void beginNotice() {
            super.beginNotice();
            hunter = null;
            bearer = null;
        }

        @Override
        protected void notice(LivingEntity other) {
            super.notice(other);
            double d = other.distanceToSqr(mob);
            if (hunter == null && d < TOO_CLOSE * TOO_CLOSE && isHunter(other) && lambda(other) < FRIEND) {
                hunter = other;
            }
            if (bearer == null && d < SIGHT * SIGHT && !other.isSpectator()
                    && (glows(other.getMainHandItem()) || glows(other.getOffhandItem()))) {
                bearer = other;
            }
        }

        private static boolean glows(ItemStack stack) {
            return stack.getItem() instanceof BlockItem item && item.getBlock().defaultBlockState().getLightEmission() > 0;
        }

        @Override
        protected void endNotice(long now) {
            if (hunter != null && mob.level() instanceof ServerLevel level) {
                startle(level, hunter, 1, now);
            }
        }

        @Override
        void hurt(ServerLevel level, LivingEntity attacker, long now) {
            startle(level, attacker, 1, now);
        }

        @Override
        protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
            alarmed(0.5f);
            light = null;
            lookAt = now + 2L * LOOK_FOR_LIGHT;
            if (!mob.isInWater()) {
                return;
            }
            jetsUntil = now + JETS;
            awayFrom(x, y, z, occasion);
            off.set(way.x, way.y, way.z);
            inks++;
            if (cause != squid.getLastHurtByMob()) {
                ((SquidInvoker) squid).fluctlight$spawnInk(); // whoever was hurt itself has done so already
            }
        }

        @Override
        protected void live(ServerLevel level, long now) {
            if (!mob.isInWater()) {
                return;
            }
            if (now < jetsUntil) {
                if (push(level, off, JET, now)) {
                    Vec3 v = mob.getDeltaMovement();
                    squid.setMovementVector((float) v.x * 0.4f, Math.min(0.0f, (float) v.y * 0.4f), (float) v.z * 0.4f);
                    // The body of a squid forgets its speed in every tick: this is all of it
                    mob.setDeltaMovement(v.normalize().scale(JET * (jetsUntil - now) / JETS));
                }
                return;
            }
            if (mob.getType() == EntityType.GLOW_SQUID) {
                seekLight(level, now);
            }
        }

        private void seekLight(ServerLevel level, long now) {
            if (now >= lookAt) {
                lookAt = now + LOOK_FOR_LIGHT;
                light = findLight(level);
            }
            if (light == null) {
                return;
            }
            Vec3 to = light.subtract(mob.position());
            if (to.length() < CLOSE_ENOUGH) {
                squid.setMovementVector(0.0f, 0.0f, 0.0f); // and there it hangs
                return;
            }
            to = to.normalize().scale(DRIFT);
            squid.setMovementVector((float) to.x, (float) to.y, (float) to.z);
        }

        /** A prism, a torch in someone's hand, or wherever it gets brighter. */
        private Vec3 findLight(ServerLevel level) {
            Vec3 prism = MobEmergenceHooks.resolvePrismTarget(level, mob);
            if (prism != null) {
                return prism;
            }
            if (bearer != null && bearer.isAlive()) {
                return bearer.getEyePosition();
            }
            BlockPos here = mob.blockPosition();
            int brightest = level.getBrightness(LightLayer.BLOCK, here);
            BlockPos best = null;
            for (int dx = -FEELER; dx <= FEELER; dx += FEELER) {
                for (int dy = -FEELER; dy <= FEELER; dy += FEELER) {
                    for (int dz = -FEELER; dz <= FEELER; dz += FEELER) {
                        BlockPos there = here.offset(dx, dy, dz);
                        int bright = level.isLoaded(there) && level.isWaterAt(there) ? level.getBrightness(LightLayer.BLOCK, there) : 0;
                        if (bright > brightest) {
                            brightest = bright;
                            best = there;
                        }
                    }
                }
            }
            return best == null ? null : Vec3.atCenterOf(best);
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            if (light != null && now >= jetsUntil) {
                body.gaze(light.x, light.y, light.z, GazeEase.Urgency.CALM);
            }
        }

        @Override
        public boolean isSteering(long now) {
            return now < jetsUntil;
        }

        /** How often it has left nothing but ink, for tests and tools. */
        public int inks() {
            return inks;
        }

        /** The light it is after, or null. */
        public Vec3 light() {
            return light;
        }
    }

    // ---- Dolphins -------------------------------------------------------------------------------------

    /** Likes whoever swims with it, tells the others, and does not let anyone hurt one of the pod. */
    public static final class Pod extends Swimmer {
        private static final double POD = 16.0;
        private static final double ALONGSIDE = 8.0;
        private static final float FOND = 0.8f;
        private static final long CALL_PAUSE = 240L;
        private static final long GLAD_FOR = 100L;
        private static final long GLANCES = 30L;

        private Player swimmer;
        private long callAt;
        private int calls;
        private LivingEntity glad;
        private long gladUntil;

        Pod(Dolphin dolphin) {
            super(dolphin);
        }

        @Override
        protected double earshot() {
            return POD;
        }

        @Override
        protected void beginNotice() {
            super.beginNotice();
            swimmer = null;
        }

        @Override
        protected void notice(LivingEntity other) {
            super.notice(other);
            if (swimmer == null && other instanceof Player p && !p.isSpectator() && p.isInWater()
                    && other.distanceToSqr(mob) <= ALONGSIDE * ALONGSIDE) {
                swimmer = p;
            }
        }

        @Override
        protected void endNotice(long now) {
            if (swimmer == null || !mob.isInWater() || swimmer == mob.getLastHurtByMob() || !(mob.level() instanceof ServerLevel level)) {
                return;
            }
            warmTo(swimmer, 0.3f, FOND);
            if (now < callAt || lambda(swimmer) < 0.15f) {
                return;
            }
            callAt = now + CALL_PAUSE;
            rejoice(swimmer, now);
            UUID id = mob.getUUID();
            UUID subject = swimmer.getUUID();
            SocietyDirector.of(level).callAmong(mob, Observation.seen(Observation.Kind.ALL_CLEAR, id.getMostSignificantBits(),
                    id.getLeastSignificantBits(), ++calls, subject.getMostSignificantBits(), subject.getLeastSignificantBits(),
                    swimmer.getX(), swimmer.getY(), swimmer.getZ(), now, GLAD_FOR, 1), SocialVoice.POD_CALL, POD, 8, now, this::isMate);
        }

        private void rejoice(LivingEntity about, long now) {
            glad = about;
            gladUntil = now + GLANCES;
        }

        @Override
        protected void onCall(ServerLevel level, Observation what, Mob caller, long now) {
            callAt = now + CALL_PAUSE; // the good news is known
            LivingEntity about = level.getEntity(new UUID(what.subjectMost, what.subjectLeast)) instanceof LivingEntity e ? e : caller;
            rejoice(about, now);
            if (about != caller) {
                warmTo(about, 0.3f, FOND * 0.5f);
            }
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getEyeY() + 0.4, mob.getZ(), 4, 0.4, 0.2, 0.4, 0.02);
        }

        @Override
        void hurt(ServerLevel level, LivingEntity attacker, long now) {
            if (Ecology.isSeaMonster(attacker)) {
                startle(level, attacker, 1, now);
            }
        }

        @Override
        protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
            glad = null;
            if (cause.isAlive() && mob.getTarget() == null && !mob.isBaby() && mob.canAttack(cause)
                    && lambda(cause) <= TacticalMind.SPARED_LAMBDA) {
                body.join(cause);
            }
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            if (glad != null && now < gladUntil && glad.isAlive()) {
                body.gaze(glad.getX(), glad.getEyeY(), glad.getZ(), GazeEase.Urgency.CALL);
            } else {
                glad = null;
            }
        }

        /** Whether it is glad about someone, for tests and tools. */
        public boolean isGlad() {
            return glad != null;
        }
    }

    // ---- Axolotls -------------------------------------------------------------------------------------

    /**
     * Its Brain hunts as ever. It only leaves out those it is fond of, and those someone has given a name; and it does
     * not forget who was at its side when a monster of the sea went down.
     */
    public static final class Ally extends Swimmer {
        private static final double NEAR = 16.0;
        private static final double REACH = 8.0;
        private static final long REMEMBERS = 200L;
        private static final float COMRADE = 0.45f;
        private static final float AGAIN = 0.15f;
        private static final float MOST = 0.9f;

        private final Axolotl axolotl;
        private LivingEntity foe;
        private long foughtAt = Long.MIN_VALUE / 2;
        private Player comrade;
        private long helpedAt = Long.MIN_VALUE / 2;

        Ally(Axolotl axolotl) {
            super(axolotl);
            this.axolotl = axolotl;
        }

        private boolean spares(LivingEntity prey) {
            return lambda(prey) > TacticalMind.SPARED_LAMBDA || prey.hasCustomName() && !Ecology.isSeaMonster(prey);
        }

        @Override
        protected LivingEntity chooses(LivingEntity wanted, long now) {
            if (!spares(wanted)) {
                return wanted;
            }
            // The Brain only ever sees the nearest one: behind a friend there may be another
            boolean hungry = !axolotl.getBrain().hasMemoryValue(MemoryModuleType.HAS_HUNTING_COOLDOWN);
            return axolotl.getBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES).flatMap(seen -> seen.findClosest(e ->
                    e != wanted && e.isInWaterOrBubble() && e.distanceToSqr(axolotl) <= REACH * REACH && !spares(e)
                            && (e.getType().is(EntityTypeTags.AXOLOTL_ALWAYS_HOSTILES) || hungry && e.getType().is(EntityTypeTags.AXOLOTL_HUNT_TARGETS))
                            && Sensor.isEntityAttackable(axolotl, e))).orElse(null);
        }

        /** Also while its Brain fights, which is when it matters. */
        @Override
        protected void watch(ServerLevel level, long now) {
            LivingEntity target = axolotl.getTarget();
            if (target != null && Ecology.isSeaMonster(target)) {
                if (target != foe) {
                    comrade = null;
                }
                foe = target;
                foughtAt = now;
            }
            if (foe == null) {
                return;
            }
            if (foe.getLastHurtByMob() instanceof Player p && !p.isSpectator() && p.distanceToSqr(axolotl) <= NEAR * NEAR) {
                comrade = p;
                helpedAt = now;
            }
            if (foe.isDeadOrDying()) {
                if (comrade != null && comrade.isAlive() && now - helpedAt <= REMEMBERS) {
                    bond(level, comrade);
                }
                foe = null;
                comrade = null;
            } else if (foe.isRemoved() || now - foughtAt > REMEMBERS) {
                foe = null;
                comrade = null;
            }
        }

        private void bond(ServerLevel level, Player with) {
            FluctlightState s = SocietyDirector.heart(axolotl);
            UUID id = with.getUUID();
            float before = Math.max(0.0f, lambda(s, with));
            float after = Math.min(MOST, Math.max(COMRADE, before + AGAIN));
            s.forceSetLastingLambda(id.getMostSignificantBits(), id.getLeastSignificantBits(), after);
            SocietyDirector.remember(level, s, FactType.FOUGHT_SIDE_BY_SIDE, with.getName().getString());
            level.sendParticles(ParticleTypes.HEART, axolotl.getX(), axolotl.getEyeY() + 0.4, axolotl.getZ(), 3, 0.3, 0.2, 0.3, 0.02);
        }
    }

    // ---- Turtles --------------------------------------------------------------------------------------

    /** Slow, and not to be moved: whoever wants the hatchlings has to get past her. */
    public static final class Matriarch extends WildConduct {
        private static final double CARES = 8.0;
        private static final double SIGHT = 14.0;
        private static final double SPEED = 1.6;
        private static final long LINGERS = 40L;
        private static final long PROUD_AGAIN = 1200L;

        private final HerdTactics.Spot post = new HerdTactics.Spot();
        private Mob young;
        private Mob danger;
        private Mob nearestYoung;
        private Mob nearestDanger;
        private long guardsUntil;
        private long proudAt;

        Matriarch(Turtle turtle) {
            super(turtle);
        }

        @Override
        protected double earshot() {
            return 10.0;
        }

        @Override
        protected boolean isWeightless() {
            return false;
        }

        @Override
        protected void beginNotice() {
            super.beginNotice();
            nearestYoung = null;
            nearestDanger = null;
        }

        @Override
        protected void notice(LivingEntity other) {
            super.notice(other); // the nearest come first
            double d = other.distanceToSqr(mob);
            if (nearestYoung == null && other instanceof Turtle t && t.isBaby() && d <= CARES * CARES) {
                nearestYoung = t;
            } else if (nearestDanger == null && other instanceof Mob m && Ecology.isHatchlingHunter(other) && d <= SIGHT * SIGHT
                    && lambda(other) < FRIEND) {
                nearestDanger = m;
            }
        }

        @Override
        protected void endNotice(long now) {
            if (mob.isBaby() || nearestYoung == null || nearestDanger == null || !(mob.level() instanceof ServerLevel level)) {
                return;
            }
            boolean news = now >= guardsUntil;
            guard(nearestYoung, nearestDanger, now);
            if (news && startle(level, nearestDanger, 1, now)) {
                SocialVoice.TURTLE_WARNING.utter(mob);
            }
        }

        private void guard(Mob young, Mob danger, long now) {
            this.young = young;
            this.danger = danger;
            guardsUntil = now + LINGERS;
        }

        @Override
        protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
            alarmed(0.4f);
            if (mob.isBaby() || now < guardsUntil || !(cause instanceof Mob hunter) || !hunter.isAlive()) {
                return;
            }
            for (LivingEntity e : SocietyDirector.of(level).around(mob, SIGHT)) {
                if (e instanceof Turtle t && t.isBaby()) {
                    guard(t, hunter, now);
                    return;
                }
            }
        }

        public boolean isGuarding(long now) {
            return now < guardsUntil && young.isAlive() && danger.isAlive();
        }

        @Override
        protected boolean claimsBody(ServerLevel level, long now) {
            return isGuarding(now);
        }

        @Override
        protected void live(ServerLevel level, long now) {
            if (!isGuarding(now)) {
                return;
            }
            HerdTactics.guardPost(young.getX(), young.getZ(), danger.getX(), danger.getZ(), false, 0.0, 0.0, mob.getX(), mob.getZ(), post);
            body.walkTo(post.x, young.getY(), post.z, SPEED, 0.6, PathLane.URGENT, now);
            double dx = post.x - mob.getX();
            double dz = post.z - mob.getZ();
            if (now >= proudAt && dx * dx + dz * dz < 1.5 * 1.5 && danger.distanceToSqr(young) < 6.0 * 6.0) {
                proudAt = now + PROUD_AGAIN;
                FluctlightState s = SocietyDirector.heart(mob);
                SocietyDirector.remember(level, s, FactType.SHIELDED_YOUNG, "");
            }
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            if (isGuarding(now)) {
                body.gaze(danger.getX(), danger.getEyeY(), danger.getZ(), GazeEase.Urgency.CALL);
            }
        }

        @Override
        public boolean isSteering(long now) {
            return now < guardsUntil;
        }
    }

    // ---- Frogs ----------------------------------------------------------------------------------------

    /** Its eyes are on what it is about to eat long before its tongue is. Then something large comes, and all of them know. */
    public static final class Ambusher extends WildConduct {
        private static final double SIGHT = 10.0;
        private static final double TOO_CLOSE = 7.0;
        private static final double LARGE = 1.7;
        private static final long HOPS = 60L;
        private static final double AWAY = 7.0;
        private static final double HOP = 2.0;
        private static final long HOP_PAUSE = 14L;

        private LivingEntity prey;
        private LivingEntity giant;
        private long hopsUntil;
        private double toX;
        private double toZ;
        private long nextHopAt;
        private double hopX;
        private double hopZ;

        Ambusher(Frog frog) {
            super(frog);
        }

        @Override
        protected double earshot() {
            return SIGHT;
        }

        @Override
        protected boolean isWeightless() {
            return false;
        }

        @Override
        protected void beginNotice() {
            super.beginNotice();
            prey = null;
            giant = null;
        }

        @Override
        protected void notice(LivingEntity other) {
            super.notice(other);
            double d = other.distanceToSqr(mob);
            boolean food = Frog.canEat(other);
            if (prey == null && food && d <= SIGHT * SIGHT) {
                prey = other;
            } else if (giant == null && !food && other instanceof Enemy && other.getBbHeight() >= LARGE && d <= TOO_CLOSE * TOO_CLOSE
                    && lambda(other) < FRIEND) {
                giant = other;
            }
        }

        @Override
        protected void endNotice(long now) {
            if (giant != null && mob.level() instanceof ServerLevel level && startle(level, giant, 1, now)) {
                SocialVoice.FROG_WARNING.utter(mob);
            }
        }

        @Override
        void hurt(ServerLevel level, LivingEntity attacker, long now) {
            startle(level, attacker, 1, now);
        }

        @Override
        protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
            alarmed(0.45f);
            awayFrom(x, y, z, occasion);
            double len = Math.max(1e-3, Math.sqrt(way.x * way.x + way.z * way.z));
            toX = mob.getX() + way.x / len * AWAY;
            toZ = mob.getZ() + way.z / len * AWAY;
            hopsUntil = now + HOPS;
            nextHopAt = now;
            hopX = way.x / len;
            hopZ = way.z / len;
        }

        @Override
        protected void live(ServerLevel level, long now) {
            if (now < hopsUntil) {
                double dx = toX - mob.getX();
                double dz = toZ - mob.getZ();
                // The Brain may take two seconds to set out. Nobody who is frightened does
                if (now >= nextHopAt && mob.onGround() && dx * dx + dz * dz > HOP * HOP
                        && !Double.isNaN(SafeGround.stepTo(level, mob, mob.getX() + hopX * HOP, mob.getZ() + hopZ * HOP))) {
                    nextHopAt = now + HOP_PAUSE;
                    body.nudge(hopX * 0.3, 0.32, hopZ * 0.3);
                }
                body.walkTo(toX, mob.getY(), toZ, 1.8, 1.5, PathLane.COMPANION, now);
            }
        }

        @Override
        protected void watch(ServerLevel level, long now) {
            if (now >= hopsUntil && prey != null && prey.isAlive()) {
                Vec3 pace = prey.getDeltaMovement();
                face(prey.getX() + pace.x * GazeEase.LEAD, prey.getEyeY(), prey.getZ() + pace.z * GazeEase.LEAD, GazeEase.Urgency.CRISIS);
            }
        }

        @Override
        public boolean isSteering(long now) {
            return now < hopsUntil;
        }

        /** What it has its eyes on, or null. */
        public LivingEntity prey() {
            return prey;
        }
    }
}
