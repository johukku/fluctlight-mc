package com.fluctlight.mc.core.arch;

/**
 * What can be set up in a room. Which block it is, the world side knows; here is what an auditor has to ask: what it
 * leans on, whether it is in the way, and what it costs to draw.
 */
public enum FixtureKind {
    // ---- To sit at, sleep in and put things on
    TABLE(On.ANY, 10, true),
    /** A seat; its back is away from where it looks. */
    BENCH(On.FLOOR, 12, true),
    STOOL(On.FLOOR, 10, true),
    /** Two blocks long: the foot is here, the head lies where it looks. A real one, and dear. */
    BED(On.FLOOR, 12, true),
    /** Two blocks long and no bed at all: a slab, a blanket and a board at the head. */
    BUNK(On.ANY, 24, true),
    CARPET(On.FLOOR, 6, false),
    SHELF(On.FLOOR, 6, true),
    BOARD_SHELF(On.WALL, 8, true),
    CHEST_BOARDS(On.FLOOR, 6, true),
    BARREL(On.FLOOR, 6, true),
    CRATE(On.FLOOR, 6, true),
    LECTERN(On.FLOOR, 22, true),
    POT(On.FLOOR, 12, true),
    FLOWER_POT(On.FLOOR, 20, false),
    DRIED_FLOWERS(On.FLOOR, 20, false),
    CAKE(On.FLOOR, 6, false),
    // ---- To work with
    WORKBENCH(On.FLOOR, 6, true),
    ANVIL(On.FLOOR, 24, true),
    GRINDSTONE(On.FLOOR, 24, true),
    SMITHING_TABLE(On.FLOOR, 6, true),
    MAP_TABLE(On.FLOOR, 6, true),
    FLETCHING_TABLE(On.FLOOR, 6, true),
    LOOM(On.FLOOR, 6, true),
    STONECUTTER(On.FLOOR, 10, true),
    OVEN(On.FLOOR, 6, true),
    FURNACE(On.FLOOR, 6, true),
    BLAST_FURNACE(On.FLOOR, 6, true),
    CAMPFIRE(On.FLOOR, 30, true),
    CAULDRON(On.FLOOR, 24, true),
    WATER_CAULDRON(On.FLOOR, 25, true),
    COMPOSTER(On.FLOOR, 20, true),
    TARGET(On.ANY, 6, true),
    // ---- Arms
    /** Something long leaning on a wall: a lance, a halberd. */
    LANCE(On.ANY, 14, false),
    HOOK(On.WALL, 14, false),
    LEVER(On.WALL, 12, false),
    FENCE(On.FLOOR, 24, true),
    IRON_FENCE(On.FLOOR, 24, true),
    GATE(On.FLOOR, 24, true),
    PUMPKIN_HEAD(On.ANY, 6, true),
    HAY(On.FLOOR, 6, true),
    DARK_IRON(On.ANY, 6, true),
    /** A shield as tall as a man's chest, or a plate of armour, leaning on something. */
    PLATE(On.WALL, 6, false),
    /** A bolt as long as a lance, lying; its point is where it looks. */
    BOLT(On.ANY, 14, false),
    /** Shafts stacked lengthwise: one sees their ends from where they look. */
    TIMBER(On.FLOOR, 6, true),
    TULIP_POT(On.FLOOR, 20, false),
    // ---- Light
    CANDLE(On.FLOOR, 8, false),
    /** Four on one block. */
    CANDLES(On.FLOOR, 32, false),
    COLD_CANDLES(On.FLOOR, 32, false),
    LANTERN(On.FLOOR, 12, false),
    HANGING_LANTERN(On.CEILING, 14, false),
    SOUL_LANTERN(On.FLOOR, 12, false),
    HANGING_SOUL_LANTERN(On.CEILING, 14, false),
    WALL_TORCH(On.WALL, 6, false),
    CHAIN(On.CEILING, 8, false),
    // ---- Cloth, boards and leaves
    WOOL(On.ANY, 6, true),
    BANNER(On.WALL, 12, false),
    PANE(On.ANY, 20, true),
    TRAPDOOR_OPEN(On.WALL, 6, false),
    TRAPDOOR_TOP(On.ANY, 6, false),
    TRAPDOOR_FLAT(On.FLOOR, 6, false),
    LADDER(On.WALL, 2, false),
    PLANK_SLAB(On.ANY, 8, true),
    PLANK_STAIR(On.ANY, 12, true),
    LEAVES(On.ANY, 6, true),
    FLOWER(On.FLOOR, 4, false),
    TALL_GRASS(On.FLOOR, 4, false),
    WHEAT(On.FLOOR, 8, false),
    /** Green and in flower, in a box under a window. */
    FLOWER_BOX(On.ANY, 6, true),
    /** A fence that runs to the left and to the right of where it looks. */
    RAIL(On.FLOOR, 24, true),
    /** A line from left to right of where it looks, for washing or for lamps. */
    ROPE(On.ANY, 8, false),
    TRUNK(On.ANY, 6, true),
    BLOSSOM(On.ANY, 6, true),
    /** One of the swords nobody came back for. */
    OLD_BLADE(On.WALL, 12, false),
    MILLSTONE(On.FLOOR, 6, true),
    /** Two blocks tall. */
    DOOR(On.FLOOR, 24, false),
    BELL(On.FLOOR, 24, true),
    COBWEB(On.ANY, 4, false),
    /** A board that hangs from a beam over a street; its faces look to where it looks, and back. */
    SIGN_BOARD(On.CEILING, 6, false),
    // ---- Who lives there
    WARHORSE(On.FLOOR, 0, true);

    /** What has to be there so that it does not hang in the air. */
    public enum On {
        /** Something whole below it, stone or another fixture. */
        FLOOR,
        /** Something whole behind it. */
        WALL,
        /** Something above it. */
        CEILING,
        /** Any of the six sides. */
        ANY
    }

    private final On on;
    private final int quads;
    private final boolean inTheWay;

    FixtureKind(On on, int quads, boolean inTheWay) {
        this.on = on;
        this.quads = quads;
        this.inTheWay = inTheWay;
    }

    public On on() {
        return on;
    }

    /** About how many faces it has the game draw. */
    public int quads() {
        return quads;
    }

    public boolean inTheWay() {
        return inTheWay;
    }

    /** Takes two blocks, the second one where it looks. */
    public boolean isLong() {
        return this == BED || this == BUNK;
    }

    public boolean isTall() {
        return this == DOOR;
    }

    /** What the game gives off around it, from 0 to 15. */
    public int light() {
        return switch (this) {
            case LANTERN, HANGING_LANTERN, CAMPFIRE -> 15;
            case WALL_TORCH -> 14;
            case OVEN, FURNACE, BLAST_FURNACE -> 13;
            case CANDLES -> 12;
            case SOUL_LANTERN, HANGING_SOUL_LANTERN -> 10;
            case CANDLE -> 3;
            default -> 0;
        };
    }

    /** No light gets through. */
    public boolean isOpaque() {
        return switch (this) {
            case STOOL, SHELF, CHEST_BOARDS, BARREL, CRATE, WORKBENCH, SMITHING_TABLE, MAP_TABLE, FLETCHING_TABLE, LOOM, OVEN, FURNACE, BLAST_FURNACE, TARGET, PUMPKIN_HEAD, HAY,
                 DARK_IRON, TIMBER, WOOL, TRUNK, MILLSTONE -> true;
            default -> false;
        };
    }
}
