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
    ANCIENT_BELT(Kind.STONE),
    /** Coloured glass: one thin layer, and behind it nothing but a few lamps. */
    GLASS(Kind.STONE),
    /** The lead and the gold of a window. */
    GLASS_MARK(Kind.STONE),
    /** The ground of a banner, and... */
    CLOTH(Kind.STONE),
    /** ...what is sewn on it. */
    CLOTH_MARK(Kind.STONE),
    /** What the sign stands out from: soot on the black cloth, white piping on the blue one. */
    CLOTH_DEEP(Kind.STONE),
    /** Fire under a crust. Only the black nation has it, and never where somebody could step on it. */
    MOLTEN(Kind.STONE),
    /** Links as tall as a house. */
    CHAIN(Kind.STONE),
    /** The very tip of a spire. */
    ROD(Kind.THIN),
    /** Posts and beams of a house that is not made of stone; shapes say how they lie. */
    BEAM(Kind.STONE),
    /** What is between the posts. */
    PLASTER(Kind.STONE),
    /** Patches on it: brick, or another colour of lime. */
    PATCH(Kind.STONE),
    /** Three kinds of roofs, so that no two neighbours have the same. */
    TILE(Kind.STONE),
    COPPER(Kind.STONE),
    SLATE(Kind.STONE),
    /** Along the top of a roof. */
    RIDGE(Kind.STONE),
    /** Trodden earth. */
    EARTH(Kind.PAVING),
    TURF(Kind.PAVING),
    /** A field that has been ploughed, a finger lower than the path beside it. */
    SOIL(Kind.THIN),
    /** Cloth over a market stall, in the colour of the village and in white. Painted by whoever knows that colour. */
    AWNING(Kind.STONE);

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

    /** One layer of it is all there ever is: a wall must not become glass through and through. */
    public boolean isVeneer() {
        return this == GLASS || this == GLASS_MARK || this == MOLTEN;
    }

    /** Light comes through, and so does the eye. */
    public boolean isGlass() {
        return this == GLASS || this == GLASS_MARK;
    }

    /** What is there for its colour. */
    public boolean isHue() {
        return switch (this) {
            case ACCENT, LAMP, GLASS, GLASS_MARK, CLOTH, CLOTH_MARK, CLOTH_DEEP, MOLTEN -> true;
            default -> false;
        };
    }

    static BlockRole of(int ordinal) {
        return ALL[ordinal];
    }
}
