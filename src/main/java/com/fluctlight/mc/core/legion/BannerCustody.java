package com.fluctlight.mc.core.legion;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who has which banner. Every banner has a name of its own and exactly one keeper: the soldier who carries it, or the
 * thing that lies in the mud. Whenever it changes hands its count goes up by one, so that whoever turns up later with
 * an older count, out of a chunk that was saved before, or as a copy, holds nothing.
 */
public final class BannerCustody {
    /** @param count how often it has changed hands */
    public record Keeping(UUID keeper, int count) {
    }

    /** Answer for someone who has no right to it. */
    public static final int REFUSED = -1;

    private final Map<UUID, Keeping> banners = new HashMap<>();

    /** A new banner comes into the world. @return its count, or {@link #REFUSED} if there is one of that name */
    public int found(UUID banner, UUID keeper) {
        return banners.putIfAbsent(banner, new Keeping(keeper, 1)) == null ? 1 : REFUSED;
    }

    /** From one keeper to the next, in one go. @return the new count, or {@link #REFUSED} if it was not theirs to give */
    public int pass(UUID banner, UUID from, UUID to) {
        Keeping now = banners.get(banner);
        if (now == null || !now.keeper.equals(from) || from.equals(to)) {
            return REFUSED;
        }
        banners.put(banner, new Keeping(to, now.count + 1));
        return now.count + 1;
    }

    /**
     * Someone comes back into the world and says that it has this banner. Believed if the book says the same, or if
     * the book is the older of the two: then the world stopped before it was written.
     */
    public boolean admit(UUID banner, UUID keeper, int count) {
        Keeping now = banners.get(banner);
        if (now != null && (count < now.count || count == now.count && !now.keeper.equals(keeper))) {
            return false;
        }
        banners.put(banner, new Keeping(keeper, Math.max(1, count)));
        return true;
    }

    /** It leaves the world, together with whoever had it or as something in a player's hands. */
    public boolean retire(UUID banner, UUID keeper) {
        Keeping now = banners.get(banner);
        return now != null && now.keeper.equals(keeper) && banners.remove(banner, now);
    }

    public boolean isKeptBy(UUID banner, UUID keeper) {
        Keeping now = banners.get(banner);
        return now != null && now.keeper.equals(keeper);
    }

    public int size() {
        return banners.size();
    }

    public Map<UUID, Keeping> all() {
        return Map.copyOf(banners);
    }
}
