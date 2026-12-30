package com.fluctlight.mc.ai.body;

import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.mixin.FollowOwnerGoalAccessor;
import com.fluctlight.mc.mixin.PanicGoalAccessor;
import com.fluctlight.mc.mixin.RandomStrollGoalAccessor;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FollowBoatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.TryFindWaterGoal;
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

    /** Vanilla goals that walk without declaring MOVE, so the selector would let them run beside another walker. */
    private static final String CAT_RELAX_ON_OWNER = "net.minecraft.world.entity.animal.Cat$CatRelaxOnOwnerGoal";

    boolean movesByGoals;
    /** Has a mod goal that declares nothing at all: it may walk whenever it likes, so the body is not ours. */
    boolean ownershipUnclear;
    boolean canStroll;
    boolean canFollow;
    boolean canFight;
    double strollSpeed;
    double followSpeed;
    int followPriority = DEFAULT_FOLLOW_PRIORITY;
    /** How fast the species runs for its life; 0 if it has no such goal. */
    double panicSpeed;
    /** The vanilla priority of food in an outstretched hand; 0 if there is no such thing. */
    int temptPriority;

    /**
     * Walking animals, pets, golems and villagers. Enemies keep the v0.3 interruptions (their combat is
     * tuned vanilla gameplay); flying, swimming, climbing and lava-walking bodies are left alone, as is any
     * species with its own navigation. Soldiers and their horses fight by a drill of their own.
     */
    static boolean supports(Mob mob) {
        return mob instanceof PathfinderMob
                && !(mob instanceof Enemy)
                && !(mob instanceof RetainerEntity)
                && !(mob instanceof WarhorseEntity)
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

    static boolean isUndeclaredWalker(Goal goal) {
        return goal instanceof FollowParentGoal || goal instanceof FollowBoatGoal || goal instanceof TryFindWaterGoal
                || goal.getClass().getName().equals(CAT_RELAX_ON_OWNER);
    }

    private static boolean isOpaque(Goal goal) {
        if (!goal.getFlags().isEmpty() || isUndeclaredWalker(goal)) {
            return false;
        }
        String name = goal.getClass().getName();
        return !name.startsWith("net.minecraft.") && !name.startsWith("net.neoforged.");
    }

    void reset() {
        ownershipUnclear = false;
        movesByGoals = false;
        canStroll = false;
        canFollow = false;
        canFight = false;
        followPriority = DEFAULT_FOLLOW_PRIORITY;
        panicSpeed = 0.0;
        temptPriority = 0;
    }

    void learn(Goal goal, int priority) {
        if (goal.getFlags().contains(Goal.Flag.MOVE)) {
            movesByGoals = true;
        }
        if (isOpaque(goal)) {
            ownershipUnclear = true;
        }
        if (goal instanceof MeleeAttackGoal) {
            canFight = true;
        }
        if (goal instanceof PanicGoal) {
            panicSpeed = ((PanicGoalAccessor) goal).fluctlight$speedModifier();
        } else if (goal instanceof TemptGoal) {
            temptPriority = Math.max(temptPriority, priority);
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
