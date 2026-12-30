package com.fluctlight.mc.entity.legion;

import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightMath;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** How a battlefield gets onto white cloth, and how rain and rivers take it off again. For the eye only. */
final class Weathering {
    /** Ticks between two looks. */
    static final long INTERVAL = 20L;

    private static final float PER_BLOCK = 0.0006f;
    private static final double BLOCKS_AT_MOST = 12.0;
    private static final float FIGHTING = 0.0025f;
    /** Whoever is worn out no longer steps around the puddles. */
    private static final float EXHAUSTED = 0.003f;
    private static final float IN_THE_SADDLE = 0.5f;
    private static final float RAIN = 0.02f;
    private static final float RIVER = 0.12f;

    private Weathering() {
    }

    /**
     * @param moved blocks covered since the last look
     * @return the new level, 0 to 1
     */
    static float step(Mob body, float level, double moved, boolean fighting) {
        Entity feet = body.getRootVehicle();
        if (feet.isInWater()) {
            return FluctlightMath.clamp01(level - RIVER);
        }
        if (body.isInWaterOrRain()) {
            return FluctlightMath.clamp01(level - RAIN);
        }
        if (!feet.onGround() || !isSoil(feet.level().getBlockState(feet.getOnPos()))) {
            return level;
        }
        float gain = PER_BLOCK * (float) Math.min(moved, BLOCKS_AT_MOST) + (fighting ? FIGHTING : 0.0f);
        if (gain > 0.0f) {
            gain += EXHAUSTED * FluctlightMath.clamp01(body.getData(FluctlightAttachments.FLUCTLIGHT).x);
        }
        return FluctlightMath.clamp01(level + (feet == body ? gain : gain * IN_THE_SADDLE));
    }

    private static boolean isSoil(BlockState ground) {
        return ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.SOUL_SPEED_BLOCKS)
                || ground.is(Blocks.GRAVEL) || ground.is(Blocks.FARMLAND) || ground.is(Blocks.DIRT_PATH) || ground.is(Blocks.CLAY);
    }
}
