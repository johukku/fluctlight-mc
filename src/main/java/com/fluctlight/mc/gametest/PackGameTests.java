package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.social.Collective;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.society.SocietyDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Wild wolves and their prey. At most nine living beings on the stage, the onlooker included: with more than eight
 * others around, links are pushed out and met anew, and everyone is busy being curious.
 */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PackGameTests {
    private static final float FULL = 0.10f;
    private static final float HUNGRY = 0.80f;
    /** By then the novelty of the place has worn off. */
    private static final long SETTLED = 100L;

    private PackGameTests() {
    }

    // ---- The cast -------------------------------------------------------------------------------------

    private static List<Wolf> wolves(Arena a, int count, float hunger) {
        List<Wolf> pack = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            pack.add(a.mob(EntityType.WOLF, 3.5, 8.5 + 2.0 * i));
        }
        pack.forEach(w -> Arena.heart(w).hunger = hunger);
        return pack;
    }

    private static boolean areTogether(List<Wolf> pack) {
        FluctlightState first = Arena.heart(pack.get(0));
        return first.allegiance.belongs()
                && pack.stream().allMatch(w -> Arena.heart(w).allegiance.sharesGroupWith(first.allegiance));
    }

    /**
     * Keeps the wolves full until they are one pack, so that none of them begins a hunt of its own before.
     *
     * @return true from the moment on at which they are hungry together
     */
    private static boolean growHungryTogether(GameTestHelper test, List<Wolf> pack, boolean[] hungry) {
        if (!hungry[0]) {
            hungry[0] = test.getTick() >= SETTLED && areTogether(pack);
            for (Wolf w : pack) {
                FluctlightState s = Arena.heart(w);
                s.hunger = hungry[0] ? HUNGRY : FULL;
                if (hungry[0]) {
                    s.c = 0.0f;
                    s.cPrev = 0.0f;
                }
            }
        }
        return hungry[0];
    }

    private static boolean isHunting(Mob wolf) {
        return Cortex.of(wolf).decision().intent == MindIntent.HUNT;
    }

    private static void assertLeftAlone(GameTestHelper test, List<Wolf> pack, List<Sheep> flock) {
        for (Sheep s : flock) {
            test.assertTrue(s.isAlive() && !Arena.isHurt(s), "a protected sheep was hurt: " + describe(test, pack, flock));
        }
        for (Wolf w : pack) {
            test.assertTrue(w.getTarget() == null && !isHunting(w), "after protected sheep: " + describe(test, pack, flock));
        }
    }

    private static String describe(GameTestHelper test, List<Wolf> pack, List<Sheep> flock) {
        StringBuilder out = new StringBuilder("tick " + test.getTick());
        for (Wolf w : pack) {
            FluctlightState s = Arena.heart(w);
            Collective group = SocietyDirector.of(test.getLevel()).groupOf(s);
            out.append("; wolf ").append(where(test, w)).append(" hunger ").append(s.hunger)
                    .append(' ').append(s.allegiance.role)
                    .append(' ').append(Cortex.of(w).decision().intent).append('/').append(Cortex.of(w).decision().reason)
                    .append(" score ").append(s.intentScore)
                    .append(group == null ? " alone" : " group " + (group.idMost & 0xFFFFL) + " of " + group.size()
                            + " hunt #" + group.hunt.number() + ' ' + group.hunt.phase(test.getLevel().getGameTime()));
        }
        for (Sheep s : flock) {
            out.append("; sheep ").append(where(test, s)).append(" hp ").append(s.getHealth())
                    .append(' ').append(Cortex.of(s).decision().reason);
        }
        return out.toString();
    }

    private static String where(GameTestHelper test, Mob mob) {
        var p = test.relativeVec(mob.position());
        return String.format("(%.1f %.1f %.1f)", p.x, p.y, p.z);
    }

    // ---- Hunger ---------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "pack_hunt", timeoutTicks = 1400)
    public static void hungryPackHuntsTogetherAndStopsAfterOneKill(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 1400L;
        List<Wolf> pack = wolves(a, 3, FULL);
        List<Sheep> flock = List.of(a.mob(EntityType.SHEEP, 15.5, 6.5), a.mob(EntityType.SHEEP, 17.5, 8.5),
                a.mob(EntityType.SHEEP, 15.5, 10.5), a.mob(EntityType.SHEEP, 17.5, 12.5), a.mob(EntityType.SHEEP, 15.5, 14.5));
        boolean[] hungry = new boolean[1];
        boolean[] drove = new boolean[1];
        boolean[] flanked = new boolean[1];
        long[] killedAt = {-1L};
        float[] left = new float[flock.size()];
        a.doneWhen(() -> {
            if (!growHungryTogether(test, pack, hungry)) {
                return false;
            }
            for (Wolf w : pack) {
                drove[0] |= Arena.heart(w).allegiance.role == CollectiveRole.VANGUARD;
                flanked[0] |= Arena.heart(w).allegiance.role == CollectiveRole.FLANKER;
            }
            long dead = flock.stream().filter(s -> !s.isAlive()).count();
            test.assertTrue(dead <= 1L, dead + " sheep died: " + describe(test, pack, flock));
            if (dead == 0L) {
                return false;
            }
            if (killedAt[0] < 0L) {
                killedAt[0] = test.getTick();
                for (int i = 0; i < left.length; i++) {
                    left[i] = flock.get(i).getHealth();
                }
                test.assertTrue(drove[0] && flanked[0], "not hunted together, drove " + drove[0] + ", flanked " + flanked[0]
                        + ": " + describe(test, pack, flock));
            }
            for (int i = 0; i < left.length; i++) {
                test.assertTrue(flock.get(i).getHealth() >= left[i], "another sheep was hurt after the kill at "
                        + killedAt[0] + ": " + describe(test, pack, flock));
            }
            for (Wolf w : pack) {
                test.assertTrue(Arena.heart(w).hunger < 0.05f, "went away hungry: " + describe(test, pack, flock));
                test.assertFalse(isHunting(w) && test.getTick() > killedAt[0] + 20L, "hunts on: " + describe(test, pack, flock));
            }
            return test.getTick() >= killedAt[0] + 300L;
        }, () -> "hungry " + hungry[0] + ", drove " + drove[0] + ", flanked " + flanked[0] + ", killed at " + killedAt[0]
                + ", " + describe(test, pack, flock));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "pack_prowl", timeoutTicks = 700)
    public static void hungryPackGoesLookingForPreyItCannotSee(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 700L;
        List<Wolf> pack = wolves(a, 2, FULL);
        boolean[] hungry = new boolean[1];
        a.doneWhen(() -> {
            if (!growHungryTogether(test, pack, hungry)) {
                for (Wolf w : pack) {
                    test.assertFalse(Cortex.of(w).decision().reason == MindReason.PROWLING, "roams on a full stomach");
                }
                return false;
            }
            return pack.stream().anyMatch(w -> Cortex.of(w).decision().reason == MindReason.PROWLING);
        }, () -> describe(test, pack, List.of()));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "pack_full", timeoutTicks = 320)
    public static void fullPackLeavesSheepAlone(GameTestHelper test) {
        Arena a = new Arena(test);
        List<Wolf> pack = wolves(a, 3, FULL);
        List<Sheep> flock = List.of(a.mob(EntityType.SHEEP, 9.5, 6.5), a.mob(EntityType.SHEEP, 10.5, 9.5),
                a.mob(EntityType.SHEEP, 10.5, 12.5), a.mob(EntityType.SHEEP, 9.5, 15.5));
        a.eachTick(() -> assertLeftAlone(test, pack, flock));
        test.runAtTickTime(300L, () -> {
            test.assertTrue(areTogether(pack), "no pack: " + describe(test, pack, flock));
            a.done();
        });
    }

    // ---- What belongs to someone ----------------------------------------------------------------------

    /** Closed on all sides; the gate is in the middle of the north side. */
    private static void buildPen(GameTestHelper test, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean side = x == x0 || x == x1;
                boolean end = z == z0 || z == z1;
                if (!side && !end) {
                    continue;
                }
                BlockPos at = new BlockPos(x, Arena.GROUND, z);
                if (z == z0 && x == (x0 + x1) / 2) {
                    test.setBlock(at, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH));
                } else {
                    test.setBlock(at, Blocks.OAK_FENCE.defaultBlockState()
                            .setValue(FenceBlock.WEST, end && x > x0).setValue(FenceBlock.EAST, end && x < x1)
                            .setValue(FenceBlock.NORTH, side && z > z0).setValue(FenceBlock.SOUTH, side && z < z1));
                }
            }
        }
    }

    private static Sheep named(Arena a, double x, double z) {
        Sheep sheep = a.mob(EntityType.SHEEP, x, z);
        sheep.setCustomName(Component.literal("Dolly"));
        return sheep;
    }

    private static Sheep leashed(Arena a, int x, int z) {
        BlockPos post = new BlockPos(x, Arena.GROUND, z);
        a.test.setBlock(post, Blocks.OAK_FENCE);
        Sheep sheep = a.mob(EntityType.SHEEP, x + 1.5, z + 0.5);
        sheep.setLeashedTo(LeashFenceKnotEntity.getOrCreateKnot(a.level, a.test.absolutePos(post)), true);
        return sheep;
    }

    @GameTest(template = Arena.TEMPLATE, batch = "pack_protected", timeoutTicks = 420)
    public static void protectedSheepAreNeverHunted(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 420L;
        buildPen(test, 12, 8, 16, 12);
        List<Wolf> pack = wolves(a, 3, HUNGRY);
        Sheep onLeash = leashed(a, 9, 17);
        Sheep inLove = a.mob(EntityType.SHEEP, 10.5, 5.5);
        inLove.setInLove(null); // for 600 ticks; nobody else is, so nothing comes of it
        List<Sheep> flock = List.of(named(a, 9.5, 2.5), onLeash, inLove,
                a.mob(EntityType.SHEEP, 13.8, 10.5), a.mob(EntityType.SHEEP, 15.2, 10.5));
        a.eachTick(() -> {
            assertLeftAlone(test, pack, flock);
            test.assertTrue(onLeash.isLeashed() && inLove.isInLove(), "the test itself is broken: leash or love is over");
        });
        test.runAtTickTime(400L, () -> {
            test.assertTrue(areTogether(pack) && pack.stream().allMatch(w -> Arena.heart(w).hunger >= HUNGRY),
                    "no hungry pack: " + describe(test, pack, flock));
            a.done();
        });
    }

    /** The pen is much closer to the wolves: animals they may not have must not keep them from the one they may. */
    @GameTest(template = Arena.TEMPLATE, batch = "pack_free_one", timeoutTicks = 1000)
    public static void onlyTheSheepNobodyKeepsIsTaken(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 1000L;
        buildPen(test, 6, 8, 10, 12);
        List<Wolf> pack = wolves(a, 3, FULL);
        Sheep onLeash = leashed(a, 9, 17);
        Sheep free = a.mob(EntityType.SHEEP, 17.5, 10.5);
        List<Sheep> kept = List.of(named(a, 9.5, 2.5), onLeash,
                a.mob(EntityType.SHEEP, 7.8, 10.5), a.mob(EntityType.SHEEP, 9.2, 10.5));
        List<Sheep> all = new ArrayList<>(kept);
        all.add(free);
        boolean[] hungry = new boolean[1];
        a.doneWhen(() -> {
            test.assertTrue(onLeash.isLeashed(), "the test itself is broken: the leash is off");
            for (Sheep s : kept) {
                test.assertTrue(s.isAlive() && !Arena.isHurt(s), "a protected sheep was hurt: " + describe(test, pack, all));
            }
            return growHungryTogether(test, pack, hungry) && !free.isAlive();
        }, () -> "hungry " + hungry[0] + ", the free sheep (the last one) lives: " + describe(test, pack, all));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "pack_last_pair", timeoutTicks = 320)
    public static void lastPairIsSpared(GameTestHelper test) {
        Arena a = new Arena(test);
        List<Wolf> pack = wolves(a, 3, HUNGRY);
        List<Sheep> flock = List.of(a.mob(EntityType.SHEEP, 11.5, 8.5), a.mob(EntityType.SHEEP, 11.5, 12.5));
        a.eachTick(() -> assertLeftAlone(test, pack, flock));
        test.runAtTickTime(300L, () -> {
            test.assertTrue(areTogether(pack), "no pack: " + describe(test, pack, flock));
            a.done();
        });
    }

    // ---- Pets -----------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "pack_pet", timeoutTicks = 320)
    public static void tamedWolfStaysOutOfThePack(GameTestHelper test) {
        Arena a = new Arena(test);
        List<Wolf> wild = wolves(a, 2, HUNGRY);
        Wolf pet = a.mob(EntityType.WOLF, 5.5, 9.5);
        pet.setTame(true, true);
        pet.setOwnerUUID(a.level.players().get(0).getUUID());
        Arena.heart(pet).hunger = 0.90f;
        List<Sheep> flock = List.of(a.mob(EntityType.SHEEP, 13.5, 7.5), a.mob(EntityType.SHEEP, 14.5, 9.5),
                a.mob(EntityType.SHEEP, 14.5, 11.5), a.mob(EntityType.SHEEP, 13.5, 13.5));
        List<Wolf> all = new ArrayList<>(wild);
        all.add(pet);
        a.eachTick(() -> {
            test.assertFalse(Arena.heart(pet).allegiance.belongs(), "the pet (the last wolf) joined: " + describe(test, all, flock));
            test.assertTrue(pet.getTarget() == null && !isHunting(pet), "the pet (the last wolf) hunts: " + describe(test, all, flock));
            for (Sheep s : flock) {
                test.assertFalse(s.getLastHurtByMob() == pet, "the pet bit a sheep: " + describe(test, all, flock));
            }
        });
        test.runAtTickTime(300L, () -> {
            test.assertTrue(areTogether(wild), "the wild ones are no pack: " + describe(test, all, flock));
            a.done();
        });
    }
}
