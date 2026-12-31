package com.fluctlight.mc.world;

import com.fluctlight.mc.core.legion.BannerCustody;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/**
 * The book of all great banners of a world and of who has them, see {@link BannerCustody}. It is written together
 * with the world, so that a soldier from a chunk nobody has seen for days cannot bring back a banner that somebody
 * else picked up in the meantime.
 */
public final class BannerLedger extends SavedData {
    private static final String NAME = "flickermark_banners";
    private static final Factory<BannerLedger> FACTORY = new Factory<>(BannerLedger::new, BannerLedger::load);

    private final BannerCustody custody = new BannerCustody();

    /** One for all dimensions: a banner can go through a portal. */
    public static BannerLedger of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public int found(UUID banner, UUID keeper) {
        setDirty();
        return custody.found(banner, keeper);
    }

    public int pass(UUID banner, UUID from, UUID to) {
        setDirty();
        return custody.pass(banner, from, to);
    }

    public boolean admit(UUID banner, UUID keeper, int count) {
        setDirty();
        return custody.admit(banner, keeper, count);
    }

    public void retire(UUID banner, UUID keeper) {
        if (custody.retire(banner, keeper)) {
            setDirty();
        }
    }

    public boolean isKeptBy(UUID banner, UUID keeper) {
        return custody.isKeptBy(banner, keeper);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        custody.all().forEach((banner, keeping) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Banner", banner);
            entry.putUUID("Keeper", keeping.keeper());
            entry.putInt("Count", keeping.count());
            list.add(entry);
        });
        tag.put("Banners", list);
        return tag;
    }

    private static BannerLedger load(CompoundTag tag, HolderLookup.Provider registries) {
        BannerLedger ledger = new BannerLedger();
        for (Tag t : tag.getList("Banners", Tag.TAG_COMPOUND)) {
            if (t instanceof CompoundTag entry && entry.hasUUID("Banner") && entry.hasUUID("Keeper")) {
                ledger.custody.admit(entry.getUUID("Banner"), entry.getUUID("Keeper"), entry.getInt("Count"));
            }
        }
        return ledger;
    }
}
