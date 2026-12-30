package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.MobEmergenceHooks;
import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.mixin.SlimeMoveControlAccessor;
import com.fluctlight.mc.server.FluctlightServerHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * A slime is curious: about light, about an anomaly, about another slime, whose hop it answers with one of its own.
 * And what is cut in two still knows who held the sword: all the pieces turn to look, and then jump at once.
 *
 * It is no walker and cannot be led by a path like the others. Everything here only points its hops.
 */
public final class SlimeConduct extends MonsterConduct {
    private static final double COMPANY = 9.0;
    private static final int FRIENDS = 3;
    private static final int LIGHT_REACH = 5;
    private static final int[][] AROUND = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int LIGHTER = 2;
    private static final long CURIOUS_FOR = 90L;
    private static final long PAUSE = 70L;
    /** A hop runs through a group like a ripple, and ends. */
    private static final long ANSWER = 5L;
    private static final int RIPPLES = 3;
    private static final long HOP_AGAIN = 50L;

    private static final long STARE = 16L;
    private static final long STARE_AT_MOST = 26L;
    private static final float SHARED_GRUDGE = -0.18f;
    /** Not as far as hatred, which would be a matter of its own. */
    private static final float WORST_GRUDGE = -0.28f;
    private static final double CULPRIT_NEAR = 24.0;

    private final Slime slime;
    private final Slime[] friends = new Slime[FRIENDS];
    private int friendCount;
    private boolean grounded;

    private double interestX;
    private double interestZ;
    private long interestUntil;
    private long chooseAt;
    private long hopAt = -1L;
    private int ripple;
    private long answersAgainAt;

    private LivingEntity culprit;
    private long leapAt;
    private long stareUntil;

    SlimeConduct(Slime slime) {
        super(slime);
        this.slime = slime;
    }

    @Override
    protected boolean isMate(Mob other) {
        return other.getType() == EntityType.SLIME;
    }

    @Override
    protected double earshot() {
        return COMPANY;
    }

    /** Its fight is vanilla's own: it jumps on people. */
    @Override
    protected boolean engages(ServerLevel level, LivingEntity enemy, long now) {
        return false;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now) {
    }

    @Override
    protected void beginNotice() {
        friendCount = 0;
        java.util.Arrays.fill(friends, null);
    }

    @Override
    protected void notice(LivingEntity other) {
        if (friendCount < FRIENDS && other instanceof Slime s && isMate(s) && s.distanceToSqr(mob) <= COMPANY * COMPANY) {
            friends[friendCount++] = s;
        }
    }

    // ---- Cut in two -----------------------------------------------------------------------------------

    /** The pieces are about to come into the world. What the whole knew at its end, they know too. */
    public static void onSplit(ServerLevel level, Mob parent, List<Mob> children, long now) {
        LivingEntity culprit = parent.getKillCredit();
        if (parent.getType() != EntityType.SLIME || culprit == null || culprit == parent || !culprit.isAlive()
                || culprit.distanceToSqr(parent) > CULPRIT_NEAR * CULPRIT_NEAR) {
            return;
        }
        FluctlightState whole = SocietyDirector.heart(parent);
        float known = lambda(whole, culprit);
        if (known > TacticalMind.SPARED_LAMBDA) {
            return; // it did not hold it against them to the end
        }
        float grudge = Math.max(WORST_GRUDGE, Math.min(SHARED_GRUDGE, known));
        UUID id = culprit.getUUID();
        for (Mob child : children) {
            if (SocietyDirector.life(child).conduct() instanceof SlimeConduct piece) {
                SocietyDirector.heart(child).forceSetLambda(id.getMostSignificantBits(), id.getLeastSignificantBits(),
                        FluctlightServerHandler.baselineLambda(child, culprit), grudge);
                piece.culprit = culprit;
                piece.leapAt = now + STARE;
                piece.stareUntil = now + STARE_AT_MOST;
                SocietyDirector.of(level).glance(child, culprit, now + STARE_AT_MOST, () -> piece.join(culprit, level.getGameTime()));
            }
        }
    }

    /** Whether it still stares at the one who cut it in two. */
    public boolean isStaringAt(LivingEntity who, long now) {
        return culprit == who && now < stareUntil;
    }

    // ---- Every tick -----------------------------------------------------------------------------------

