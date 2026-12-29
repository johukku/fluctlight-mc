package com.fluctlight.mc.ai.body;

import com.fluctlight.mc.mixin.FollowOwnerGoalAccessor;
import com.fluctlight.mc.mixin.RandomStrollGoalAccessor;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;

/**
 * What a species can do, read from its own vanilla goals instead of a species table.
 */
final class BodyTraits {
    private static final int DEFAULT_FOLLOW_PRIORITY = 6;

    boolean movesByGoals;
    boolean canStroll;
    boolean canFollow;
    boolean canFight;
    double strollSpeed;
    double followSpeed;
    int followPriority = DEFAULT_FOLLOW_PRIORITY;

    /**
     * Walking animals, pets, golems and villagers. Enemies keep the v0.3 interruptions (their combat is
     * tuned vanilla gameplay); flying, swimming, climbing and lava-walking bodies are left alone, as is any
     * species with its own navigation.
     */
    static boolean supports(Mob mob) {
        return mob instanceof PathfinderMob
                && !(mob instanceof Enemy)
                && !(mob instanceof FlyingAnimal)
                && !(mob instanceof FlyingMob)
                && !(mob instanceof WaterAnimal)
                && mob.getNavigation().getClass() == GroundPathNavigation.class;
    }

    /** Movement decided by a Brain (WALK_TARGET memory) rather than by goals. */
    static boolean isBrainDriven(Mob mob) {
        return mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED);
    }

    /**
     * Vanilla decisions the mind replaces. Exact classes only: subclasses carry species or mod logic.
     */
    static boolean isReplaced(Goal goal) {
        Class<?> c = goal.getClass();
        return c == RandomStrollGoal.class
                || c == WaterAvoidingRandomStrollGoal.class
                || c == LookAtPlayerGoal.class
                || c == RandomLookAroundGoal.class
                || c == FollowOwnerGoal.class;
    }

    static boolean usesBody(Goal goal) {
        return goal.getFlags().contains(Goal.Flag.MOVE) || goal.getFlags().contains(Goal.Flag.LOOK);
    }

    void reset() {
        movesByGoals = false;
        canStroll = false;
        canFollow = false;
        canFight = false;
        followPriority = DEFAULT_FOLLOW_PRIORITY;
    }

    void learn(Goal goal, int priority) {
        if (goal.getFlags().contains(Goal.Flag.MOVE)) {
            movesByGoals = true;
        }
        if (goal instanceof MeleeAttackGoal) {
            canFight = true;
        }
        if (!isReplaced(goal)) {
            return;
        }
        if (goal instanceof RandomStrollGoal) {
            canStroll = true;
            strollSpeed = ((RandomStrollGoalAccessor) goal).fluctlight$speedModifier();
        } else if (goal instanceof FollowOwnerGoal) {
            canFollow = true;
            followPriority = priority;
            followSpeed = ((FollowOwnerGoalAccessor) goal).fluctlight$speedModifier();
        }
    }

    /** The species' ordinary speed for purposeful walking. */
    double walkSpeed() {
        return canFollow ? followSpeed : (canStroll ? strollSpeed : 1.0);
    }
}
