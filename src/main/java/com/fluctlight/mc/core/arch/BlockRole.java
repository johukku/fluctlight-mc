package com.fluctlight.mc.core.arch;

/**
 * What a stone does in the building. Nobody in {@code core.arch} picks a block for its colour: the role is decided by
 * where the stone sits, and which block plays the role is up to the palette of the nation.
 */
public enum BlockRole {
    /** The world stays as it is. */
    NONE(Kind.VOID),
    /** Air that the building insists on: nothing may grow back into it, not even a bracket. */
    CLEAR(Kind.VOID),
    /** The lowest six courses. */
    PLINTH(Kind.STONE),
    /** The plain of the wall. */
    ASHLAR(Kind.STONE),
    /** Every eighth course. */
    BELT(Kind.STONE),
    /** Voussoirs, quoins, sills and the weatherings of buttresses. */
    TRIM(Kind.STONE),
    /** The back of whatever is set into the wall. */
    RECESS(Kind.STONE),
    /** Parapets and merlons. */
    PARAPET(Kind.STONE),
    ROOF(Kind.STONE),
    /** Gold of the white nation, red of the black one. At most one hundredth of what can be seen. */
    ACCENT(Kind.STONE),
    /** A whole block that gives light. */
    LAMP(Kind.STONE),
    /** Where armies and carts go. */
    ROAD(Kind.PAVING),
    /** Two lines along the middle of a road, ground down by wheels. */
    RUT(Kind.PAVING),
    CURB(Kind.PAVING),
    /** Top of a wall, where sentries go. */
    WALKWAY(Kind.PAVING),
    /** Inside. */
    FLOOR(Kind.PAVING),
    /** Treads and the stone below them. */
    STEP(Kind.PAVING),
    /** Lets light through and carries a horse. */
    GRATE(Kind.PAVING),
    /** A portcullis. */
    BARS(Kind.THIN),
    WATER(Kind.LIQUID),
    /** What keeps water where it is. */
    BED(Kind.STONE),
    /** Below a sill or a belt, where the rain runs down. */
    STREAK(Kind.STONE),
    /** On the north side and along water, never higher than three courses. */
    MOSS(Kind.STONE),
    /** Where something struck the wall. Only on the side of the enemy. */
    SCAR(Kind.STONE),
    /** The third dynasty built with great blocks of both stones, one biting into the other... */
    ANCIENT_LIGHT(Kind.STONE),
    ANCIENT_DARK(Kind.STONE),
    /** ...on walls of tuff. */
    ANCIENT_WALL(Kind.STONE),
    ANCIENT_BELT(Kind.STONE);

    public enum Kind {
        VOID, STONE, PAVING, THIN, LIQUID
    }

    private static final BlockRole[] ALL = values();
    private final Kind kind;

    BlockRole(Kind kind) {
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /** Nothing stands there. */
    public boolean isVoid() {
        return kind == Kind.VOID;
    }

    /** Somebody is meant to walk on it. */
    public boolean isPaving() {
        return kind == Kind.PAVING;
    }

    static BlockRole of(int ordinal) {
        return ALL[ordinal];
    }
}