    @Override
    public void afterGoals(ServerLevel level, long now) {
        if (!(mob.getMoveControl() instanceof SlimeMoveControlAccessor legs) || mob.isPassenger() || mob.isNoAi()) {
            return;
        }
        boolean hopped = grounded && !mob.onGround();
        grounded = mob.onGround();
        if (culprit != null) {
            stare(legs, now);
            return;
        }
        if (mob.isInWater() || mob.isInLava()) {
            return;
        }
        if (!mob.getNavigation().isDone()) {
            // Led by its heart, toward someone or away from them
            Vec3 next = mob.getNavigation().getPath().getNextEntityPos(mob);
            point(legs, next.x, next.z);
            legs.fluctlight$setJumpDelay(Math.min(legs.fluctlight$jumpDelay(), 8));
            return;
        }
        if (mob.getTarget() != null) {
            hopAt = -1L;
            return;
        }
        if (hopped) {
            passOn(now);
        }
        wonder(level, legs, now);
    }

    private void stare(SlimeMoveControlAccessor legs, long now) {
        if (now >= stareUntil || !culprit.isAlive() || culprit.level() != mob.level()) {
            culprit = null;
            return;
        }
        point(legs, culprit.getX(), culprit.getZ());
        if (now < leapAt) {
            legs.fluctlight$setJumpDelay(3); // still, all of them
        } else if (mob.onGround()) {
            legs.fluctlight$setJumpDelay(0);
            culprit = null;
        }
    }

    private void wonder(ServerLevel level, SlimeMoveControlAccessor legs, long now) {
        if (now >= chooseAt) {
            choose(level, now);
        }
        if (now < interestUntil) {
            point(legs, interestX, interestZ);
            double dx = interestX - mob.getX();
            double dz = interestZ - mob.getZ();
            double near = 1.6 + mob.getBbWidth();
            if (dx * dx + dz * dz < near * near && hopAt < 0L) {
                legs.fluctlight$setJumpDelay(Math.max(legs.fluctlight$jumpDelay(), 2)); // close enough: just looks
            }
        }
        if (hopAt >= 0L && now >= hopAt && mob.onGround()) {
            legs.fluctlight$setJumpDelay(0);
            hopAt = -1L;
        }
    }

    private void choose(ServerLevel level, long now) {
        chooseAt = now + CURIOUS_FOR + PAUSE + mob.getRandom().nextInt((int) PAUSE);
        Vec3 prism = MobEmergenceHooks.resolvePrismTarget(level, mob);
        if (prism != null) {
            wonderAt(prism.x, prism.z, now, CURIOUS_FOR);
            chooseAt = interestUntil;
            return;
        }
        if (mob.getRandom().nextFloat() > 0.3f + 0.6f * SocietyDirector.heart(mob).curiosityTrait) {
            return;
        }
        BlockPos at = mob.blockPosition();
        int brightest = level.getBrightness(LightLayer.BLOCK, at) + LIGHTER;
        for (int[] way : AROUND) {
            BlockPos there = at.offset(way[0] * LIGHT_REACH, 0, way[1] * LIGHT_REACH);
            int light = level.hasChunkAt(there) ? level.getBrightness(LightLayer.BLOCK, there) : 0;
            if (light >= brightest) {
                brightest = light + 1;
                wonderAt(there.getX() + 0.5, there.getZ() + 0.5, now, CURIOUS_FOR);
            }
        }
        if (now >= interestUntil && friendCount > 0) {
            Slime friend = friends[mob.getRandom().nextInt(friendCount)];
            wonderAt(friend.getX(), friend.getZ(), now, CURIOUS_FOR);
        }
    }

    private void wonderAt(double x, double z, long now, long ticks) {
        interestX = x;
        interestZ = z;
        interestUntil = now + ticks;
    }

    private void passOn(long now) {
        int next = ripple + 1;
        ripple = 0;
        if (next > RIPPLES) {
            return;
        }
        for (int i = 0; i < friendCount; i++) {
            if (friends[i].isAlive() && SocietyDirector.life(friends[i]).conduct() instanceof SlimeConduct friend) {
                friend.sawHop(slime, next, now);
            }
        }
    }

    private void sawHop(Slime who, int depth, long now) {
        if (now < answersAgainAt || hopAt >= 0L || mob.getTarget() != null || culprit != null) {
            return;
        }
        answersAgainAt = now + HOP_AGAIN;
        hopAt = now + ANSWER;
        ripple = depth;
        if (now >= interestUntil) {
            wonderAt(who.getX(), who.getZ(), now, 20L);
        }
    }

    private void point(SlimeMoveControlAccessor legs, double x, double z) {
        double dx = x - mob.getX();
        double dz = z - mob.getZ();
        if (dx * dx + dz * dz > 1e-3) {
            legs.fluctlight$setDirection((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f);
        }
    }
}
