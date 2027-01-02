package com.fluctlight.mc.world.frontier;

import com.fluctlight.mc.core.frontier.FrontierGround;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.List;
import java.util.stream.Stream;

/**
 * {@code flickermark:frontier}: seven bands from west to east, so that the light changes slowly while one crosses the
 * gorge; and beyond the settled land what grows in any other world, mild in the west and cold in the east.
 */
public final class FrontierBiomeSource extends BiomeSource {
    /** Where one band ends and the next one begins. */
    public static final int[] EDGES = {-96, -58, -19, 19, 58, 96};
    private static final Codec<List<Holder<Biome>>> BIOMES = Biome.CODEC.listOf(1, 16);
    public static final MapCodec<FrontierBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.listOf(EDGES.length + 1, EDGES.length + 1).fieldOf("bands").forGetter(s -> s.bands),
            BIOMES.fieldOf("west").forGetter(s -> s.west),
            BIOMES.fieldOf("east").forGetter(s -> s.east)).apply(i, FrontierBiomeSource::new));

    private final List<Holder<Biome>> bands;
    private final List<Holder<Biome>> west;
    private final List<Holder<Biome>> east;

    private FrontierBiomeSource(List<Holder<Biome>> bands, List<Holder<Biome>> west, List<Holder<Biome>> east) {
        this.bands = bands;
        this.west = west;
        this.east = east;
    }

    public static int bandAt(double x) {
        int i = 0;
        while (i < EDGES.length && x >= EDGES[i]) {
            i++;
        }
        return i;
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int x = QuartPos.toBlock(quartX) + 2;
        int z = QuartPos.toBlock(quartZ) + 2;
        double at = x - FrontierGround.course(z);
        int band = bandAt(at);
        if (FrontierGround.isSettled(x, z) || band > 0 && band < EDGES.length || Math.abs(at) < FrontierGround.RIM + 40) {
            return bands.get(band);
        }
        List<Holder<Biome>> wild = band == 0 ? west : east;
        Climate.TargetPoint climate = sampler.sample(quartX, 0, quartZ);
        double warm = Climate.unquantizeCoord(climate.temperature()) + 0.5 * Climate.unquantizeCoord(climate.humidity());
        return wild.get(Math.max(0, Math.min(wild.size() - 1, (int) ((warm + 0.9) / 1.8 * wild.size()))));
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(bands, west, east).flatMap(List::stream);
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }
}
