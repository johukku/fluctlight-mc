package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.social.ArachnidTactics;
import com.fluctlight.mc.society.SilverfishConduct;
import com.fluctlight.mc.society.SlimeConduct;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Bogged;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Monsters of night and cave. The one they are after is a cow wherever possible: no monster goes for a cow by itself,
 * so whoever does has been called.
 */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NightAndCaveMonstersGameTests {
    private static final double MIDDLE = 10.5;

    private NightAndCaveMonstersGameTests() {
    }

    // ---- Helpers --------------------------------------------------------------------------------------

    private static double bearing(LivingEntity center, LivingEntity who) {
        return TacticalMind.angleTo(center.getX(), center.getZ(), who.getX(), who.getZ());
    }

    /** The widest stretch around the center, in degrees, on which nobody stands. */
    private static double widestGap(LivingEntity center, List<? extends LivingEntity> around) {
        double[] at = around.stream().mapToDouble(m -> bearing(center, m)).sorted().toArray();
        double widest = at[0] + Math.PI * 2.0 - at[at.length - 1];
        for (int i = 1; i < at.length; i++) {
            widest = Math.max(widest, at[i] - at[i - 1]);
        }
        return Math.toDegrees(widest);
    }

    private static double narrowestGap(LivingEntity center, List<? extends LivingEntity> around) {
        double narrowest = 360.0;
        for (LivingEntity a : around) {
            for (LivingEntity b : around) {
                if (a != b) {
                    narrowest = Math.min(narrowest, Math.toDegrees(Math.abs(TacticalMind.wrap(bearing(center, a) - bearing(center, b)))));
                }
            }
        }
        return narrowest;
    }

    private static void look(Mob mob, float yaw) {
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
    }

    private static boolean areAllAfter(LivingEntity target, List<? extends Mob> mobs) {
        return mobs.stream().allMatch(m -> m.getTarget() == target);
    }

    private static <E extends Mob> E armed(E mob, net.minecraft.world.item.Item weapon) {
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon));
        return mob;
    }

    // ---- The horde ------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "zombieHorde", timeoutTicks = 400)
    public static void zombieHordeCallsNearbyMatesAndSpreadsOut(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob cow = a.dummy(EntityType.COW, 14.5, MIDDLE);
        // One behind the other, the worst way to arrive
        List<Zombie> horde = List.of(a.mob(EntityType.ZOMBIE, 7.0, MIDDLE), a.mob(EntityType.ZOMBIE, 5.6, MIDDLE),
                a.mob(EntityType.ZOMBIE, 4.2, MIDDLE), a.mob(EntityType.HUSK, 2.8, MIDDLE));
        test.runAtTickTime(20L, () -> horde.get(0).setTarget(cow));
        a.doneWhen(() -> areAllAfter(cow, horde) && Arena.isHurt(cow) && horde.stream().allMatch(z -> z.distanceTo(cow) < 4.5)
                        && widestGap(cow, horde) < 135.0,
                () -> "after it " + horde.stream().filter(z -> z.getTarget() == cow).count() + ", widest gap " + widestGap(cow, horde)
                        + ", distances " + horde.stream().map(z -> z.distanceTo(cow)).toList());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "hordeUnseen", timeoutTicks = 200)
    public static void whoCannotSeeThemDoesNotJoinTheHorde(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        Mob cow = a.dummy(EntityType.COW, 14.5, 16.5);
        Zombie first = a.mob(EntityType.ZOMBIE, 5.5, 16.5);
        Zombie behindWall = a.mob(EntityType.ZOMBIE, 5.5, 3.5);
        for (int x = 0; x <= 20; x++) {
            for (int y = 2; y <= 5; y++) {
                test.setBlock(new BlockPos(x, y, 8), Blocks.STONE);
            }
        }
        test.runAtTickTime(20L, () -> first.setTarget(cow));
        a.eachTick(() -> {
            if (behindWall.getTarget() != null) {
                test.fail("knows whom the other is after without having seen them: " + behindWall.getTarget()
                        + ", itself at " + behindWall.position().subtract(a.at(0, 0, 0)));
            }
        });
        test.runAtTickTime(180L, a::done);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "woundedHusk", timeoutTicks = 300)
    public static void woundedHuskPressesOnWhereAZombieFalters(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        Mob cow = a.dummy(EntityType.COW, 14.5, MIDDLE);
        Mob husk = a.mob(EntityType.HUSK, 6.5, 8.5);
        Mob zombie = a.mob(EntityType.ZOMBIE, 6.5, 12.5);
        Mob other = a.mob(EntityType.ZOMBIE, 6.5, MIDDLE);
        husk.setHealth(4.0f);
        zombie.setHealth(4.0f);
        test.runAtTickTime(20L, () -> List.of(husk, zombie, other).forEach(m -> m.setTarget(cow)));
        a.doneWhen(() -> {
            boolean pressing = husk.isWithinMeleeAttackRange(cow);
            if (!pressing && zombie.isWithinMeleeAttackRange(cow)) {
                test.fail("the zombie in tatters is there before the husk");
            }
            return pressing && zombie.distanceTo(cow) > 3.0;
        }, () -> "husk " + husk.distanceTo(cow) + ", zombie " + zombie.distanceTo(cow));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "drownedTrident", timeoutTicks = 400)
    public static void drownedThrowsPastItsOwn(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob cow = a.dummy(EntityType.COW, 13.5, MIDDLE);
        Drowned thrower = armed(a.mob(EntityType.DROWNED, 5.5, MIDDLE), Items.TRIDENT);
        Mob inTheWay = a.dummy(EntityType.DROWNED, 9.5, MIDDLE);
        boolean[] raised = new boolean[1];
        test.runAtTickTime(20L, () -> thrower.setTarget(cow));
        a.eachTick(() -> {
            raised[0] |= thrower.isUsingItem() && thrower.isAggressive();
            if (Arena.isHurt(inTheWay)) {
                test.fail("skewered one of its own");
            }
        });
        a.doneWhen(() -> raised[0] && Arena.combat(thrower).shotsFired() >= 2 && Arena.isHurt(cow),
                () -> "raised " + raised[0] + ", thrown " + Arena.combat(thrower).shotsFired() + ", at " + thrower.position().subtract(a.at(0, 0, 0)));
    }

    // ---- The archers ----------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "skeletonArchers", timeoutTicks = 500)
    public static void skeletonArchersSpreadAndAvoidFriendlyFire(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        Mob cow = a.dummy(EntityType.COW, 15.5, MIDDLE);
        List<Skeleton> line = List.of(armed(a.mob(EntityType.SKELETON, 7.5, MIDDLE), Items.BOW),
                armed(a.mob(EntityType.SKELETON, 5.5, MIDDLE), Items.BOW), armed(a.mob(EntityType.SKELETON, 3.5, MIDDLE), Items.BOW));
        double[] widest = new double[1];
        test.runAtTickTime(20L, () -> line.get(0).setTarget(cow));
        a.eachTick(() -> {
            if (line.stream().anyMatch(Arena::isHurt)) {
                test.fail("shot one of its own");
            }
            if (areAllAfter(cow, line)) {
                widest[0] = Math.max(widest[0], narrowestGap(cow, line));
            }
        });
        a.doneWhen(() -> widest[0] > 15.0 && line.stream().allMatch(s -> Arena.combat(s).shotsFired() >= 2) && Arena.isHurt(cow),
                () -> "apart by " + widest[0] + ", shots " + line.stream().map(s -> Arena.combat(s).shotsFired()).toList());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "strayKites", timeoutTicks = 300)
    public static void strayGivesGroundAndKeepsShooting(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        Mob cow = a.dummy(EntityType.COW, 4.5, MIDDLE);
        Stray stray = armed(a.mob(EntityType.STRAY, 8.0, MIDDLE), Items.BOW);
        test.runAtTickTime(20L, () -> stray.setTarget(cow));
        a.doneWhen(() -> stray.distanceTo(cow) >= 9.0 && Arena.combat(stray).shotsFired() >= 2,
                () -> "distance " + stray.distanceTo(cow) + ", shots " + Arena.combat(stray).shotsFired());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "boggedMoves", timeoutTicks = 400)
    public static void boggedIsSomewhereElseAfterAHit(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob cow = a.dummy(EntityType.COW, 14.5, MIDDLE);
        Bogged bogged = armed(a.mob(EntityType.BOGGED, 5.5, MIDDLE), Items.BOW);
        test.runAtTickTime(20L, () -> bogged.setTarget(cow));
        Vec3[] hitFrom = new Vec3[1];
        long[] hitAt = {-1L};
        a.doneWhen(() -> {
            if (hitAt[0] < 0L && Arena.combat(bogged).hitsLanded() > 0) {
                hitAt[0] = test.getTick();
                hitFrom[0] = bogged.position();
            }
            return hitAt[0] >= 0L && test.getTick() - hitAt[0] <= 60L && bogged.position().distanceTo(hitFrom[0]) > 2.0;
        }, () -> "hit at " + hitAt[0] + ", now " + bogged.position().subtract(a.at(0, 0, 0)));
    }

    // ---- Those who lie in wait ------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "caveSpiders", timeoutTicks = 400)
    public static void caveSpiderSwarmFlanksTarget(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob cow = a.dummy(EntityType.COW, 12.5, MIDDLE);
        look(cow, 90.0f); // right at them
        List<CaveSpider> swarm = List.of(a.mob(EntityType.CAVE_SPIDER, 4.5, 9.5), a.mob(EntityType.CAVE_SPIDER, 4.0, 11.5));
        boolean[] pincer = new boolean[1];
        test.runAtTickTime(20L, () -> swarm.get(0).setTarget(cow));
        a.eachTick(() -> {
            double[] off = swarm.stream().mapToDouble(m -> TacticalMind.wrap(bearing(cow, m) - Math.PI)).sorted().toArray();
            double edge = Math.acos(ArachnidTactics.GAZE);
            pincer[0] |= areAllAfter(cow, swarm) && off[0] < -edge && off[1] > edge;
            if (Arena.isHurt(cow) && !pincer[0]) {
                test.fail("bit before anyone was out of sight: " + Arrays.toString(off) + " at " + test.getTick()
                        + swarm.stream().map(m -> " " + (m.getTarget() == cow) + " " + m.position().subtract(a.at(0, 0, 0))).toList());
            }
        });
        a.doneWhen(() -> pincer[0] && Arena.isHurt(cow), () -> "from both sides: " + pincer[0] + ", after it: "
                + swarm.stream().filter(m -> m.getTarget() == cow).count() + ", bearings " + swarm.stream().map(m -> bearing(cow, m)).toList());
    }

    // ---- Slimes ---------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "slimeSplit", timeoutTicks = 200)
    public static void slimeSplitSharesThreatAwareness(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        IronGolem killer = a.dummy(EntityType.IRON_GOLEM, 15.5, MIDDLE);
        Slime whole = a.mob(EntityType.SLIME, 8.5, MIDDLE);
        whole.setSize(4, true);
        test.runAtTickTime(20L, () -> Arena.strike(whole, killer, 1000.0f));
        Map<Slime, Long> leapt = new HashMap<>();
        boolean[] stared = new boolean[1];
        a.doneWhen(() -> {
            List<Slime> pieces = a.level.getEntitiesOfClass(Slime.class, test.getBounds(), s -> s != whole && s.isAlive());
            if (pieces.isEmpty()) {
                return false;
            }
            long now = a.level.getGameTime();
            for (Slime s : pieces) {
                if (Arena.lambda(s, killer) > -0.1f) {
                    test.fail("does not know who did it: " + Arena.lambda(s, killer));
                }
                boolean staring = Cortex.of(s).society().conduct() instanceof SlimeConduct c && c.isStaringAt(killer, now);
                if (!staring && s.getDeltaMovement().y > 0.2) {
                    leapt.putIfAbsent(s, now);
                }
            }
            stared[0] |= pieces.stream().allMatch(s -> s.onGround()
                    && Math.abs(Mth.wrapDegrees(s.getYRot() - Math.toDegrees(bearing(s, killer)) + 90.0)) < 15.0);
            return stared[0] && leapt.size() == pieces.size() && leapt.values().stream().mapToLong(t -> t).max().orElse(0L) - leapt.values().stream().mapToLong(t -> t).min().orElse(0L) <= 2L
                    && areAllAfter(killer, pieces);
        }, () -> "stared " + stared[0] + ", leapt at " + leapt.values());
    }

    // ---- Silverfish -----------------------------------------------------------------------------------

    /** They would crawl into a floor of plain stone and be gone. */
    private static void layFloor(GameTestHelper test) {
        for (int x = 1; x <= 19; x++) {
            for (int z = 1; z <= 19; z++) {
                test.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
            }
        }
    }

    private static int alarms(Silverfish mob) {
        return Cortex.of(mob).society().conduct() instanceof SilverfishConduct c ? c.alarms() : -1;
    }

    @GameTest(template = Arena.TEMPLATE, batch = "silverfishAlarm", timeoutTicks = 200)
    public static void silverfishAlarmPropagatesToNeighbors(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        layFloor(test);
        Mob cow = a.dummy(EntityType.COW, 3.5, 7.5);
        Silverfish hurt = a.mob(EntityType.SILVERFISH, 3.5, MIDDLE);
        Silverfish near = a.mob(EntityType.SILVERFISH, 10.5, MIDDLE);
        Silverfish far = a.mob(EntityType.SILVERFISH, 17.5, MIDDLE); // out of earshot of the first
        long[] at = {-1L, -1L};
        List<Silverfish> nest = List.of(hurt, near, far);
        nest.forEach(s -> s.setNoAi(true)); // nobody strolls out of earshot, or into it, before it begins
        test.runAtTickTime(30L, () -> {
            nest.forEach(s -> s.setNoAi(false));
            Arena.strike(hurt, cow, 1.0f);
        });
        a.doneWhen(() -> {
            at[0] = at[0] < 0L && alarms(near) > 0 ? test.getTick() : at[0];
            at[1] = at[1] < 0L && alarms(far) > 0 ? test.getTick() : at[1];
            return at[0] > 0L && at[1] > at[0] && near.getTarget() == cow && far.getTarget() == cow;
        }, () -> "near at " + at[0] + ", far at " + at[1]);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "silverfishHides", timeoutTicks = 300)
    public static void loneWoundedSilverfishCreepsOutOfSight(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        layFloor(test);
        Mob cow = a.dummy(EntityType.COW, 14.5, MIDDLE);
        Silverfish mob = a.mob(EntityType.SILVERFISH, 9.5, MIDDLE);
        mob.setHealth(3.0f);
        for (int z = 9; z <= 11; z++) {
            for (int y = 2; y <= 3; y++) {
                test.setBlock(new BlockPos(6, y, z), Blocks.OBSIDIAN);
            }
        }
        test.runAtTickTime(3L, () -> mob.setTarget(cow));
        a.eachTick(() -> {
            if (Arena.isHurt(cow)) {
                test.fail("still bites");
            }
        });
        a.doneWhen(() -> test.getTick() > 25L && mob.getTarget() == null && !cow.hasLineOfSight(mob),
                () -> "target " + mob.getTarget() + ", at " + mob.position().subtract(a.at(0, 0, 0)));
    }

    // ---- The breeze -----------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "breezeBrain", timeoutTicks = 600)
    public static void breezeKeepsBrainCombatAndGazeIntact(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 600L;
        IronGolem golem = a.dummy(EntityType.IRON_GOLEM, 14.5, MIDDLE);
        Breeze breeze = a.mob(EntityType.BREEZE, 6.5, MIDDLE);
        boolean[] did = new boolean[2];
        int[] watched = new int[1];
        a.eachTick(() -> {
            did[0] |= !a.shotsOf(breeze).isEmpty();
            did[1] |= breeze.getPose() == Pose.LONG_JUMPING;
            boolean after = breeze.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == golem;
            if (after && breeze.getPose() == Pose.STANDING && Math.abs(Mth.wrapDegrees(
                    breeze.getYHeadRot() - Math.toDegrees(bearing(breeze, golem)) + 90.0)) < 25.0) {
                watched[0]++;
            }
        });
        a.doneWhen(() -> did[0] && did[1] && watched[0] >= 10,
                () -> "shot " + did[0] + ", jumped " + did[1] + ", ticks with its eyes on the other " + watched[0]);
    }
}
