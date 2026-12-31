package com.fluctlight.mc.realm;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.MarchClock;
import com.fluctlight.mc.core.realm.RealmAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * What is not in the {@link RealmAtlas} because it cannot be worked out from the seed alone: the time of every march
 * somebody has been to, and which of its shires the sea covers. A march nobody has seen takes up no room here.
 */
public final class RealmSavedData extends SavedData {
    private static final String NAME = "flickermark_realm";
    private static final int SEA_LEVEL = 63;
    /** So many shires are looked at in one tick, so that a march is awake after six. */
    static final int LOOKS_PER_TICK = 24;

    /** One march that somebody has been to. */
    static final class March {
        final MarchClock clock;
        /** One bit for each shire that lies in the sea. */
        final long[] sea;
        /** How many shires have been looked at. */
        int looked;

        March(MarchClock clock, long[] sea, int looked) {
            this.clock = clock;
            this.sea = sea;
            this.looked = looked;
        }

        boolean isSurveyed() {
            return looked >= RealmAtlas.SHIRES_IN_MARCH;
        }
    }

    private final Map<Long, March> marches = new HashMap<>();
    private RealmAtlas atlas;

    public static RealmSavedData of(ServerLevel level) {
        RealmSavedData data = level.getDataStorage().computeIfAbsent(new Factory<>(RealmSavedData::new, RealmSavedData::load), NAME);
        if (data.atlas == null) {
            data.atlas = new RealmAtlas(level.getSeed());
        }
        return data;
    }

    public RealmAtlas atlas() {
        return atlas;
    }

    /** Whose land this is. What lies in the sea, as far as anybody has looked, is nobody's. */
    public NationId homelandOf(long shire) {
        March march = marches.get(RealmAtlas.marchOf(shire));
        int index = RealmAtlas.indexInMarch(shire);
        return march != null && (march.sea[index >> 6] >>> (index & 63) & 1L) != 0L ? NationId.NONE : atlas.homelandOf(shire);
    }

    long marchAt(BlockPos at) {
        return RealmAtlas.marchOf(atlas.shireAt(at.getX(), at.getZ()));
    }

    March march(long march) {
        return marches.computeIfAbsent(march, m -> new March(new MarchClock(), new long[3], 0));
    }

    Map<Long, March> marches() {
        return marches;
    }

    /** The day it is there. Days on which nobody was there do not count. */
    public int dayAt(BlockPos at) {
        March march = marches.get(marchAt(at));
        return march == null ? 0 : march.clock.day();
    }

    public int surveyed(BlockPos at) {
        March march = marches.get(marchAt(at));
        return march == null ? 0 : march.looked;
    }

    /** Asks the noise what grows in the middle of some more shires. No chunk is made or loaded for that. */
    void survey(ServerLevel level, long id, March march) {
        BiomeSource biomes = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        int until = Math.min(RealmAtlas.SHIRES_IN_MARCH, march.looked + LOOKS_PER_TICK);
        for (; march.looked < until; march.looked++) {
            long shire = RealmAtlas.shireOfMarch(id, march.looked);
            int x = QuartPos.fromBlock((int) atlas.centerX(RealmAtlas.shireX(shire), RealmAtlas.shireZ(shire)));
            int z = QuartPos.fromBlock((int) atlas.centerZ(RealmAtlas.shireX(shire), RealmAtlas.shireZ(shire)));
            if (biomes.getNoiseBiome(x, QuartPos.fromBlock(SEA_LEVEL), z, sampler).is(BiomeTags.IS_OCEAN)) {
                march.sea[march.looked >> 6] |= 1L << (march.looked & 63);
            }
        }
        if (march.isSurveyed()) {
            setDirty();
        }
    }

    // ---- In and out of the world ----------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        marches.forEach((id, march) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("March", id);
            entry.putInt("Day", march.clock.day());
            entry.putLong("Ticks", march.clock.ticks());
            if (march.isSurveyed()) {
                entry.putLongArray("Sea", march.sea);
            }
            list.add(entry);
        });
        tag.put("Marches", list);
        return tag;
    }

    static RealmSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        RealmSavedData data = new RealmSavedData();
        for (Tag t : tag.getList("Marches", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            long[] sea = entry.getLongArray("Sea");
            boolean whole = sea.length == 3;
            data.marches.put(entry.getLong("March"), new March(new MarchClock(entry.getInt("Day"), entry.getLong("Ticks")),
                    whole ? sea : new long[3], whole ? RealmAtlas.SHIRES_IN_MARCH : 0));
        }
        return data;
    }
}
