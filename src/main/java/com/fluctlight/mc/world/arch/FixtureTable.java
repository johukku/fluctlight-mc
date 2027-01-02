package com.fluctlight.mc.world.arch;

import com.fluctlight.mc.core.arch.Fixture;

import java.util.List;

/** Which blocks a {@link Fixture} is made of, by name. Knows nothing of the game, like {@link StoneTable}. */
public final class FixtureTable {
    private static final String[] SIDES = {"north", "east", "south", "west"};
    private static final String[] DYES = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown",
            "green", "red", "black"};

    /** One block of it, so far from where the fixture stands. */
    public record Piece(int dx, int dy, int dz, String state) {
    }

    private FixtureTable() {
    }

    /** Empty for what is no block but somebody who lives there. */
    public static List<Piece> of(Fixture f) {
        return switch (f.kind()) {
            case WARHORSE -> List.of();
            case BED -> List.of(new Piece(0, 0, 0, dye(f, "red") + "_bed[part=foot,facing=" + side(f) + "]"),
                    new Piece(f.dx(), 0, f.dz(), dye(f, "red") + "_bed[part=head,facing=" + side(f) + "]"));
            case BUNK -> List.of(new Piece(0, 0, 0, "spruce_slab[type=top]"), new Piece(f.dx(), 0, f.dz(), "spruce_slab[type=top]"),
                    new Piece(0, 1, 0, dye(f, "gray") + "_carpet"), new Piece(f.dx(), 1, f.dz(), "white_carpet"));
            case DOOR -> List.of(new Piece(0, 0, 0, "spruce_door[half=lower,facing=" + side(f) + "]"), new Piece(0, 1, 0, "spruce_door[half=upper,facing=" + side(f) + "]"));
            default -> List.of(new Piece(0, 0, 0, state(f)));
        };
    }

    private static String state(Fixture f) {
        String facing = "[facing=" + side(f) + "]";
        return switch (f.kind()) {
            case TABLE -> "spruce_slab[type=top]";
            case BENCH -> "spruce_stairs[facing=" + back(f) + "]";
            case STOOL -> "stripped_spruce_log";
            case CARPET -> dye(f, "red") + "_carpet";
            case SHELF -> "bookshelf";
            case BOARD_SHELF -> "spruce_trapdoor[open=false,half=top,facing=" + side(f) + "]";
            case CHEST_BOARDS -> "chiseled_bookshelf" + facing;
            case BARREL -> "barrel[facing=up]";
            case CRATE -> "barrel" + facing;
            case LECTERN -> "lectern" + facing;
            case POT -> "decorated_pot" + facing;
            case FLOWER_POT -> "potted_blue_orchid";
            case DRIED_FLOWERS -> "potted_dead_bush";
            case CAKE -> "cake[bites=3]";
            case WORKBENCH -> "crafting_table";
            case ANVIL -> "chipped_anvil" + facing;
            case GRINDSTONE -> "grindstone[face=floor,facing=" + side(f) + "]";
            case SMITHING_TABLE -> "smithing_table";
            case MAP_TABLE -> "cartography_table";
            case FLETCHING_TABLE -> "fletching_table";
            case LOOM -> "loom" + facing;
            case STONECUTTER -> "stonecutter" + facing;
            case OVEN -> "smoker[lit=true,facing=" + side(f) + "]";
            case FURNACE -> "furnace[lit=true,facing=" + side(f) + "]";
            case BLAST_FURNACE -> "blast_furnace[lit=true,facing=" + side(f) + "]";
            case CAMPFIRE -> "campfire[lit=true,facing=" + side(f) + "]";
            case CAULDRON -> "cauldron";
            case WATER_CAULDRON -> "water_cauldron[level=3]";
            case COMPOSTER -> "composter[level=4]";
            case TARGET -> "target";
            case LANCE -> "lightning_rod[facing=up]";
            case HOOK -> "tripwire_hook" + facing;
            case LEVER -> "lever[face=wall,facing=" + side(f) + "]";
            case FENCE -> "spruce_fence";
            case IRON_FENCE -> "iron_bars";
            case GATE -> "spruce_fence_gate" + facing;
            case PUMPKIN_HEAD -> "carved_pumpkin" + facing;
            case HAY -> "hay_block";
            case DARK_IRON -> "polished_blackstone";
            case PLATE -> "iron_trapdoor[open=true,facing=" + side(f) + "]";
            case BOLT -> "lightning_rod" + facing;
            case TIMBER -> "stripped_spruce_log[axis=" + (f.dx() != 0 ? "x" : "z") + "]";
            case TULIP_POT -> "potted_white_tulip";
            case CANDLE -> candle(f, 1, true);
            case CANDLES -> candle(f, 4, true);
            case COLD_CANDLES -> candle(f, 3, false);
            case LANTERN -> "lantern[hanging=false]";
            case HANGING_LANTERN -> "lantern[hanging=true]";
            case SOUL_LANTERN -> "soul_lantern[hanging=false]";
            case HANGING_SOUL_LANTERN -> "soul_lantern[hanging=true]";
            case WALL_TORCH -> "wall_torch" + facing;
            case CHAIN -> "chain";
            case WOOL -> dye(f, "white") + "_wool";
            case BANNER -> dye(f, "white") + "_wall_banner" + facing;
            case PANE -> (f.tint() < 0 ? "glass_pane" : dye(f, "") + "_stained_glass_pane") + run(f);
            case TRAPDOOR_OPEN -> "spruce_trapdoor[open=true,facing=" + side(f) + "]";
            case TRAPDOOR_TOP -> "spruce_trapdoor[open=false,half=top,facing=" + side(f) + "]";
            case TRAPDOOR_FLAT -> "spruce_trapdoor[open=false,half=bottom,facing=" + side(f) + "]";
            case LADDER -> "ladder" + facing;
            case PLANK_SLAB -> "spruce_slab[type=bottom]";
            case PLANK_STAIR -> "spruce_stairs[facing=" + back(f) + "]";
            case LEAVES -> "azalea_leaves[persistent=true]";
            case FLOWER -> f.tint() == 11 ? "cornflower" : f.tint() == 14 ? "poppy" : f.tint() == 4 ? "dandelion" : "oxeye_daisy";
            case FLOWER_BOX -> "flowering_azalea_leaves[persistent=true]";
            case RAIL -> "spruce_fence" + run(f);
            case ROPE -> "chain[axis=" + (f.dx() == 0 ? "x" : "z") + "]";
            case TRUNK -> "stripped_cherry_log";
            case BLOSSOM -> "cherry_leaves[persistent=true]";
            case OLD_BLADE -> "lightning_rod" + facing;
            case MILLSTONE -> "smooth_stone";
            case TALL_GRASS -> "short_grass";
            case WHEAT -> "wheat[age=7]";
            case BELL -> "bell[attachment=floor,facing=" + side(f) + "]";
            case COBWEB -> "cobweb";
            case SIGN_BOARD -> "spruce_trapdoor[open=true,half=top,facing=" + side(f) + "]";
            case BED, BUNK, DOOR, WARHORSE -> throw new IllegalArgumentException(f.kind() + " is not one block");
        };
    }

    /** What is thin runs to both sides of where it looks. */
    private static String run(Fixture f) {
        return f.dx() == 0 ? "[east=true,west=true]" : "[north=true,south=true]";
    }

    private static String candle(Fixture f, int many, boolean lit) {
        return (f.tint() < 0 ? "" : dye(f, "") + "_") + "candle[candles=" + many + ",lit=" + lit + "]";
    }

    private static String side(Fixture f) {
        return SIDES[f.facing().ordinal()];
    }

    private static String back(Fixture f) {
        return SIDES[f.facing().ordinal() + 2 & 3];
    }

    private static String dye(Fixture f, String otherwise) {
        return f.tint() < 0 ? otherwise : DYES[f.tint()];
    }
}
