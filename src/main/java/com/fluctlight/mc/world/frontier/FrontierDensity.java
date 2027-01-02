package com.fluctlight.mc.world.frontier;

import com.fluctlight.mc.core.frontier.FrontierGround;
import com.fluctlight.mc.core.frontier.FrontierPlan;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code flickermark:frontier_land}: how far below the surface of the frontier a block is, more than 0 for land. With
 * it in the noise settings the game itself knows the gorge: water, caves, ores, the surface and every question for a
 * height go by it.
 *
 * @param hills what this world has in store beyond the settled land; the seed reaches it when the noises are bound
 */
public final class FrontierDensity implements DensityFunction.SimpleFunction {
    public static final MapCodec<FrontierDensity> DATA = DensityFunction.HOLDER_HELPER_CODEC.fieldOf("hills").xmap(FrontierDensity::new, d -> d.hills);
    private static final KeyDispatchDataCodec<FrontierDensity> CODEC = KeyDispatchDataCodec.of(DATA);
    private static final double MOST = 1024.0;

    /** What was found out about one column. Never changes, so it does not matter which thread leaves it here. */
    private record Column(int x, int z, int height) {
    }

    private final DensityFunction hills;
    private final Column[] known = new Column[256];

    private FrontierDensity(DensityFunction hills) {
        this.hills = hills;
    }

    @Override
    public double compute(FunctionContext context) {
        int x = context.blockX();
        int z = context.blockZ();
        int slot = (x & 15) << 4 | z & 15;
        Column c = known[slot];
        if (c == null || c.x != x || c.z != z) {
            double h = FrontierGround.isSettled(x, z) ? 0.0 : Math.max(-1.0, Math.min(1.0, hills.compute(new SinglePointContext(x, 0, z))));
            c = new Column(x, z, FrontierPlan.get().ground().surface(x, z, h));
            known[slot] = c;
        }
        return c.height - context.blockY() - 0.5;
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new FrontierDensity(hills.mapAll(visitor)));
    }

    @Override
    public double minValue() {
        return -MOST;
    }

    @Override
    public double maxValue() {
        return MOST;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
