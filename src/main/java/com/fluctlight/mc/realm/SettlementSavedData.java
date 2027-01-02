package com.fluctlight.mc.realm;

import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.RealmAtlas;
import com.fluctlight.mc.core.realm.SettlementMind;
import com.fluctlight.mc.entity.legion.BannerStandEntity;
import com.fluctlight.mc.world.frontier.FrontierWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * All villages of a dimension that somebody has ever come across. Written together with the world, and only if one of
 * them has really changed. No group of living beings has a say in what stands here: a village whose people are all in
 * chunks that nobody has loaded is still the same village, with the same grudges.
 */
public final class SettlementSavedData extends SavedData {
    private static final String NAME = "flickermark_settlements";
    private static final Factory<SettlementSavedData> FACTORY = new Factory<>(SettlementSavedData::new, SettlementSavedData::load);
    /** Two villages are never closer than this: whatever is found in between belongs to the one that is known. */
    static final double APART = 96.0;

    private final Map<Long, Settlement> settlements = new LinkedHashMap<>();

    public static SettlementSavedData of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public Collection<Settlement> all() {
        return Collections.unmodifiableCollection(settlements.values());
    }

    /** @return null if there is none with this id */
    public Settlement get(long id) {
        return settlements.get(id);
    }

    /** The nearest one whose middle is within this distance on the map, or null. */
    public Settlement nearest(Vec3 at, double within) {
        Settlement best = null;
        double nearest = within * within;
        for (Settlement s : settlements.values()) {
            double d = s.distanceSq(at);
            if (d <= nearest) {
                nearest = d;
                best = s;
            }
        }
        return best;
    }

    /** The village this place is in, or null. */
    public Settlement at(Vec3 at) {
        Settlement near = nearest(at, Settlement.RADIUS);
        return near != null && near.contains(at) ? near : null;
    }

    /** Somebody has come across a village. If it is one that is known already, nothing happens. */
    public Settlement found(ServerLevel level, BlockPos center) {
        Settlement known = nearest(Vec3.atCenterOf(center), APART);
        if (known != null) {
            return known;
        }
        RealmSavedData realm = RealmSavedData.of(level);
        long id = RealmAtlas.settlementId(level.getSeed(), center.getX(), center.getY(), center.getZ());
        NationId homeland = FrontierWorld.isFreeVillage(level, center) ? NationId.NONE : realm.atlas().homelandOf(realm.atlas().shireAt(center.getX(), center.getZ()));
        return found(level, center, homeland,
                0.45f + 0.25f * share(id, 1), 0.35f + 0.40f * share(id, 2));
    }

    /** One with a history of its own: for tests, and for whoever sets a stage. */
    public Settlement found(ServerLevel level, BlockPos center, NationId nation, float lambda, float will) {
        long id = RealmAtlas.settlementId(level.getSeed(), center.getX(), center.getY(), center.getZ());
        Settlement s = new Settlement(center, SettlementMind.found(id, nation, lambda, will, RealmSavedData.of(level).dayAt(center)));
        settlements.put(id, s);
        setDirty();
        return s;
    }

    private static float share(long id, int salt) {
        return Math.floorMod(id >>> 8 * salt, 256L) / 255.0f;
    }

    /** Takes a village out of the book, and its mast out of the world. */
    public void forget(ServerLevel level, long id) {
        Settlement gone = settlements.remove(id);
        if (gone != null) {
            if (gone.stand != null && level.getEntity(gone.stand) instanceof BannerStandEntity stand) {
                stand.discard();
            }
            setDirty();
        }
    }

    // ---- One mast for each village --------------------------------------------------------------------

    /** Whether this is the mast that the book knows. Older ones that turn up again are not. */
    public boolean admits(long settlement, UUID stand, int count) {
        Settlement s = settlements.get(settlement);
        return s != null && stand.equals(s.stand) && count == s.standCount;
    }

    /** From now on this one counts, and none before it. @return the number it has to carry */
    int enlist(Settlement s, UUID stand, BlockPos at) {
        s.stand = stand;
        s.standAt = at.immutable();
        setDirty();
        return ++s.standCount;
    }

    // ---- In and out of the world ----------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Settlement s : settlements.values()) {
            list.add(SettlementNbt.write(s, registries));
        }
        tag.put("Settlements", list);
        return tag;
    }

    public static SettlementSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        SettlementSavedData data = new SettlementSavedData();
        for (Tag t : tag.getList("Settlements", Tag.TAG_COMPOUND)) {
            Settlement s = SettlementNbt.read((CompoundTag) t, registries);
            if (s != null) {
                data.settlements.put(s.id(), s);
            }
        }
        return data;
    }
}
