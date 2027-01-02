package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.society.Dissent;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Where there is one floor above the other, everybody stays on their own. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RoofAndDeckGameTests {
    /** The lower side of the deck, and the feet of whoever walks on top of it. */
    private static final int DECK = 7;
    private static final int ON_DECK = DECK + 1;
    private static final double LANE = 10.5;

    private RoofAndDeckGameTests() {
    }

    /** A bridge from one side of the stage to the other. */
    private static Arena bridge(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 100L;
        for (int x = 1; x < 20; x++) {
            for (int z = 6; z < 15; z++) {
                test.setBlock(x, DECK, z, Blocks.STONE_BRICKS);
            }
        }
        return a;
    }

    /** Bold, and of another opinion; it is night. */
    private static Villager dissenter(Arena a, double x, double y) {
        Villager v = a.mob(EntityType.VILLAGER, x, LANE);
        Arena.heart(v).initTemperament(0.95f, 0.5f, 0.2f, 0.9f);
        v.setNoAi(true);
        Vec3 at = a.at(x, y, LANE);
        v.moveTo(at.x, at.y, at.z);
        return v;
    }

    /** @return where it wants to go, in the heights of the stage */
    private static BlockPos goes(Arena a, Villager v) {
        v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        Dissent.live(a.level, v, NationId.CANDELIS, NationId.ORDVARG, v.position(), a.at(200.0, Arena.GROUND, LANE), a.level.getGameTime());
        a.test.assertTrue(v.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET), "does not go anywhere");
        BlockPos to = v.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElseThrow().getTarget().currentBlockPosition();
        int top = a.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to.getX(), to.getZ());
        // The stage has a lid as well, so the height map may be even further off
        BlockPos corner = a.test.absolutePos(BlockPos.ZERO);
        a.test.assertTrue(top - corner.getY() >= ON_DECK, "no roof there, the test would show nothing");
        // relativePos turns the other two axes around
        return to.subtract(corner);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "roof_dissenter", timeoutTicks = 100)
    public static void dissenterUnderABridgeStaysUnderIt(GameTestHelper test) {
        Arena a = bridge(test);
        test.setDayTime(14_000);
        Villager below = dissenter(a, 3.5, Arena.GROUND);
        BlockPos to = goes(a, below);
        test.assertValueEqual(to.getY(), Arena.GROUND, "height of the way below the bridge");
        test.assertValueEqual(to.getX(), 17, "a full stretch");

        // A house in the way: neither onto its roof nor onto the bridge, but up to its wall
        for (int y = Arena.GROUND; y < Arena.GROUND + 3; y++) {
            for (int x = 15; x < 19; x++) {
                for (int z = 8; z < 13; z++) {
                    test.setBlock(x, y, z, Blocks.STONE_BRICKS);
                }
            }
        }
        to = goes(a, below);
        test.assertValueEqual(to.getY(), Arena.GROUND, "height of the way with a house in it");
        test.assertValueEqual(to.getX(), 14, "up to the wall");

        // Right in front of it: behind it or around it, but not onto it
        below.moveTo(a.at(5.5, Arena.GROUND, LANE));
        for (int z = 6; z < 15; z++) {
            for (int y = Arena.GROUND; y < Arena.GROUND + 3; y++) {
                test.setBlock(7, y, z, Blocks.STONE_BRICKS);
            }
        }
        test.assertValueEqual(goes(a, below).getY(), Arena.GROUND, "height of the way behind a wall");
        below.discard();

        // And whoever walks on top of the bridge does not jump off
        Villager above = dissenter(a, 3.5, ON_DECK);
        test.assertValueEqual(goes(a, above).getY(), ON_DECK, "height of the way on the bridge");
        a.done();
    }

    @GameTest(template = Arena.TEMPLATE, batch = "roof_lift_out", timeoutTicks = 100)
    public static void whoeverIsStuckInAPierComesOutBelowTheRoof(GameTestHelper test) {
        Arena a = bridge(test);
        Villager v = dissenter(a, LANE, Arena.GROUND);
        test.assertFalse(SafeGround.liftOut(a.level, v), "was not stuck");
        test.assertValueEqual(v.blockPosition().getY(), a.test.absolutePos(new BlockPos(0, Arena.GROUND, 0)).getY(), "moved all the same");
        for (int y = Arena.GROUND; y < Arena.GROUND + 2; y++) {
            test.setBlock(10, y, 10, Blocks.STONE_BRICKS);
        }
        test.assertTrue(SafeGround.liftOut(a.level, v), "was stuck");
        test.assertValueEqual(test.relativePos(v.blockPosition()).getY(), Arena.GROUND + 2, "on top of the block, below the bridge");
        test.assertTrue(a.level.noCollision(v), "still stuck");

        // Nothing free between the floor and the deck: then over the top, and not into the ground
        v.moveTo(a.at(LANE, Arena.GROUND, LANE));
        for (int y = Arena.GROUND; y < DECK; y++) {
            test.setBlock(10, y, 10, Blocks.STONE_BRICKS);
        }
        test.assertTrue(SafeGround.liftOut(a.level, v), "was stuck again");
        test.assertValueEqual(test.relativePos(v.blockPosition()).getY(), ON_DECK, "on the bridge");
        a.done();
    }
}
