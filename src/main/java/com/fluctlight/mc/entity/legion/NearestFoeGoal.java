package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.server.ServerTickBudgets;
import com.fluctlight.mc.society.LegionConduct;
import com.fluctlight.mc.society.RealmTreaties;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;

import java.util.EnumSet;

/**
 * Looks around for someone its realm is at war with, the nearest first, and only believes what it really sees. A
 * monster is of interest only if it is close, or after one of its own: an army does not run after every zombie. Only
 * those in the rear of a great battle go where the noise is.
 */
final class NearestFoeGoal extends Goal {
    private static final double RANGE = 32.0;
    private static final double RANGE_UP = 12.0;
    private static final double MONSTER_RANGE_SQ = 12.0 * 12.0;
    /** One that gets further away than this has been driven off. */
    private static final double MONSTER_GONE_SQ = 18.0 * 18.0;
    private static final long INTERVAL = 10L;
    private static final int SPREAD = 11;
    /** Someone else has to be this much nearer before it turns away from whom it has. */
    private static final double MUCH_NEARER_SQ = 0.6 * 0.6;
    /** How many of the nearest it tries to make out in one look. */
    private static final int LOOKS = 3;

    private final RetainerEntity soldier;
    private final LivingEntity[] nearest = new LivingEntity[LOOKS];
    private final double[] distance = new double[LOOKS];
    private long nextLookAt = Long.MIN_VALUE;
    private LivingEntity foe;

    NearestFoeGoal(RetainerEntity soldier) {
        this.soldier = soldier;
        setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (soldier.getTarget() != null || !isTimeToLook()) {
            return false;
        }
        foe = look(RANGE * RANGE);
        if (foe == null) {
            foe = LegionConduct.towardTheNoise(soldier);
        }
        return foe != null;
    }

    @Override
    public void start() {
        soldier.setTarget(foe);
    }

    @Override
    public boolean canContinueToUse() {
        if (foe == null || !foe.isAlive() || soldier.getTarget() != foe) {
            return false;
        }
        double d = soldier.distanceToSqr(foe);
        return (d <= RetainerEntity.GIVE_UP_SQ || LegionConduct.isHeard(soldier, foe)) && !(d > MONSTER_GONE_SQ && isIdleMonster(foe)) && RealmTreaties.isHostile(soldier, foe);
    }

    @Override
    public void tick() {
        if (!isTimeToLook()) {
            return;
        }
        LivingEntity other = look(Math.min(RANGE * RANGE, soldier.distanceToSqr(foe) * MUCH_NEARER_SQ));
        if (other != null && other != foe) {
            foe = other;
            soldier.setTarget(foe);
        }
    }

    @Override
    public void stop() {
        if (foe != null && soldier.getTarget() == foe) {
            soldier.setTarget(null);
        }
        foe = null;
    }

    private boolean isTimeToLook() {
        long now = soldier.level().getGameTime();
        int own = Math.floorMod(soldier.getId() * 7, SPREAD);
        if (nextLookAt == Long.MIN_VALUE) {
            nextLookAt = now + own;
        }
        if (now < nextLookAt) {
            return false;
        }
        nextLookAt = now + INTERVAL + own;
        return true;
    }

    /** The nearest enemy it sees within that distance. Without budget it sees nobody new, and looks again soon. */
    private LivingEntity look(double withinSq) {
        double reach = Math.sqrt(withinSq);
        int found = 0;
        for (LivingEntity other : soldier.level().getEntitiesOfClass(LivingEntity.class,
                soldier.getBoundingBox().inflate(reach, Math.min(reach, RANGE_UP), reach))) {
            double d = soldier.distanceToSqr(other);
            if (other == soldier || d > withinSq || (found == LOOKS && d >= distance[LOOKS - 1]) || !isWorthFighting(other, d)) {
                continue;
            }
            int at = found < LOOKS ? found++ : LOOKS - 1;
            while (at > 0 && distance[at - 1] > d) {
                nearest[at] = nearest[at - 1];
                distance[at] = distance[at - 1];
                at--;
            }
            nearest[at] = other;
            distance[at] = d;
        }
        LivingEntity seen = null;
        for (int i = 0; i < found && seen == null; i++) {
            Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(soldier, nearest[i], false);
            if (sight == Sight.VISIBLE) {
                seen = nearest[i];
            } else if (sight == Sight.UNKNOWN) {
                nextLookAt = soldier.level().getGameTime() + 2L;
                break;
            }
        }
        java.util.Arrays.fill(nearest, null);
        return seen;
    }

    private boolean isWorthFighting(LivingEntity other, double distanceSq) {
        if (!other.isAlive() || other instanceof WarhorseEntity || !soldier.canAttack(other)) {
            return false; // nobody goes to war with a horse; it is the rider that counts
        }
        return !(distanceSq > MONSTER_RANGE_SQ && isIdleMonster(other)) && RealmTreaties.isHostile(soldier, other);
    }

    /** A monster that is after none of its own. */
    private boolean isIdleMonster(LivingEntity other) {
        return other instanceof Enemy
                && !(other instanceof Mob monster && monster.getTarget() != null
                && (monster.getTarget() == soldier || soldier.isAlliedTo(monster.getTarget())));
    }
}
