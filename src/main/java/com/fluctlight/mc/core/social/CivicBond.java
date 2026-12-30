package com.fluctlight.mc.core.social;

/**
 * Where one comes from and whom it serves: the settlement it calls home, the nation that vouches for it, and the
 * commission it holds. Kept apart from {@link Allegiance} on purpose: marching with a squad, or leaving it, never
 * makes a soldier forget the village it was born in.
 *
 * Only facts, no feelings: nothing here moves a bond or a reward.
 */
public final class CivicBond {
    public static final int MAX_PATRON_LENGTH = 64;

    /** UUID of the settlement of origin; both 0 if there is none. */
    public long homeSiteMost;
    public long homeSiteLeast;
    /** Id of the nation; empty if there is none. Set it through {@link #setPatron}. */
    public String patronNation = "";
    /** 0 if there is none. */
    public long commissionId;
    /** Absolute game time at which the commission ends; 0 if there is none. */
    public long commissionExpiry;

    public boolean hasHome() {
        return homeSiteMost != 0L || homeSiteLeast != 0L;
    }

    public boolean hasPatron() {
        return patronNation != null && !patronNation.isEmpty();
    }

    public boolean hasCommission(long now) {
        return commissionId != 0L && now < commissionExpiry;
    }

    public void setHome(long most, long least) {
        homeSiteMost = most;
        homeSiteLeast = least;
    }

    /** Null or blank means no patron. */
    public void setPatron(String nation) {
        patronNation = clip(nation);
    }

    /** A new commission replaces the old one; id 0 means none. */
    public void assignCommission(long id, long expiryTick) {
        commissionId = id;
        commissionExpiry = expiryTick;
        dropVoidCommission();
    }

    public void clearCommission() {
        commissionId = 0L;
        commissionExpiry = 0L;
    }

    public void clear() {
        setHome(0L, 0L);
        patronNation = "";
        clearCommission();
    }

    /** After loading: whatever the save says, the fields keep their promises. */
    public void sanitize() {
        patronNation = clip(patronNation);
        dropVoidCommission();
    }

    private void dropVoidCommission() {
        if (commissionId == 0L || commissionExpiry <= 0L) {
            clearCommission();
        }
    }

    private static String clip(String nation) {
        if (nation == null) {
            return "";
        }
        String name = nation.strip();
        if (name.length() <= MAX_PATRON_LENGTH) {
            return name;
        }
        // Never leaves half a character behind
        int end = Character.isHighSurrogate(name.charAt(MAX_PATRON_LENGTH - 1)) ? MAX_PATRON_LENGTH - 1 : MAX_PATRON_LENGTH;
        return name.substring(0, end).stripTrailing();
    }
}
