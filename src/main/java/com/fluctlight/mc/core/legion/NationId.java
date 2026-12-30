package com.fluctlight.mc.core.legion;

/** Whom a soldier serves. The key is what {@code CivicBond.patronNation} holds; ids never change. */
public enum NationId {
    NONE(0, ""),
    /** The white lamps. */
    CANDELIS(1, "candelis"),
    /** The black iron. */
    ORDVARG(2, "ordvarg"),
    TIDEMARE(3, "tidemare"),
    SWAIN(4, "swain");

    private final byte id;
    private final String key;

    NationId(int id, String key) {
        this.id = (byte) id;
        this.key = key;
    }

    public byte id() {
        return id;
    }

    public String key() {
        return key;
    }

    /** NONE for anything unknown. */
    public static NationId fromId(int id) {
        for (NationId n : values()) {
            if (n.id == id) {
                return n;
            }
        }
        return NONE;
    }

    /** NONE for anything unknown, null included. */
    public static NationId fromKey(String key) {
        for (NationId n : values()) {
            if (n.key.equals(key)) {
                return n;
            }
        }
        return NONE;
    }
}
