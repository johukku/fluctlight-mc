package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.GazeEase;
import com.fluctlight.mc.core.social.SchoolTactics;
import com.fluctlight.mc.server.FluctlightServerHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Those who fly or swim, and those whose Brain has the last word: none of them is led by the legs. What this adds is
 * laid over what vanilla does with the body: where the head turns, a push in the back, and what passes from one to
 * the next. A fright or an alarm is felt by whoever it happens to, and reaches the others one after the other.
 */
abstract class WildConduct extends MonsterConduct {
    private static final int COMPANY = 8;
    /** After a fright, nobody is frightened again for so long. */
    private static final long CALM_DOWN = 60L;
    private static final long NEW_WAY = 3L;
    /** How far ahead it looks: at least this, and always further than it gets before it looks again and comes to a stop. */
    private static final double AHEAD = 1.3;
    private static final double STOPPING = 5.0;
    private static final double SURFACE = 0.3;
    /** Right under the surface, or under a ceiling, the only way out may be this steep. */
    private static final double DOWN = -0.5;
    private static final double BACK_AWAY = 0.28;
    private static final float NECK = 35.0f;
    private static final float TURN = 14.0f;

    /** Its own kind around it, as of the last look around. */
    protected final Mob[] company = new Mob[COMPANY];
    protected int companySize;
    protected final long seed;
    protected final SchoolTactics.Vec way = new SchoolTactics.Vec();
    private final SchoolTactics.Vec tried = new SchoolTactics.Vec();
    private final SchoolTactics.Vec open = new SchoolTactics.Vec();
    private long openUntil;

    // What is on its way to it
    private LivingEntity cause;
    private double fromX;
    private double fromY;
    private double fromZ;
    private long occasion;
    private long dueAt = -1L;
    private int hops;
    private long calmAt = Long.MIN_VALUE / 2;
    private long rousedAt = -1L;

    WildConduct(Mob mob) {
        super(mob);
        UUID id = mob.getUUID();
        seed = id.getMostSignificantBits() ^ id.getLeastSignificantBits();
    }

    // ---- What each kind has to say --------------------------------------------------------------------

    /** One tick, after vanilla has decided and before the body moves. */
    protected void live(ServerLevel level, long now) {
    }

    /** Only the head, whoever has the body. */
    protected void watch(ServerLevel level, long now) {
    }

    /** The fright or alarm is here. The one who caused it may be dead or gone by now. */
    protected void roused(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, long now) {
    }

    /** Whether such a thing passes from this one to that one. */
    protected boolean passesOnTo(Mob other) {
        return isMate(other);
    }

    protected int delay(long occasion, double distance) {
        return SchoolTactics.startDelay(seed, occasion, distance, earshot());
    }

    /** Whether it is carried by air or water right now, and steers with its whole body. */
    protected boolean isWeightless() {
        return true;
    }

    /** Whether it swims and stays in the water, or flies and stays in the air. */
    protected boolean isSwimmer() {
        return false;
    }

    @Override
    protected boolean isMate(Mob other) {
        return other.getType() == mob.getType();
    }

    // ---- What they have in common ---------------------------------------------------------------------

    @Override
    protected final boolean leadsLegs() {
        return false;
    }

    @Override
    protected boolean isWarlike() {
        return false;
    }

    @Override
    protected final boolean engages(ServerLevel level, LivingEntity enemy, long now) {
        return false;
    }

    @Override
    protected final void fight(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now) {
    }

    @Override
    protected void beginNotice() {
        Arrays.fill(company, null);
        companySize = 0;
    }

    @Override
    protected void notice(LivingEntity other) {
        if (companySize < COMPANY && other instanceof Mob m && isMate(m) && other.distanceToSqr(mob) <= earshot() * earshot()) {
            company[companySize++] = m;
        }
    }

    @Override
    public final void afterGoals(ServerLevel level, long now) {
        if (mob.isNoAi() || mob.isPassenger()) {
            return;
        }
        settle(level, now);
        live(level, now);
        watch(level, now);
        DreadSense dread = SocietyDirector.life(mob).dread();
        if (isWeightless() && dread.makesRoom(now)) {
            Mob source = dread.source();
            way.set(mob.getX() - source.getX(), Math.max(0.0, mob.getY() - source.getY()) * 0.5, mob.getZ() - source.getZ());
            push(level, way, BACK_AWAY, now);
        }
    }

    @Override
    public final void whileHeld(ServerLevel level, long now) {
        if (!mob.isNoAi()) {
            settle(level, now);
            watch(level, now);
        }
    }

    // ---- From one to the next -------------------------------------------------------------------------

    /** It happens to this one, now. The others will know of it in a moment. */
    protected final boolean startle(ServerLevel level, LivingEntity cause, int hops, long now) {
        if (now < calmAt) {
            return false;
        }
        dueAt = -1L;
        rouse(level, cause, cause.getX(), cause.getY(), cause.getZ(), now, hops, now);
        return true;
    }

    private void rouse(ServerLevel level, LivingEntity cause, double x, double y, double z, long occasion, int hops, long now) {
        calmAt = now + CALM_DOWN;
        rousedAt = now;
        if (hops > 0) {
            List<LivingEntity> near = SocietyDirector.of(level).around(mob, earshot());
            for (LivingEntity e : near) {
                if (e instanceof Mob m && passesOnTo(m) && SocietyDirector.life(m).conduct() instanceof WildConduct other) {
                    other.brace(cause, x, y, z, occasion, now + other.delay(occasion, m.distanceTo(mob)), hops - 1, now);
                }
            }
        }
        roused(level, cause, x, y, z, occasion, now);
    }

