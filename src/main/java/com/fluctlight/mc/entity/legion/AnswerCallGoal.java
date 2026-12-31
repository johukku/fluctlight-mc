package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Somebody has brought a letter: it goes where help is needed. Any foe on the way comes first. */
class AnswerCallGoal extends Goal {
    private static final double ARRIVED = 20.0;
    private static final int STRETCH = 14;
    private static final long PAUSE = 20L;

    private final RetainerEntity soldier;
    private long nextStepAt;

    AnswerCallGoal(RetainerEntity soldier) {
        this.soldier = soldier;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        BlockPos to = soldier.calledTo();
        if (to == null || soldier.getTarget() != null) {
            return false;
        }
        if (soldier.distanceToSqr(Vec3.atBottomCenterOf(to)) < ARRIVED * ARRIVED) {
            soldier.answerCall(null);
            return false;
        }
        return true;
    }

    @Override
    public void tick() {
        long now = soldier.level().getGameTime();
        Mob legs = soldier.steed() != null ? soldier.steed() : soldier;
        BlockPos to = soldier.calledTo();
        if (to == null || now < nextStepAt || !legs.getNavigation().isDone() || !ServerTickBudgets.tryConsumePathfind(legs, PathLane.AMBIENT)) {
            return;
        }
        nextStepAt = now + PAUSE;
        Vec3 next = DefaultRandomPos.getPosTowards(soldier, STRETCH, 7, Vec3.atBottomCenterOf(to), Math.PI / 4.0);
        if (next != null) {
            legs.getNavigation().moveTo(next.x, next.y, next.z, 1.0);
        }
    }
}
