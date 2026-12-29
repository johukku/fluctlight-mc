package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.ai.body.CortexHost;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.mind.Startle;
import com.fluctlight.mc.core.mind.StrikeRhythm;
import com.fluctlight.mc.core.social.AidPolicy;
import com.fluctlight.mc.core.social.SoulSurge;
import com.fluctlight.mc.entity.TossedItem;
import com.fluctlight.mc.society.SocialLife;
import com.fluctlight.mc.society.VillageToss;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * How bodies move, and what villagers throw. The monsters are husks: they do not burn, and in most tests they only
 * stand there, so that whatever happens is the doing of the others.
 */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UnderworldMotionAndTossGameTests {
    private static final double MIDDLE = 10.5;
    /** Villagers are awake and have no work yet. */
    private static final int MORNING = 500;

    private UnderworldMotionAndTossGameTests() {
    }

    // ---- Helpers --------------------------------------------------------------------------------------

    private static List<TossedItem> tosses(Arena a) {
        return a.level.getEntitiesOfClass(TossedItem.class, a.test.getBounds().inflate(4.0), t -> !t.isRemoved());
    }

    private static List<ItemEntity> onTheFloor(Arena a) {
        return a.level.getEntitiesOfClass(ItemEntity.class, a.test.getBounds().inflate(4.0), i -> !i.isRemoved());
    }

    private static int breadOnTheFloor(Arena a) {
        return onTheFloor(a).stream().filter(i -> i.getItem().is(Items.BREAD)).mapToInt(i -> i.getItem().getCount()).sum();
    }

    private static int breadOf(Villager v) {
        return v.getInventory().countItem(Items.BREAD);
    }

    private static boolean remembers(Mob mob, FactType type) {
        FluctlightState s = Arena.heart(mob);
        for (int i = 0; i < s.factCount; i++) {
            if (s.factTypes[i] == type.id()) {
                return true;
            }
        }
        return false;
    }

    private static Villager villager(Arena a, double x, double z, float boldness, float warmth) {
        Villager v = a.mob(EntityType.VILLAGER, x, z);
        Arena.heart(v).initTemperament(boldness, warmth, 0.2f, 0.5f);
        return v;
    }

    private static void put(Arena a, Mob mob, double x, double z) {
        mob.getNavigation().stop();
        mob.setDeltaMovement(Vec3.ZERO);
        mob.moveTo(a.at(x, Arena.GROUND, z));
    }

    private static void face(Mob mob, float yaw) {
        mob.setYRot(yaw);
        mob.yRotO = yaw;
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    private static float yawTo(Mob from, double x, double z) {
        return (float) (Mth.atan2(z - from.getZ(), x - from.getX()) * Mth.RAD_TO_DEG) - 90.0f;
    }

    private static float off(float yaw, float wanted) {
        return Math.abs(Mth.degreesDifference(yaw, wanted));
    }

    private static String where(Arena a, Mob mob) {
        Vec3 p = a.test.relativeVec(mob.position());
        var d = Cortex.of(mob).decision();
        return String.format("%s (%.1f %.1f %.1f) %s/%s", mob.getType().toShortString(), p.x, p.y, p.z, d.intent, d.reason);
    }

    // ---- Throwing -------------------------------------------------------------------------------------

    /** As brave and warm-hearted as they come, and still it runs first and throws from afar. */
    @GameTest(template = Arena.TEMPLATE, batch = "toss_flee_first", timeoutTicks = 500)
    public static void villagerFleesBeforeThrowingWhenClose(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        test.setDayTime(MORNING);
        Husk husk = a.dummy(EntityType.HUSK, 4.5, MIDDLE);
        Villager victim = a.dummy(EntityType.VILLAGER, 4.5, 15.5);
        Villager brave = villager(a, 7.5, MIDDLE, 0.95f, 0.95f);
        Arena.inject(brave, victim, 0.9f);
        FluctlightState heart = Arena.heart(brave);
        heart.activeCmd = IntentCommand.PROTECT_ALLY.id();
        heart.targetUuidMost = victim.getUUID().getMostSignificantBits();
        heart.targetUuidLeast = victim.getUUID().getLeastSignificantBits();
        heart.cmdExpiryTick = a.level.getGameTime() + 500L;
        husk.setTarget(victim);
        double start = brave.distanceTo(husk);
        Set<Integer> thrown = new HashSet<>();
        a.doneWhen(() -> {
            test.assertFalse(Cortex.of(brave).decision().engage, "charged to protect someone");
            double d = brave.distanceTo(husk);
            for (TossedItem t : tosses(a)) {
                if (t.getOwner() == brave && thrown.add(t.getId())) {
                    test.assertTrue(d >= AidPolicy.NEAR - 0.6, "threw something from " + d + " blocks away: " + where(a, brave));
                }
            }
            if (d < AidPolicy.NEAR_IN_COVER) {
                test.assertTrue(brave.getMainHandItem().isEmpty(), "prepares to throw with the monster before it");
            }
            test.assertTrue(husk.getTarget() == victim, "drew the monster onto itself");
            return !thrown.isEmpty() && d > start + 2.0;
        }, () -> "thrown " + thrown.size() + ", distance " + brave.distanceTo(husk) + " after " + start + ", step "
                + SocialLife.of(brave).toss().step() + ", " + where(a, brave));
    }

    /** What the villager had is in its bag, on the floor or eaten at every moment. */
    @GameTest(template = Arena.TEMPLATE, batch = "toss_care", timeoutTicks = 900)
    public static void villagerCareTossConservesInventory(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 900L;
        test.setDayTime(MORNING);
        // Between two villagers: one meal, which heals, and not one more than it can spare
        Villager nurse = a.dummy(EntityType.VILLAGER, 3.5, 17.5);
        Villager patient = a.dummy(EntityType.VILLAGER, 5.5, 17.5);
        patient.setHealth(50.0f);
        Arena.inject(nurse, patient, 0.7f);
        nurse.getInventory().addItem(new ItemStack(Items.BREAD, 4));
        test.assertValueEqual(VillageToss.foodPoints(nurse), 16, "food points of four loaves");
        test.assertTrue(VillageToss.feed(a.level, nurse, patient, a.level.getGameTime()), "did not share");
        test.assertValueEqual(breadOf(nurse), 3, "bread after one meal");
        test.assertValueEqual(patient.getHealth(), 52.0f, "health after one meal");
        test.assertTrue(remembers(nurse, FactType.LENT_A_HAND), "helped and does not remember");

        test.assertFalse(VillageToss.feed(a.level, nurse, patient, a.level.getGameTime()), "spent the reserve");
        nurse.setVillagerData(nurse.getVillagerData().setProfession(VillagerProfession.FARMER));
        nurse.getInventory().addItem(new ItemStack(Items.POTATO));
        test.assertFalse(VillageToss.feed(a.level, nurse, patient, a.level.getGameTime()), "spent the seed potato");
        nurse.getInventory().addItem(new ItemStack(Items.POTATO));
        test.assertTrue(VillageToss.feed(a.level, nurse, patient, a.level.getGameTime()), "kept surplus crops");
        test.assertValueEqual(VillageToss.foodPoints(nurse), 13, "food and seed remaining");

        // To a player: the real thing, for this player alone
        ServerPlayer player = a.level.players().get(0);
        player.setGameMode(GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(6);
        Vec3 seat = a.at(MIDDLE, Arena.GROUND, MIDDLE);
        player.moveTo(seat.x, seat.y, seat.z);
        int loaves = 5;
        Villager[] giver = {villager(a, MIDDLE, 6.5, 0.6f, 0.95f)};
        giver[0].getInventory().addItem(new ItemStack(Items.BREAD, loaves));
        long[] peekAt = {-1L};
        boolean[] given = new boolean[1];
        long[] diedAt = {-1L};
        a.doneWhen(() -> {
            Villager v = giver[0];
            if (diedAt[0] >= 0L) {
                test.assertValueEqual(breadOnTheFloor(a), 0, "bread dropped by one that died with it in hand");
                return test.getTick() - diedAt[0] > 30L;
            }
            if (test.getTick() % 20L == 0L) {
                Arena.inject(v, player, 0.7f);
                if (SocialLife.of(v).toss().step() == VillageToss.Step.ESCAPE && v.distanceTo(player) > 5.5) {
                    put(a, v, MIDDLE, 6.5);
                }
            }
            test.assertValueEqual(breadOf(v) + breadOnTheFloor(a), loaves, "loaves in all, in its bag and on the floor");
            test.assertTrue(breadOf(v) * 4 >= AidPolicy.RESERVE_POINTS, "gave away what it needs itself");
            boolean preparing = SocialLife.of(v).toss().step() == VillageToss.Step.PEEK;
            if (preparing) {
                if (peekAt[0] < 0L) {
                    peekAt[0] = test.getTick();
                    CompoundTag saved = v.saveWithoutId(new CompoundTag());
                    test.assertTrue(saved.getList("HandItems", Tag.TAG_COMPOUND).getCompound(0).isEmpty(), "saved a second loaf");
                }
                test.assertValueEqual(((CortexHost) v).fluctlight$handDropChance(), 0.0f, "preview drop chance");
                test.assertFalse(v.getMainHandItem().isEmpty(), "nothing to see while it prepares");
            }
            if (!given[0]) {
                List<ItemEntity> gifts = onTheFloor(a);
                if (preparing) {
                    test.assertTrue(gifts.isEmpty() && breadOf(v) == loaves, "paid before it threw");
                }
                if (!gifts.isEmpty()) {
                    test.assertTrue(peekAt[0] >= 0, "threw without a sign");
                    test.assertValueEqual(test.getTick() - peekAt[0], AidPolicy.PEEK, "time showing the bread");
                    test.assertTrue(v.getMainHandItem().isEmpty(), "still showing the bread");
                    test.assertValueEqual(SocialLife.of(v).toss().step(), VillageToss.Step.TOSS, "release tick");
                    test.assertValueEqual(gifts.get(0).getTarget(), player.getUUID(), "whom the bread is for");
                    given[0] = true;
                    v.discard();
                    gifts.forEach(ItemEntity::discard);
                    // The next one will not live to throw it
                    giver[0] = villager(a, MIDDLE, 6.5, 0.6f, 0.95f);
                    giver[0].getInventory().addItem(new ItemStack(Items.BREAD, loaves));
                    Arena.inject(giver[0], player, 0.7f);
                }
                return false;
            }
            if (preparing) {
                v.hurt(v.damageSources().playerAttack(player), 1000.0f);
                test.assertFalse(v.isAlive(), "survived");
                test.assertTrue(v.getMainHandItem().isEmpty(), "kept a preview on death");
                diedAt[0] = test.getTick();
            }
            return false;
        }, () -> "peeked at " + peekAt[0] + ", given " + given[0] + ", died " + diedAt[0] + ", step "
                + SocialLife.of(giver[0]).toss().step() + ", lambda " + Arena.lambda(giver[0], player) + ", " + where(a, giver[0]));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "toss_harmless", timeoutTicks = 200)
    public static void tossedPotatoDrawsNoAngerAndRingsNoBell(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        Villager thrower = a.dummy(EntityType.VILLAGER, 4.5, MIDDLE);
        Villager victim = a.dummy(EntityType.VILLAGER, 11.5, 15.5);
        Husk husk = a.dummy(EntityType.HUSK, 11.5, MIDDLE);
        husk.setTarget(victim);
        BlockPos bell = new BlockPos(6, Arena.GROUND, 4);
        BlockPos pot = new BlockPos(6, Arena.GROUND, 7);
        test.setBlock(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.FACING, Direction.EAST));
        test.setBlock(pot, Blocks.DECORATED_POT);
        BellBlockEntity ringer = test.getBlockEntity(bell);
        int[] dazed = new int[1];
        double pace = husk.getAttributeValue(Attributes.MOVEMENT_SPEED);
        TossedItem[] atBlock = new TossedItem[1];
        a.eachTick(() -> {
            long t = test.getTick();
            long now = a.level.getGameTime();
            if (BodyController.of(husk).isDazed(now)) {
                dazed[0]++;
                test.assertTrue(Math.abs(husk.getAttributeValue(Attributes.MOVEMENT_SPEED) / pace - 0.5) < 1e-5,
                        "wrong slow during distraction");
            }
            test.assertTrue(husk.getTarget() == victim, "changed its target");
            test.assertTrue(husk.getLastHurtByMob() == null && husk.getLastDamageSource() == null, "took it for an attack");
            test.assertFalse(Arena.isHurt(husk), "was hurt by a potato");
            test.assertTrue(onTheFloor(a).isEmpty(), "a potato that is there for good");
            if (t < 70L) {
                test.assertFalse(ringer.shaking, "rang the bell");
            }
            if (t == 5L) {
                test.assertTrue(toss(a, thrower, husk) != null, "threw nothing");
            } else if (t == 35L) {
                test.assertValueEqual((long) dazed[0], AidPolicy.DAZE, "ticks of distraction");
                test.assertTrue(Math.abs(husk.getAttributeValue(Attributes.MOVEMENT_SPEED) - pace) < 1e-6, "slow remains");
                test.assertFalse(BodyController.of(husk).daze(0, 0, 0, now), "immune monster was distracted again");
                test.assertTrue(remembers(thrower, FactType.LENT_A_HAND), "successful distraction forgotten");
                test.assertTrue(tosses(a).isEmpty(), "still in the air");
                atBlock[0] = aimAt(a, toss(a, thrower, husk), bell);
            } else if (t == 50L) {
                test.assertTrue(atBlock[0].isRemoved(), "went through the bell");
                atBlock[0] = aimAt(a, toss(a, thrower, husk), pot);
            } else if (t == 65L) {
                test.assertTrue(atBlock[0].isRemoved(), "went through the pot");
                test.assertBlockPresent(Blocks.DECORATED_POT, pot);
            } else if (t == 70L) {
                // The same throw with snow does ring it: so the bell was really hit before
                Snowball snow = new Snowball(a.level, thrower);
                a.level.addFreshEntity(snow);
                launch(a, snow, bell);
            } else if (t == 80L) {
                test.assertTrue(ringer.shaking, "the bell cannot be rung this way at all");
                a.done();
            }
        });
    }

    private static TossedItem toss(Arena a, LivingEntity thrower, LivingEntity foe) {
        return TossedItem.toss(a.level, thrower, foe, new ItemStack(Items.POTATO));
    }

    private static TossedItem aimAt(Arena a, TossedItem item, BlockPos block) {
        a.test.assertTrue(item != null, "threw nothing");
        launch(a, item, block);
        return item;
    }

    /** From two blocks before the middle of a block straight into it. */
    private static void launch(Arena a, Projectile p, BlockPos block) {
        Vec3 from = a.at(block.getX() - 1.5, block.getY() + 0.45, block.getZ() + 0.5);
        p.setPos(from);
        p.setDeltaMovement(a.at(block.getX() - 0.7, block.getY() + 0.5, block.getZ() + 0.5).subtract(from));
    }

    /** Five villagers throw whatever they may, from all sides: the monster is annoyed and still arrives. */
    @GameTest(template = Arena.TEMPLATE, batch = "toss_no_stunlock", timeoutTicks = 400)
    public static void fiveVillagersCannotStunlockZombie(GameTestHelper test) {
        Arena a = new Arena(test);
        List<Villager> five = new ArrayList<>();
        for (double x : new double[]{6.5, 10.5, 14.5}) {
            five.add(a.dummy(EntityType.VILLAGER, x, 5.5));
        }
        five.add(a.dummy(EntityType.VILLAGER, 8.5, 15.5));
        five.add(a.dummy(EntityType.VILLAGER, 12.5, 15.5));
        Pig goal = a.dummy(EntityType.PIG, 19.0, MIDDLE);
        long walk = 100L;
        Husk[] husk = new Husk[1];
        double[] from = new double[1];
        double[] undisturbed = new double[1];
        int[] thrown = new int[1];
        int[] dazed = new int[1];
        a.eachTick(() -> {
            long t = test.getTick();
            if (t == 5L || t == 160L) {
                if (husk[0] != null) {
                    husk[0].discard();
                }
                husk[0] = a.mob(EntityType.HUSK, 3.0, MIDDLE);
                husk[0].targetSelector.removeAllGoals(g -> true);
                // Compare two uninterrupted vanilla pursuits. Curiosity about the onlooker would redirect one
                // independently of the throws.
                husk[0].goalSelector.removeAllGoals(g -> !(g instanceof ZombieAttackGoal));
            }
            if (husk[0] == null) {
                return;
            }
            if (husk[0].getTarget() != goal) {
                test.assertTrue(husk[0].getTarget() == null, "goes for " + husk[0].getTarget());
                husk[0].setTarget(goal);
            }
            // ZombieAttackGoal may take 20 ticks to retry a path after spawning in midair.
            if (t == 35L || t == 190L) {
                test.assertFalse(husk[0].getNavigation().isDone(), "pursuit did not start");
                from[0] = husk[0].distanceTo(goal);
            } else if (t == 35L + walk) {
                undisturbed[0] = from[0] - husk[0].distanceTo(goal);
                test.assertTrue(undisturbed[0] > 6.0, "does not even walk by itself: " + undisturbed[0]);
            } else if (t > 190L && t <= 190L + walk) {
                long now = a.level.getGameTime();
                for (int i = 0; i < five.size(); i++) {
                    if (toss(a, five.get((int) ((t + i) % five.size())), husk[0]) != null) {
                        thrown[0]++;
                    }
                }
                dazed[0] += BodyController.of(husk[0]).isDazed(now) ? 1 : 0;
                test.assertFalse(husk[0].getNavigation().isDone() && husk[0].distanceTo(goal) > 3.0, "its way was taken from it");
                if (t == 190L + walk) {
                    double gone = from[0] - husk[0].distanceTo(goal);
                    test.assertTrue(thrown[0] >= 5 && dazed[0] > 0, "nothing hit it: " + thrown[0] + " thrown, " + dazed[0] + " ticks dazed");
                    test.assertTrue(dazed[0] <= 2 * (AidPolicy.DAZE + 1), "dazed for " + dazed[0] + " of " + walk + " ticks");
                    test.assertTrue(gone >= 0.75 * undisturbed[0], "held up: " + gone + " instead of " + undisturbed[0] + " blocks");
                    a.done();
                }
            }
        });
    }

    // ---- Motion ---------------------------------------------------------------------------------------

    /** A neck that is not rusty, and a fright that shows after a human moment, not at once and not after a second. */
    @GameTest(template = Arena.TEMPLATE, batch = "motion_reflex", timeoutTicks = 300)
    public static void brainVillagerTurns180QuicklyAndReflexWakesFast(GameTestHelper test) {
        Arena a = new Arena(test);
        test.setDayTime(MORNING);
        ServerPlayer player = a.level.players().get(0);
        Villager villager = villager(a, 7.5, 5.5, 0.7f, 0.4f);
        double cx = 14.5;
        double cz = 14.5;
        List<Cow> cows = new ArrayList<>();
        int herdSize = 8;
        for (int i = 0; i < herdSize; i++) {
            double angle = Math.PI * 2.0 * i / herdSize;
            Cow cow = a.mob(EntityType.COW, cx + 4.0 * Math.cos(angle), cz + 4.0 * Math.sin(angle));
            Arena.heart(cow).initTemperament(0.1f, 0.4f, (float) i / (herdSize - 1), 0.5f);
            cows.add(cow);
        }
        long turnAt = 45L;
        long appearsAt = 70L;
        long[] reacted = new long[cows.size()];
        float[] atFirst = new float[1];
        a.eachTick(() -> {
            long t = test.getTick();
            long now = a.level.getGameTime();
            if (t <= turnAt + 8L) {
                villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                villager.getNavigation().stop();
            }
            if (t <= turnAt) {
                put(a, villager, 7.5, 5.5);
                face(villager, yawTo(villager, player.getX(), player.getZ()) + 180.0f);
            }
            if (t == turnAt) {
                test.assertTrue(Cortex.of(villager).governs(), "nobody at home in " + where(a, villager));
                atFirst[0] = off(villager.getYHeadRot(), yawTo(villager, player.getX(), player.getZ()));
                test.assertTrue(atFirst[0] > 170.0f, "does not look away");
                Cortex.of(villager).onStartle(Startle.BOLD, player, now + 60L, 0.0, 0.0, 0.0, now);
            } else if (t == turnAt + 8L) {
                test.assertTrue(Cortex.of(villager).decision().reason == MindReason.WEAPON_BOLD, "not startled: " + where(a, villager));
                float left = off(villager.getYHeadRot(), yawTo(villager, player.getX(), player.getZ()));
                test.assertTrue(left <= 12.0f, "still " + left + " degrees to go after 8 ticks");
            }
            if (t < appearsAt) {
                for (int i = 0; i < cows.size(); i++) {
                    double angle = Math.PI * 2.0 * i / herdSize;
                    put(a, cows.get(i), cx + 4.0 * Math.cos(angle), cz + 4.0 * Math.sin(angle));
                }
            } else if (t == appearsAt) {
                Husk husk = a.dummy(EntityType.HUSK, cx, cz);
                for (Cow cow : cows) {
                    test.assertTrue(Cortex.of(cow).governs(), "nobody at home in " + where(a, cow));
                    // What the next observation step would bring, up to twenty ticks later
                    Cortex.of(cow).notice(List.of(husk), now);
                }
            } else {
                boolean allReacted = true;
                Set<Long> different = new HashSet<>();
                for (int i = 0; i < cows.size(); i++) {
                    if (reacted[i] == 0L && Cortex.of(cows.get(i)).decision().reason == MindReason.FEAR) {
                        reacted[i] = now - Cortex.of(cows.get(i)).threatSeenAt();
                        test.assertTrue(reacted[i] <= 8L, "late reflex after " + reacted[i] + " ticks");
                        test.assertTrue(reacted[i] >= 3L, "reacts like a machine, after " + reacted[i] + " ticks");
                    }
                    test.assertTrue(reacted[i] != 0L || t - appearsAt < 16L, "has not noticed after 16 ticks: " + where(a, cows.get(i)));
                    allReacted &= reacted[i] != 0L;
                    different.add(reacted[i]);
                }
                if (!allReacted) {
                    return;
                }
                test.assertTrue(different.size() > 1, "all of them at the same moment");
                a.done();
            }
        });
    }

    /** Steps aside with its eyes on the other, and shows a blow before it lands. */
    @GameTest(template = Arena.TEMPLATE, batch = "motion_footwork", timeoutTicks = 300)
    public static void sidleFacesOpponentAndStrikeHasWindup(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        Pig foe = a.dummy(EntityType.PIG, MIDDLE, 14.5);
        Husk fighter = a.mob(EntityType.HUSK, MIDDLE, 10.5);
        // Nobody at home: only what the test asks of the body
        fighter.goalSelector.removeAllGoals(g -> true);
        fighter.targetSelector.removeAllGoals(g -> true);
        BodyController body = BodyController.of(fighter);
        Vec3 aside = a.at(MIDDLE + 2.0, Arena.GROUND, 10.5);
        boolean[] arrived = new boolean[1];
        int[] windup = new int[1];
        boolean[] swung = new boolean[1];
        List<Long> hits = new ArrayList<>();
        float[] health = {foe.getHealth()};
        a.eachTick(() -> {
            long t = test.getTick();
            long now = a.level.getGameTime();
            if (t < 10L) {
                face(fighter, yawTo(fighter, foe.getX(), foe.getZ()));
                return;
            }
            if (t < 70L) {
                double dx = aside.x - fighter.getX();
                double dz = aside.z - fighter.getZ();
                arrived[0] |= dx * dx + dz * dz < 0.5 * 0.5;
                if (!arrived[0]) {
                    body.sidle(aside.x, aside.z, foe, 1.0, now);
                    float off = off(fighter.getYRot(), yawTo(fighter, foe.getX(), foe.getZ()));
                    test.assertTrue(off < 25.0f, "turned " + off + " degrees away from its opponent: " + where(a, fighter));
                }
                return;
            }
            if (t == 70L) {
                test.assertTrue(arrived[0], "did not get there: " + where(a, fighter));
                test.assertFalse(Arena.isHurt(foe), "hurt already");
                put(a, fighter, MIDDLE, 13.2);
                face(fighter, yawTo(fighter, foe.getX(), foe.getZ()));
                return;
            }
            body.strike(foe, now);
            swung[0] |= fighter.swinging;
            if (hits.isEmpty() && body.strikePhase(now) == StrikeRhythm.Phase.WINDUP) {
                windup[0]++;
                test.assertFalse(Arena.isHurt(foe), "hurt before the blow");
            }
            if (foe.getHealth() < health[0]) {
                health[0] = foe.getHealth();
                hits.add(t);
                test.assertValueEqual((long) windup[0], StrikeRhythm.WINDUP, "warning before first blow");
                test.assertTrue(swung[0], "struck without moving an arm");
            }
            if (hits.size() == 3) {
                for (int i = 1; i < hits.size(); i++) {
                    long pause = hits.get(i) - hits.get(i - 1);
                    test.assertTrue(pause >= 20L && pause <= 26L, "strikes every " + pause + " ticks");
                }
                a.done();
            }
        });
        test.runAtTickTime(a.timeout - 1L, () -> test.fail("arrived " + arrived[0] + ", wind-up " + windup[0] + ", hits " + hits));
    }

    // ---- The heart ------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "soul_surge", timeoutTicks = 400)
    public static void soulSurgeTriggersBrieflyOnHeroicBond(GameTestHelper test) {
        Arena a = new Arena(test);
        Pig dear = a.dummy(EntityType.PIG, MIDDLE, MIDDLE);
        Husk brute = a.dummy(EntityType.HUSK, 13.5, MIDDLE);
        Cow friend = a.mob(EntityType.COW, 8.5, 7.5);
        Cow stranger = a.mob(EntityType.COW, 8.5, 13.5);
        long strikeAt = 50L;
        double[] pace = new double[2];
        int[] burning = new int[1];
        a.eachTick(() -> {
            long t = test.getTick();
            long now = a.level.getGameTime();
            SoulSurge surge = Cortex.of(friend).surge();
            if (t < strikeAt) {
                test.assertFalse(surge.isBurning(now), "for no reason");
                put(a, friend, 8.5, 7.5);
                put(a, stranger, 8.5, 13.5);
                return;
            }
            if (t == strikeAt) {
                pace[0] = friend.getAttributeValue(Attributes.MOVEMENT_SPEED);
                pace[1] = friend.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
                Arena.inject(friend, dear, 0.7f);
                Arena.inject(stranger, dear, 0.1f);
                Arena.heart(friend).stigmaLevel = 0;
                Arena.heart(stranger).stigmaLevel = 0;
                Arena.strike(dear, brute, 4.0f);
            }
            test.assertFalse(Cortex.of(stranger).surge().isBurning(now), "someone who hardly knows them");
            test.assertFalse(Cortex.of(dear).surge().isBurning(now), "the victim itself");
            double speed = friend.getAttributeValue(Attributes.MOVEMENT_SPEED);
            if (surge.isBurning(now)) {
                burning[0]++;
                if (burning[0] > 1) {
                    test.assertTrue(Math.abs(speed / pace[0] - 1.18) < 0.005, "pace times " + speed / pace[0]);
                    test.assertTrue(friend.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) <= pace[1] + SoulSurge.STEADFAST + 1e-3, "a rock");
                }
            }
            if (t == strikeAt + 5L) {
                test.assertTrue(surge.isBurning(now), "left them cold: " + where(a, friend) + ", lambda " + Arena.lambda(friend, dear));
            }
            if (t == strikeAt + SoulSurge.DURATION + 5L) {
                test.assertFalse(surge.isBurning(now), "does not end");
                test.assertTrue(burning[0] >= SoulSurge.DURATION - 3 && burning[0] <= SoulSurge.DURATION + 1, "lasted " + burning[0]);
                test.assertTrue(Math.abs(speed - pace[0]) < 1e-6
                        && Math.abs(friend.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - pace[1]) < 1e-6, "something of it stays");
                burning[0] = 0;
            }
            // Again and again, and long before it has recovered
            if (t == strikeAt + SoulSurge.DURATION + 10L || t == strikeAt + SoulSurge.DURATION + 40L) {
                put(a, friend, 8.5, 7.5);
                Arena.inject(friend, dear, 0.7f);
                Arena.strike(dear, brute, 4.0f);
            }
            if (t == strikeAt + SoulSurge.DURATION + 70L) {
                test.assertValueEqual(burning[0], 0, "ticks of a second surge");
                a.done();
            }
        });
    }
}
