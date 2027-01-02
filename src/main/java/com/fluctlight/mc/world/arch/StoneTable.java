package com.fluctlight.mc.world.arch;

import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Cell;

/**
 * Which block plays which role in which nation, by name. Knows nothing of the game, so that it can be looked at and
 * tested without one; {@link ArchPalette} asks the game for the real blocks.
 *
 * Nothing here may be a stone that ores, caves or the surface of the world replace: those would eat holes into a wall.
 */
public final class StoneTable {
    /**
     * @param full   the whole block
     * @param stairs the same as stairs, or the closest there is
     * @param slab   the same as a slab
     */
    public record Stone(String full, String stairs, String slab) {
        static Stone of(String full, String cut) {
            return new Stone(full, cut + "_stairs", cut + "_slab");
        }
    }

    private StoneTable() {
    }

    /** Null for what is no stone at all. */
    public static Stone of(BlockRole role, ArchStyle style) {
        if (style == ArchStyle.FRONTIER) {
            return FrontierStone.of(role);
        }
        boolean white = style == ArchStyle.CANDELIS;
        return switch (role) {
            case NONE, CLEAR, WATER -> null;
            case PLINTH -> white ? Stone.of("polished_andesite", "polished_andesite") : Stone.of("polished_blackstone", "polished_blackstone");
            case ASHLAR -> white ? Stone.of("calcite", "smooth_quartz") : Stone.of("deepslate_tiles", "deepslate_tile");
            case BELT -> white ? Stone.of("smooth_quartz", "smooth_quartz") : Stone.of("deepslate_bricks", "deepslate_brick");
            case TRIM -> white ? Stone.of("quartz_bricks", "quartz") : Stone.of("polished_deepslate", "polished_deepslate");
            case PARAPET -> white ? Stone.of("quartz_bricks", "quartz") : Stone.of("polished_blackstone_bricks", "polished_blackstone_brick");
            case RECESS -> white ? Stone.of("polished_diorite", "polished_diorite") : Stone.of("polished_blackstone_bricks", "polished_blackstone_brick");
            case ROOF -> white ? Stone.of("waxed_oxidized_cut_copper", "waxed_oxidized_cut_copper") : Stone.of("polished_deepslate", "polished_deepslate");
            case ACCENT -> white ? Stone.of("flickermark:gilt_stone", "waxed_cut_copper") : Stone.of("red_nether_bricks", "red_nether_brick");
            case LAMP -> white ? Stone.of("ochre_froglight", "quartz") : Stone.of("shroomlight", "polished_deepslate");
            case ROAD -> white ? Stone.of("smooth_stone", "stone_brick") : Stone.of("polished_tuff", "polished_tuff");
            case RUT -> white ? Stone.of("polished_andesite", "polished_andesite") : Stone.of("tuff_bricks", "tuff_brick");
            case CURB -> white ? Stone.of("stone_bricks", "stone_brick") : Stone.of("deepslate_bricks", "deepslate_brick");
            case WALKWAY -> white ? Stone.of("smooth_stone", "stone_brick") : Stone.of("polished_tuff", "polished_tuff");
            case FLOOR -> white ? Stone.of("polished_andesite", "polished_andesite") : Stone.of("tuff_bricks", "tuff_brick");
            case STEP -> white ? Stone.of("polished_diorite", "polished_diorite") : Stone.of("polished_blackstone", "polished_blackstone");
            case GRATE -> white ? Stone.of("waxed_oxidized_copper_grate", "waxed_oxidized_cut_copper") : Stone.of("waxed_copper_grate", "waxed_cut_copper");
            case BARS -> Stone.of("iron_bars", "polished_deepslate");
            case BED -> Stone.of("stone_bricks", "stone_brick");
            case STREAK -> white ? Stone.of("polished_diorite", "polished_diorite") : Stone.of("polished_blackstone", "polished_blackstone");
            case MOSS -> Stone.of("mossy_stone_bricks", "mossy_stone_brick");
            case SCAR -> white ? Stone.of("polished_andesite", "polished_andesite") : Stone.of("cracked_deepslate_tiles", "cobbled_deepslate");
            case ANCIENT_LIGHT -> Stone.of("calcite", "smooth_quartz");
            case ANCIENT_DARK -> Stone.of("deepslate_bricks", "deepslate_brick");
            case ANCIENT_WALL -> Stone.of("tuff_bricks", "tuff_brick");
            case ANCIENT_BELT -> Stone.of("chiseled_tuff_bricks", "polished_tuff");
            case GLASS -> white ? Stone.of("blue_stained_glass", "smooth_quartz") : Stone.of("orange_stained_glass", "polished_deepslate");
            case GLASS_MARK -> white ? Stone.of("yellow_stained_glass", "smooth_quartz") : Stone.of("red_stained_glass", "polished_deepslate");
            case CLOTH -> white ? Stone.of("blue_wool", "smooth_quartz") : Stone.of("red_wool", "red_nether_brick");
            case CLOTH_MARK -> white ? Stone.of("yellow_wool", "quartz") : Stone.of("waxed_cut_copper", "waxed_cut_copper");
            case CLOTH_DEEP -> white ? Stone.of("white_wool", "smooth_quartz") : Stone.of("black_wool", "polished_blackstone");
            case MOLTEN -> Stone.of("magma_block", "polished_deepslate");
            case CHAIN -> white ? Stone.of("waxed_cut_copper", "waxed_cut_copper") : Stone.of("polished_basalt", "polished_blackstone");
            case ROD -> Stone.of("lightning_rod", "polished_deepslate");
            case BEAM, PLASTER, PATCH, TILE, COPPER, SLATE, RIDGE, EARTH, TURF, SOIL, AWNING -> FrontierStone.of(role);
        };
    }

    private static final String[] SIDES = {"north", "east", "south", "west"};

    /** Name of the block state, as in a command; "air" where nothing stands. */
    public static String state(int cell) {
        BlockRole role = Cell.role(cell);
        if (role == BlockRole.WATER) {
            return "water";
        }
        Stone stone = of(role, Cell.style(cell));
        if (stone == null) {
            return "air";
        }
        BlockShape shape = Cell.shape(cell);
        return switch (shape) {
            case FULL -> stone.full;
            case SLAB_BOTTOM -> stone.slab + "[type=bottom]";
            case SLAB_TOP -> stone.slab + "[type=top]";
            case THIN_X -> stone.full + "[east=true,west=true]";
            case THIN_Z -> stone.full + "[north=true,south=true]";
            case AXIS_X -> stone.full + "[axis=x]";
            case AXIS_Y -> stone.full + "[axis=y]";
            case AXIS_Z -> stone.full + "[axis=z]";
            default -> stone.stairs + "[facing=" + SIDES[shape.side()] + ",half=" + (shape.isStair() ? "bottom" : "top") + "]";
        };
    }
}