    private void brace(LivingEntity cause, double x, double y, double z, long occasion, long at, int hops, long now) {
        if (cause == mob || now < calmAt || dueAt >= 0L || !mob.isAlive()) {
            return;
        }
        this.cause = cause;
        this.occasion = occasion;
        this.hops = hops;
        fromX = x;
        fromY = y;
        fromZ = z;
        dueAt = at;
    }

    private void settle(ServerLevel level, long now) {
        if (dueAt < 0L || now < dueAt) {
            return;
        }
        LivingEntity who = cause;
        cause = null;
        dueAt = -1L;
        rouse(level, who, fromX, fromY, fromZ, occasion, hops, now);
    }

    /** Whether word of this one is on its way to it, but has not arrived. */
    protected final boolean isBracedFor(LivingEntity who, long now) {
        return dueAt >= 0L && now < dueAt && cause == who;
    }

    /** When it was last roused, by itself or by the others; -1 if never. */
    public final long rousedAt() {
        return rousedAt;
    }

    // ---- The body -------------------------------------------------------------------------------------

    /** Straight away from where it came from, each to a side of its own. */
    protected final void awayFrom(double x, double y, double z, long occasion) {
        SchoolTactics.scatter(mob.getX(), mob.getY(), mob.getZ(), x, y, z, seed, occasion, way);
        openUntil = 0L;
    }

    /**
     * Takes the body along in this direction, or beside it where something is in the way. Never into a wall, never out
     * of the water, and not at all if there is no way.
     *
     * @param speed blocks per tick
     */
    protected final boolean push(ServerLevel level, SchoolTactics.Vec towards, double speed, long now) {
        if (now >= openUntil) {
            openUntil = now + NEW_WAY;
            if (!findOpen(level, towards, Math.max(AHEAD, speed * STOPPING))) {
                open.set(0.0, 0.0, 0.0);
            }
        }
        if (open.length() < 1e-3) {
            mob.setDeltaMovement(mob.getDeltaMovement().scale(0.5));
            return false;
        }
        Vec3 v = mob.getDeltaMovement();
        mob.setDeltaMovement(v.add(new Vec3(open.x * speed, open.y * speed, open.z * speed).subtract(v).scale(0.45)));
        float yaw = (float) Math.toDegrees(Mth.atan2(open.z, open.x)) - 90.0f;
        mob.setYRot(Mth.approachDegrees(mob.getYRot(), yaw, 30.0f));
        mob.yBodyRot = mob.getYRot();
        return true;
    }

    private boolean findOpen(ServerLevel level, SchoolTactics.Vec towards, double ahead) {
        double len = towards.length();
        if (len < 1e-6) {
            return false;
        }
        way.set(towards.x / len, towards.y / len, towards.z / len);
        for (int n = 0; n < SchoolTactics.waysAside(); n++) {
            SchoolTactics.turned(way, SchoolTactics.aside(n), tried);
            if (tries(level, tried.y, ahead) || tries(level, 0.0, ahead) || tries(level, DOWN, ahead)) {
                return true;
            }
        }
        return false;
    }

    private boolean tries(ServerLevel level, double rise, double ahead) {
        if (!isOpen(level, tried.x * ahead, rise * ahead, tried.z * ahead)) {
            return false;
        }
        open.set(tried.x, rise, tried.z);
        return true;
    }

    /** Whether the body fits there, and there is still water around it, or air. */
    private boolean isOpen(ServerLevel level, double dx, double dy, double dz) {
        // Whoever swims must fit under the surface there; whoever flies must not dip into anything
        double height = isSwimmer() ? mob.getBbHeight() + SURFACE : 0.0;
        BlockPos there = BlockPos.containing(mob.getX() + dx, mob.getY() + dy + height, mob.getZ() + dz);
        return level.isLoaded(there) && level.getFluidState(there).is(FluidTags.WATER) == isSwimmer()
                && !level.getFluidState(there).is(FluidTags.LAVA)
                && level.noCollision(mob, mob.getBoundingBox().expandTowards(dx, dy, dz));
    }

    /** Looks there, and turns the rest of itself along where the neck is too short and the legs are doing nothing. */
    protected final void face(double x, double y, double z, GazeEase.Urgency urgency) {
        body.gaze(x, y, z, urgency);
        float yaw = (float) Math.toDegrees(Mth.atan2(z - mob.getZ(), x - mob.getX())) - 90.0f;
        if (mob.getNavigation().isDone() && Math.abs(Mth.wrapDegrees(yaw - mob.yBodyRot)) > NECK) {
            mob.setYRot(Mth.approachDegrees(mob.getYRot(), yaw, TURN));
            mob.yBodyRot = mob.getYRot();
        }
    }

    // ---- The heart ------------------------------------------------------------------------------------

    /** Grows fond of someone by being with them, up to a point. Learned like everything else, not decreed. */
    protected final void warmTo(LivingEntity who, float amount, float upTo) {
        FluctlightState s = SocietyDirector.heart(mob);
        if (lambda(s, who) < upTo) {
            UUID id = who.getUUID();
            s.addDirectCredit(id.getMostSignificantBits(), id.getLeastSignificantBits(), FluctlightServerHandler.baselineLambda(mob, who), amount);
        }
    }

    protected final float lambda(LivingEntity who) {
        return lambda(SocietyDirector.heart(mob), who);
    }

    protected final void alarmed(float threat) {
        FluctlightState s = SocietyDirector.heart(mob);
        s.threatRaw = Math.max(s.threatRaw, threat);
    }
}
