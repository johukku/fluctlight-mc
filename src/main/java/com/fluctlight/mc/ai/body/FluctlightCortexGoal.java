package com.fluctlight.mc.ai.body;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/**
 * The resident priority-0 arbiter of a goal-driven animal. Vanilla and mod goals are never removed.
 *
 * It is the last goal of the selector and lets go of the body at the start of every selector pass, so in each
 * pass the preserved goals (float, panic, breed, tempt, sit, attack, mod goals) are asked first by their own
 * rules. Only if none of them that outranks the current intent took the body does this goal take it, within
 * the same pass: the animal never stands idle in between. Rescues, farewells and guards under attack hold on
 * until the mind itself yields.
 */
public final class FluctlightCortexGoal extends Goal {
    private final Mob mob;
    private final Cortex cortex;
    private boolean running;

    FluctlightCortexGoal(Mob mob, Cortex cortex) {
        this.mob = mob;
        this.cortex = cortex;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    boolean isRunning() {
        return running;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        if (!cortex.governs()) {
            cortex.letGo();
            return false;
        }
        return mob.level() instanceof ServerLevel level
                && cortex.claimsBody(level, level.getGameTime());
    }

    @Override
    public boolean canContinueToUse() {
        return cortex.holdsFirmly() && canUse() && cortex.holdsFirmly();
    }

    @Override
    public void start() {
        running = true;
    }

    /** The path stays: either this goal goes on within the same pass, or housekeeping ends it. */
    @Override
    public void stop() {
        running = false;
    }

    @Override
    public void tick() {
        if (cortex.governs() && mob.level() instanceof ServerLevel level) {
            cortex.act(level, level.getGameTime());
        }
    }
}
