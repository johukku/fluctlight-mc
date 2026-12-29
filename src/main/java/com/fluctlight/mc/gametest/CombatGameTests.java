package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.FireLane;
import com.fluctlight.mc.core.mind.TacticalMind;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;

/** Fights that Fluctlight starts, in a real world. Every test has its own batch: the tick budgets are global. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CombatGameTests {
    private CombatGameTests() {
    }

    private static <E extends Mob> E archer(Arena a, EntityType<E> type, double x, double z) {
        E mob = a.mob(type, x, z);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        return mob;
    }

    // ---- Real weapons ---------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "archers", timeoutTicks = 400)
    public static void skeletonShootsAnotherSkeleton(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob shooter = archer(a, EntityType.SKELETON, 4.5, 10.5);
        Mob victim = a.dummy(EntityType.SKELETON, 15.5, 10.5);
        Arena.inject(shooter, victim, -0.85f);
        boolean[] drew = new boolean[1];
        boolean[] shot = new boolean[1];
        a.eachTick(() -> {
            drew[0] |= shooter.isUsingItem() && shooter.getTicksUsingItem() >= 15;
            for (Projectile p : a.shotsOf(shooter)) {
                test.assertTrue(p instanceof AbstractArrow, "a skeleton shoots arrows");
                test.assertTrue(drew[0], "the bow was never drawn");
                shot[0] = true;
            }
        });
        a.doneWhen(() -> shot[0] && Arena.isHurt(victim) && Arena.heart(shooter).harmedCount > 0,
                () -> "drew " + drew[0] + ", shot " + shot[0] + ", victim " + victim.getHealth()
                        + ", command " + Arena.heart(shooter).command());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "bogged", timeoutTicks = 400)
    public static void boggedKeepsItsOwnSlowPace(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob shooter = archer(a, EntityType.BOGGED, 4.5, 10.5);
        Mob victim = a.dummy(EntityType.HUSK, 13.5, 10.5);
        Arena.inject(shooter, victim, -0.85f);
        Set<Integer> seen = new HashSet<>();
        long[] first = {-1L};
        a.eachTick(() -> {
            for (Projectile p : a.shotsOf(shooter)) {
                if (seen.add(p.getId())) {
                    if (first[0] >= 0L) {
                        long pause = test.getTick() - first[0];
                        test.assertTrue(pause >= 90L, "shot again after only " + pause + " ticks");
                        a.done();
                        return;
                    }
                    first[0] = test.getTick();
                }
            }
        });
    }

    @GameTest(template = Arena.TEMPLATE, batch = "unarmed", timeoutTicks = 400)
    public static void skeletonWithoutABowFightsWithItsHands(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob fighter = a.mob(EntityType.SKELETON, 5.5, 10.5);
        fighter.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        Mob victim = a.dummy(EntityType.HUSK, 13.5, 10.5);
        Arena.inject(fighter, victim, -0.85f);
        a.eachTick(() -> test.assertTrue(a.shotsOf(fighter).isEmpty(), "shot without a bow"));
        a.doneWhen(() -> Arena.isHurt(victim), () -> "distance " + fighter.distanceTo(victim));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "pillager", timeoutTicks = 400)
    public static void pillagerLoadsAndFiresItsCrossbow(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob shooter = a.mob(EntityType.PILLAGER, 5.5, 10.5);
        shooter.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        Mob victim = a.dummy(EntityType.HUSK, 13.5, 10.5);
        Arena.inject(shooter, victim, -0.85f);
        a.doneWhen(() -> Arena.isHurt(victim) && Arena.heart(shooter).harmedCount > 0, () -> "victim " + victim.getHealth());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "witch", timeoutTicks = 500)
    public static void witchNeverHealsTheRaiderSheHates(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        Mob witch = a.mob(EntityType.WITCH, 6.5, 10.5);
        Mob raider = a.dummy(EntityType.VINDICATOR, 13.5, 10.5);
        Arena.inject(witch, raider, -0.85f);
        a.eachTick(() -> test.assertFalse(raider.hasEffect(MobEffects.REGENERATION), "healed its enemy"));
        a.doneWhen(() -> raider.getHealth() <= raider.getMaxHealth() - 8.0f, () -> "raider " + raider.getHealth());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "snow_golem", timeoutTicks = 400)
    public static void snowGolemThrowsSnowballs(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob golem = a.mob(EntityType.SNOW_GOLEM, 5.5, 10.5);
        Mob victim = a.dummy(EntityType.COW, 13.5, 10.5);
        Arena.inject(golem, victim, -0.85f);
        a.doneWhen(() -> a.shotsOf(golem).stream().anyMatch(p -> p instanceof Snowball),
                () -> "command " + Arena.heart(golem).command());
    }

    // ---- Friends in the way ---------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "friend_in_lane", timeoutTicks = 500)
    public static void archerStepsAsideForAFriend(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        Mob shooter = archer(a, EntityType.SKELETON, 4.5, 10.5);
        Mob friend = a.dummy(EntityType.COW, 9.5, 10.5);
        Mob victim = a.dummy(EntityType.HUSK, 15.5, 10.5);
        Arena.inject(shooter, victim, -0.85f);
        Arena.inject(shooter, friend, 0.60f);
        boolean[] held = new boolean[1];
        boolean[] stepped = new boolean[1];
        Set<Integer> seen = new HashSet<>();
        a.eachTick(() -> {
            held[0] |= Arena.combat(shooter).isHoldingFire();
            stepped[0] |= Arena.combat(shooter).isMakingRoom();
            test.assertFalse(Arena.isHurt(friend), "hit a friend");
            for (Projectile p : a.shotsOf(shooter)) {
                if (seen.add(p.getId())) {
                    test.assertFalse(FireLane.isBlockedBy(shooter.getX(), shooter.getEyeY(), shooter.getZ(),
                            victim.getX(), victim.getY(0.5), victim.getZ(),
                            friend.getX(), friend.getY(), friend.getY() + friend.getBbHeight(), friend.getZ()),
                            "shot past a friend in the lane");
                }
            }
        });
        a.doneWhen(() -> held[0] && stepped[0] && !seen.isEmpty() && Arena.isHurt(victim),
                () -> "held " + held[0] + ", stepped " + stepped[0] + ", shots " + seen.size());
    }

    // ---- From an injected feeling to a fight ----------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "malice", timeoutTicks = 300)
    public static void maliceEngagesSomeoneUnhurt(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        Mob hater = a.mob(EntityType.ZOMBIE, 7.5, 10.5);
        // Six blocks: where stalkers used to stop and stare
        Mob victim = a.dummy(EntityType.HUSK, 13.5, 10.5);
        Arena.inject(hater, victim, -0.85f);
        a.doneWhen(() -> Arena.isHurt(victim) && victim.getLastHurtByMob() == hater && Arena.heart(hater).harmedCount > 0,
                () -> "command " + Arena.heart(hater).command() + ", distance " + hater.distanceTo(victim));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "grudge", timeoutTicks = 500)
    public static void aMilderGrudgeWatchesButNotForever(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        Mob hater = a.mob(EntityType.ZOMBIE, 4.5, 10.5);
        Mob victim = a.dummy(EntityType.HUSK, 16.5, 10.5);
        // Someone broken once before acts on a grudge that others would keep to themselves
        Arena.heart(hater).fractureCount = 1;
        long[] since = {-1L};
        a.eachTick(() -> {
            Arena.inject(hater, victim, -0.58f); // learning may move a feeling; this is about one of this size
            if (since[0] < 0L && hater.distanceTo(victim) <= 7.0) {
                since[0] = test.getTick();
            }
        });
        a.doneWhen(() -> {
            if (!Arena.isHurt(victim)) {
                return false;
            }
            test.assertTrue(since[0] >= 0L && test.getTick() - since[0] >= 50L, "did not watch first");
            return true;
        }, () -> "command " + Arena.heart(hater).command() + ", distance " + hater.distanceTo(victim));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "empathy", timeoutTicks = 300)
    public static void empathyProtectsAHostileMobFromItsAttacker(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        Mob guard = a.mob(EntityType.ZOMBIE, 6.5, 10.5);
        Mob ward = a.dummy(EntityType.STRAY, 11.5, 10.5);
        Mob attacker = a.dummy(EntityType.HUSK, 13.5, 10.5);
        Arena.inject(guard, ward, 0.85f);
        test.runAtTickTime(40L, () -> {
            test.assertFalse(Arena.isHurt(attacker), "attacked before anything happened");
            Arena.strike(ward, attacker, 1.0f);
        });
        boolean[] called = new boolean[1];
        a.eachTick(() -> called[0] |= Arena.wants(guard, IntentCommand.PROTECT_ALLY, ward));
        a.doneWhen(() -> called[0] && attacker.getLastHurtByMob() == guard && Arena.isHurt(attacker)
                        && Arena.heart(guard).helpedCount > 0,
                () -> "called " + called[0] + ", command " + Arena.heart(guard).command());
    }

    // ---- Creepers -------------------------------------------------------------------------------------

    private static final int[][] DIRT = {{9, 8}, {9, 12}, {11, 8}, {11, 12}, {12, 10}, {13, 9}, {13, 11}};

    private static void plantDirt(GameTestHelper test) {
        for (int[] p : DIRT) {
            test.setBlock(new BlockPos(p[0], Arena.GROUND, p[1]), Blocks.DIRT);
            test.setBlock(new BlockPos(p[0], Arena.GROUND + 1, p[1]), Blocks.DIRT);
        }
    }

    private static int brokenBlocks(GameTestHelper test) {
        int broken = 0;
        for (int[] p : DIRT) {
            for (int dy = 0; dy < 2; dy++) {
                broken += test.getBlockState(new BlockPos(p[0], Arena.GROUND + dy, p[1])).is(Blocks.DIRT) ? 0 : 1;
            }
        }
        for (int x = 0; x < 21; x++) {
            for (int z = 0; z < 21; z++) {
                broken += test.getBlockState(new BlockPos(x, Arena.GROUND - 1, z)).is(Blocks.STONE) ? 0 : 1;
            }
        }
        return broken;
    }

    @GameTest(template = Arena.TEMPLATE, batch = "creeper_malice", timeoutTicks = 400)
    public static void aCreepersMaliceBreaksNoBlocks(GameTestHelper test) {
        Arena a = new Arena(test);
        plantDirt(test);
        Creeper creeper = a.mob(EntityType.CREEPER, 4.5, 10.5);
        Mob victim = a.dummy(EntityType.HUSK, 10.5, 10.5);
        Arena.inject(creeper, victim, -0.85f);
        a.doneWhen(() -> {
            if (!creeper.isRemoved()) {
                return false;
            }
            test.assertTrue(Arena.isHurt(victim), "the creeper is gone, but not in an explosion");
            test.assertValueEqual(brokenBlocks(test), 0, "broken blocks");
            return true;
        }, () -> "swell " + creeper.getSwelling(1.0f) + ", command " + Arena.heart(creeper).command());
    }

    /** The control: the same place does break when a player lights the fuse. */
    @GameTest(template = Arena.TEMPLATE, batch = "creeper_ignited", timeoutTicks = 200)
    public static void aCreeperLitByAPlayerStaysVanilla(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        plantDirt(test);
        Creeper creeper = a.mob(EntityType.CREEPER, 10.5, 10.5);
        creeper.ignite();
        a.doneWhen(() -> creeper.isRemoved() && brokenBlocks(test) > 0, () -> "broken " + brokenBlocks(test));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "creeper_guard", timeoutTicks = 300)
    public static void aCreepersEmptyBiteIsNoRescue(GameTestHelper test) {
        Arena a = new Arena(test);
        Creeper creeper = a.mob(EntityType.CREEPER, 8.5, 10.5);
        Mob ward = a.dummy(EntityType.STRAY, 10.5, 10.5);
        Mob attacker = a.dummy(EntityType.HUSK, 12.0, 10.5);
        Arena.inject(creeper, ward, 0.85f);
        boolean[] near = new boolean[1];
        a.eachTick(() -> {
            if (test.getTick() % 40L == 20L) {
                Arena.strike(ward, attacker, 1.0f);
            }
            near[0] |= Arena.wants(creeper, IntentCommand.PROTECT_ALLY, ward) && creeper.isWithinMeleeAttackRange(attacker);
            test.assertFalse(creeper.isRemoved(), "exploded next to its friend");
            test.assertValueEqual(Arena.heart(creeper).helpedCount, 0, "rescues without any effect");
        });
        test.runAtTickTime(280L, () -> {
            test.assertTrue(near[0], "never came near the attacker");
            a.done();
        });
    }

    // ---- Who saw it -----------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "witness", timeoutTicks = 300)
    public static void onlyTheWitnessBlamesTheAttacker(GameTestHelper test) {
        Arena a = new Arena(test);
        // A wall across the arena; the third one stands behind it, well within earshot
        for (int z = 0; z < 21; z++) {
            for (int y = Arena.GROUND; y < 9; y++) {
                test.setBlock(new BlockPos(13, y, z), Blocks.STONE);
            }
        }
        Mob ward = a.dummy(EntityType.STRAY, 9.5, 10.5);
        Mob attacker = a.dummy(EntityType.HUSK, 11.0, 10.5);
        Mob witness = a.dummy(EntityType.ZOMBIE, 7.5, 7.5);
        Mob behindWall = a.dummy(EntityType.ZOMBIE, 16.5, 10.5);
        Arena.inject(witness, ward, 0.80f);
        Arena.inject(behindWall, ward, 0.80f);
        float[] before = new float[2];
        test.runAtTickTime(60L, () -> {
            before[0] = Arena.lambda(witness, attacker);
            before[1] = Arena.lambda(behindWall, attacker);
            Arena.strike(ward, attacker, 4.0f);
        });
        boolean[] worried = new boolean[1];
        a.eachTick(() -> worried[0] |= Arena.wants(behindWall, IntentCommand.PROTECT_ALLY, ward));
        test.runAtTickTime(160L, () -> {
            float seen = Arena.lambda(witness, attacker);
            float unseen = Arena.lambda(behindWall, attacker);
            test.assertTrue(seen < before[0] - 0.02f, "the witness does not mind: " + before[0] + " -> " + seen);
            test.assertTrue(unseen >= before[1] - 1e-3f, "blamed through a wall: " + before[1] + " -> " + unseen);
            test.assertTrue(worried[0], "did not even hear its friend cry");
            a.done();
        });
    }

    // ---- Tactics --------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "pincer", timeoutTicks = 400)
    public static void theSecondAttackerComesFromAnotherSide(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob first = a.mob(EntityType.ZOMBIE, 8.5, 10.5);
        Mob second = a.mob(EntityType.ZOMBIE, 4.5, 10.5);
        Mob victim = a.dummy(EntityType.HUSK, 11.5, 10.5);
        Arena.inject(first, victim, -0.85f);
        Arena.inject(first, second, 0.60f);
        Arena.inject(second, first, 0.60f);
        test.runAtTickTime(20L, () -> Arena.inject(second, victim, -0.85f));
        double[] widest = new double[1];
        a.eachTick(() -> {
            if (Arena.combat(first).isFighting(victim, a.level.getGameTime()) && second.distanceTo(victim) < 4.5) {
                widest[0] = Math.max(widest[0], angleBetween(first, second, victim));
            }
        });
        a.doneWhen(() -> widest[0] >= 80.0 && Arena.heart(second).harmedCount > 0,
                () -> "widest angle " + widest[0] + ", hits " + Arena.heart(second).harmedCount);
    }

    private static double angleBetween(LivingEntity a, LivingEntity b, LivingEntity center) {
        return Math.toDegrees(Math.abs(TacticalMind.wrap(
                TacticalMind.angleTo(center.getX(), center.getZ(), a.getX(), a.getZ())
                        - TacticalMind.angleTo(center.getX(), center.getZ(), b.getX(), b.getZ()))));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "protector", timeoutTicks = 300)
    public static void theTimidRunBehindTheirProtector(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        Mob timid = a.mob(EntityType.ZOMBIE, 8.5, 6.5);
        Arena.heart(timid).initTemperament(0.1f, 0.4f, 0.2f, 0.5f);
        Mob threat = a.dummy(EntityType.HUSK, 5.5, 6.5);
        Mob golem = a.dummy(EntityType.IRON_GOLEM, 9.5, 15.5);
        Arena.inject(timid, golem, 0.70f);
        test.runAtTickTime(20L, () -> {
            timid.setHealth(4.0f);
            Arena.strike(timid, threat, 1.0f);
        });
        a.doneWhen(() -> Arena.heart(timid).command() == IntentCommand.FLEE && timid.distanceTo(golem) < 4.0
                        && timid.distanceTo(threat) > golem.distanceTo(threat),
                () -> "command " + Arena.heart(timid).command() + ", to golem " + timid.distanceTo(golem));
    }
}
