package com.fluctlight.mc.world.arch;

import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.world.arch.StoneTable.Stone;

/** The third column of the palette: what people build with who belong to nobody. */
final class FrontierStone {
    private FrontierStone() {
    }

    static Stone of(BlockRole role) {
        return switch (role) {
            case NONE, CLEAR, WATER -> null;
            case PLINTH, ASHLAR, BELT, CURB, BED -> Stone.of("stone_bricks", "stone_brick");
            case TRIM, PARAPET, STREAK -> Stone.of("polished_andesite", "polished_andesite");
            case RECESS, SCAR -> Stone.of("bricks", "brick");
            case MOSS -> Stone.of("mossy_stone_bricks", "mossy_stone_brick");
            case ROOF, TILE -> Stone.of("terracotta", "brick");
            case COPPER -> Stone.of("waxed_cut_copper", "waxed_cut_copper");
            case SLATE -> Stone.of("deepslate_tiles", "deepslate_tile");
            case RIDGE, CHAIN -> Stone.of("stripped_dark_oak_wood", "dark_oak");
            case ACCENT -> Stone.of("waxed_cut_copper", "waxed_cut_copper");
            case LAMP -> Stone.of("ochre_froglight", "spruce");
            case ROAD, RUT, WALKWAY, STEP -> Stone.of("polished_andesite", "stone_brick");
            case FLOOR -> Stone.of("spruce_planks", "spruce");
            case GRATE -> Stone.of("waxed_copper_grate", "waxed_cut_copper");
            case BARS -> Stone.of("iron_bars", "stone_brick");
            case ROD -> Stone.of("lightning_rod", "stone_brick");
            case BEAM -> Stone.of("stripped_dark_oak_log", "dark_oak");
            case PLASTER -> Stone.of("smooth_sandstone", "smooth_sandstone");
            case PATCH -> Stone.of("white_terracotta", "smooth_sandstone");
            case EARTH -> Stone.of("packed_mud", "mud_brick");
            case TURF -> Stone.of("grass_block", "mossy_cobblestone");
            case GLASS -> Stone.of("glass", "stone_brick");
            case GLASS_MARK -> Stone.of("yellow_stained_glass", "stone_brick");
            case CLOTH, AWNING -> Stone.of("light_blue_wool", "birch");
            case CLOTH_MARK, CLOTH_DEEP -> Stone.of("white_wool", "birch");
            case MOLTEN -> Stone.of("bricks", "brick");
            case ANCIENT_LIGHT -> Stone.of("calcite", "smooth_quartz");
            case ANCIENT_DARK -> Stone.of("deepslate_bricks", "deepslate_brick");
            case ANCIENT_WALL -> Stone.of("tuff_bricks", "tuff_brick");
            case ANCIENT_BELT -> Stone.of("chiseled_tuff_bricks", "polished_tuff");
        };
    }
}
