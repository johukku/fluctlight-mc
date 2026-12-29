package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.TierZeroGestureHooks;
import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.core.GestureState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;

import java.util.EnumSet;
import java.util.List;

/**
 * Something in a zombie villager still knows what it was. While it is after nobody, it may stop at the sight of a
 * villager and look, a little too long. It never takes a step for that; hunger, combat and the cure go their vanilla
 * way.
 */
public final class VillagerEcho {
    private static final double NEAR = 10.0;
    private static final long GLIMPSE = 20L;
    private static final long LINGERS = 50L;
    private static final long PAUSE = 240L;
    /** Behind a wall: it does not try to see through it all the time. */
    private static final long AGAIN = 40L;

    private final ZombieVillager mob;
    private Villager whom;
    private long until;
    private long nextAt;

    VillagerEcho(ZombieVillager mob) {
        this.mob = mob;
    }

    private boolean isIdle() {
        return mob.getTarget() == null && !mob.isAggressive() && mob.isAlive() && !mob.isPassenger();
    }

    void lookAround(SocietyDirector director, List<LivingEntity> around, long now) {
        if (now < nextAt || !isIdle()) {
            return;
        }
        Villager nearest = null;
        double best = NEAR * NEAR;
        for (int i = 0; i < around.size(); i++) {
            if (around.get(i) instanceof Villager v && v.isAlive() && v.distanceToSqr(mob) <= best) {
                nearest = v;
                best = v.distanceToSqr(mob);
            }
        }
        if (nearest == null) {
            return;
        }
        nextAt = now + AGAIN;
        Villager seen = nearest;
        director.glance(mob, seen, now + GLIMPSE, () -> remember(seen, mob.level().getGameTime()));
    }

    private void remember(Villager seen, long now) {
        if (!isIdle()) {
            return;
        }
        whom = seen;
        until = now + LINGERS;
        nextAt = until + PAUSE + mob.getRandom().nextInt((int) PAUSE);
        TierZeroGestureHooks.show(mob, SocietyDirector.heart(mob), GestureState.SHY_PEEK, until);
    }

    private boolean isLingering(long now) {
        // A drawn weapon has a gesture of its own, and that one counts more
        return now < until && whom != null && whom.isAlive() && isIdle()
                && SocietyDirector.heart(mob).gesture() == GestureState.SHY_PEEK;
    }

    /**
     * Holds the body for the look. Without this, vanilla's own idle glances and strolls would turn the head away again.
     * Goes after everything that matters to a zombie and before what it does out of boredom.
     */
    public static final class Gaze extends Goal {
        public static final int PRIORITY = 5;
        private final ZombieVillager mob;

        public Gaze(ZombieVillager mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            VillagerEcho echo = SocietyDirector.life(mob).echo();
            return echo != null && echo.isLingering(mob.level().getGameTime());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            VillagerEcho echo = SocietyDirector.life(mob).echo();
            if (echo != null && echo.whom != null) {
                BodyController.of(mob).lookAt(echo.whom, 12.0f, 12.0f);
            }
        }
    }
}
