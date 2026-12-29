package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.mind.DyadAct;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Spider jockeys: two hearts, one pair of legs. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RidingGameTests {
    private RidingGameTests() {
    }

    private record Jockey(Mob rider, Mob mount) {
        DyadAct act() {
            return Cortex.of(rider).riding().act();
        }

        boolean together() {
            return rider.getVehicle() == mount;
        }
    }

    private static String describe(GameTestHelper test, Mob mob) {
        return test.relativeVec(mob.position()) + " with " + mob.getHealth() + " health"
                + (mob.isRemoved() ? ", removed: " + mob.getRemovalReason() : "");
    }

    private static Jockey jockey(Arena a, double x, double z, float mountToRider, float riderToMount) {
        Mob mount = a.mob(EntityType.SPIDER, x, z);
        Mob rider = a.mob(EntityType.SKELETON, x, z);
        rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        a.test.assertTrue(rider.startRiding(mount), "could not mount");
        Arena.inject(mount, rider, mountToRider);
        Arena.inject(rider, mount, riderToMount);
        return new Jockey(rider, mount);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "jockey_unison", timeoutTicks = 500)
    public static void friendsCircleAndShootAsOne(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        Jockey j = jockey(a, 4.5, 10.5, 0.70f, 0.70f);
        Mob foe = a.dummy(EntityType.HUSK, 14.5, 10.5);
        Arena.inject(j.rider, foe, -0.85f);
        double startZ = j.mount.getZ();
        double[] sideways = new double[1];
        boolean[] shot = new boolean[1];
        a.eachTick(() -> {
            test.assertTrue(j.together(), "friends parted");
            sideways[0] = Math.max(sideways[0], Math.abs(j.mount.getZ() - startZ));
            shot[0] |= !a.shotsOf(j.rider).isEmpty();
        });
        a.doneWhen(() -> shot[0] && sideways[0] > 1.0 && Arena.isHurt(foe) && j.act() == DyadAct.FIGHT_FOR_RIDER,
                () -> "act " + j.act() + ", shot " + shot[0] + ", sideways " + sideways[0]);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "jockey_refusal", timeoutTicks = 300)
    public static void theMountRefusesToHelpShootItsFriend(GameTestHelper test) {
        Arena a = new Arena(test);
        Jockey j = jockey(a, 4.5, 10.5, 0.20f, 0.20f);
        Mob loved = a.dummy(EntityType.HUSK, 13.5, 10.5);
        Arena.inject(j.mount, loved, 0.85f);
        Arena.inject(j.rider, loved, -0.85f);
        int[] refused = new int[1];
        a.eachTick(() -> {
            test.assertTrue(a.shotsOf(j.rider).isEmpty(), "shot the mount's friend");
            if (j.act() == DyadAct.REFUSE) {
                refused[0]++;
                test.assertFalse(refused[0] > 2 && j.rider.isUsingItem(), "bow still drawn");
            }
        });
        test.runAtTickTime(200L, () -> {
            test.assertTrue(refused[0] >= 100, "refused only for " + refused[0] + " ticks, now " + j.act());
            test.assertTrue(j.together(), "a refusal is no reason to part");
            test.assertFalse(Arena.isHurt(loved), "friend was hurt");
            a.done();
        });
    }

    @GameTest(template = Arena.TEMPLATE, batch = "jockey_parting", timeoutTicks = 300)
    public static void hatredThrowsTheRiderOffUnharmed(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        // The rider's love does not make up for the mount's hatred
        Jockey j = jockey(a, 10.5, 10.5, -0.85f, 0.90f);
        boolean[] warned = new boolean[1];
        long[] parted = {-1L};
        a.eachTick(() -> {
            warned[0] |= j.act() == DyadAct.WARN;
            if (parted[0] < 0L && !j.together()) {
                parted[0] = test.getTick();
                test.assertTrue(parted[0] >= 60L, "without patience: tick " + parted[0]);
                test.assertTrue(warned[0], "without a warning");
            }
            if (parted[0] >= 0L && test.getTick() == parted[0] + 20L) {
                test.assertFalse(Arena.isHurt(j.rider), "the fall or the mount hurt the rider");
                test.assertTrue(j.rider.onGround(), "the rider has not landed");
                test.assertFalse(j.rider.startRiding(j.mount), "back on at once");
                a.done();
            }
        });
        test.runAtTickTime(299L, () -> test.fail("still riding: " + j.act()));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "jockey_fire", timeoutTicks = 300)
    public static void nobodyIsThrownIntoTheFire(GameTestHelper test) {
        Arena a = new Arena(test);
        for (int x = 0; x < 21; x++) {
            for (int z = 0; z < 21; z++) {
                if (Math.abs(x - 10) > 1 || Math.abs(z - 10) > 1) {
                    test.setBlock(new BlockPos(x, Arena.GROUND - 1, z), Blocks.MAGMA_BLOCK);
                }
            }
        }
        Jockey j = jockey(a, 10.5, 10.5, -0.85f, 0.0f);
        boolean[] refused = new boolean[1];
        a.eachTick(() -> {
            refused[0] |= j.act() == DyadAct.REFUSE;
            test.assertTrue(j.together(), "thrown off onto magma: rider " + describe(test, j.rider) + ", mount "
                    + describe(test, j.mount) + ", act " + j.act());
        });
        test.runAtTickTime(200L, () -> {
            test.assertTrue(refused[0], "never refused: " + j.act());
            a.done();
        });
    }
}
