package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;

/** One line in the chronicle of a village. */
public record BannerChange(int day, NationId from, NationId to, Turn how) {
    public enum Turn {
        /** So it was when somebody first wrote it down. */
        FOUND(0, "found"),
        LET_GO(1, "let_go"),
        CHOSE(2, "chose"),
        /** By the hand of whoever directs. It stays visible that it was. */
        FORCED(3, "forced"),
        OCCUPIED(4, "occupied"),
        FREED(5, "freed");

        private final byte id;
        private final String key;

        Turn(int id, String key) {
            this.id = (byte) id;
            this.key = key;
        }

        public byte id() {
            return id;
        }

        public String key() {
            return key;
        }

        public static Turn fromId(int id) {
            for (Turn t : values()) {
                if (t.id == id) {
                    return t;
                }
            }
            return FOUND;
        }
    }
}
