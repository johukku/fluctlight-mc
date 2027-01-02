package com.fluctlight.mc.tool;

import com.fluctlight.mc.core.arch.survival.CompactBlackGatehouse;
import com.fluctlight.mc.core.arch.survival.CompactWhiteGatehouse;
import com.fluctlight.mc.core.arch.survival.DenseTownBlock;
import com.fluctlight.mc.core.arch.survival.SurvivalBorderSlice;
import com.fluctlight.mc.core.arch.survival.TwoTierStoneBridge;
import com.fluctlight.mc.core.arch.survival.Works;
import com.fluctlight.mc.tool.ArchPreview.Weather;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Walks through the places people live in, before anybody lives there, and looks at them from 1.62 blocks above the
 * ground. Run by {@code gradlew survivalPreview}; the pictures are written to build/preview/survival. Arguments name
 * the pictures that are wanted, as in {@code "DenseTownBlock:street"}, all of them if there are none.
 */
public final class SurvivalPreview {
    private static final double EYES = 1.62;
    private static final double[] MORNING = {0.55, 0.60, 0.62};
    private static final double[] EVENING = {-0.70, 0.42, 0.45};

    static final List<String> NAMES = List.of(DenseTownBlock.NAME, CompactWhiteGatehouse.NAME, CompactBlackGatehouse.NAME, TwoTierStoneBridge.NAME, SurvivalBorderSlice.NAME);

    private record View(String name, double[] eye, double[] look, double sight, Weather weather, double[] sun) {
        View at(String other, Weather w) {
            return new View(other, eye, look, sight, w, sun);
        }

        View wide(double degrees) {
            return new View(name, eye, look, degrees, weather, sun);
        }

        View evening() {
            return new View(name, eye, look, sight, weather, EVENING);
        }
    }

    private SurvivalPreview() {
    }

    public static void main(String[] args) throws IOException {
        File folder = new File("build/preview/survival");
        folder.mkdirs();
        for (String name : NAMES) {
            List<View> views = of(name).stream().filter(v -> wants(args, name, v.name)).toList();
            if (views.isEmpty()) {
                continue;
            }
            ArchPreview p = new ArchPreview(ArchPreview.worldOf(named(name).plan()));
            people(name, p);
            for (View v : views) {
                p.shoot(new File(folder, name + "_" + v.name + ".png"), v.eye, v.look, v.sight, v.weather, v.sun);
            }
        }
    }

    static Works named(String name) {
        return switch (name) {
            case DenseTownBlock.NAME -> DenseTownBlock.draw();
            case CompactWhiteGatehouse.NAME -> CompactWhiteGatehouse.draw();
            case CompactBlackGatehouse.NAME -> CompactBlackGatehouse.draw();
            case TwoTierStoneBridge.NAME -> TwoTierStoneBridge.draw();
            case SurvivalBorderSlice.NAME -> SurvivalBorderSlice.draw();
            default -> throw new IllegalArgumentException(name);
        };
    }

    private static boolean wants(String[] args, String name, String view) {
        if (args.length == 0) {
            return true;
        }
        for (String a : args) {
            String[] both = a.split(":");
            if (name.equals(both[0]) && (both.length == 1 || both[1].equals(view))) {
                return true;
            }
        }
        return false;
    }

    /** From feet at one place to some other place. */
    private static View view(String name, double x, double feet, double z, double lx, double ly, double lz) {
        return new View(name, new double[]{x, feet + EYES, z}, new double[]{lx, ly, lz}, 70.0, Weather.MORNING, MORNING);
    }

    private static List<View> of(String name) {
        List<View> out = new ArrayList<>();
        switch (name) {
            case DenseTownBlock.NAME -> {
                View street = view("street", 1.5, 0, 24.5, 40, 5, 23);
                out.add(street);
                out.add(street.at("street_night", Weather.NIGHT));
                out.add(view("street_east", 46, 0, 23.5, 6, 5, 25));
                out.add(view("skywalk", 12, 0, 24.5, 6, 8.5, 23));
                out.add(view("plaza", 19, 0, 26.5, 25, 5, 11));
                out.add(view("inn", 21.5, 0, 21.8, 29, 7, 30));
                View dais = view("dais", 26.8, 4, 11.2, 21.5, 4.9, 15.5).wide(85);
                out.add(dais);
                out.add(dais.at("dais_night", Weather.NIGHT));
                out.add(view("alley", 17.5, 0, 47, 17, 5, 24));
                out.add(view("backalley", 14, 0, 38.5, 1, 3, 38.5));
                out.add(view("lane", 21, 4, 9.5, 2, 7, 8.5));
                out.add(view("upperlane", 45, 8, 9.5, 20, 9, 9));
                out.add(view("garden", 36.5, 0, 43.5, 46, 4, 36));
                out.add(view("west", -28, 0, 30, 20, 9, 24));
                out.add(view("north", 30, 0, -26, 20, 10, 10));
                out.add(view("south", 10, 0, 76, 26, 8, 30));
                out.add(view("southeast", 74, 0, 70, 24, 9, 24));
                out.add(view("taproom", 32, 0, 30.5, 22, 1, 35).wide(85));
                out.add(view("traveler", 27.5, 8, 31.5, 33.5, 9, 27).wide(85));
                out.add(view("balcony", 28.5, 8, 25.5, 14, 6, 17));
                out.add(view("walkway", 7.5, 8, 26, 8, 9, 14).wide(85));
                out.add(view("smithy", 10, 0, 21.5, 11, 1, 14).wide(85));
                out.add(view("bakery", 37.5, 0, 18.5, 44, 1, 14).wide(85));
                out.add(view("tailor", 41.5, 0, 30, 41, 1, 36).wide(85));
                out.add(view("store", 9.5, 0, 30, 4, 1, 36).wide(85));
                out.add(view("herbalist", 10.5, 4, 6, 3, 5, 3).wide(85));
                out.add(view("overview", -18, 30, 66, 26, 4, 22));
                out.add(view("overview_ne", 66, 30, -18, 22, 4, 24));
            }
            case CompactWhiteGatehouse.NAME -> {
                View front = view("front", 9, 0, 40, 1, 15, -4);
                out.add(front);
                out.add(front.at("front_night", Weather.NIGHT));
                out.add(view("arch", -6, 0, 16, 2, 8, -6));
                out.add(view("passage", 2, 0, 1, -1, 4, -30));
                out.add(view("back", -7, 0, -46, 2, 14, -10));
                out.add(view("stairs", 1, 0, -27, 13, 6, -16));
                out.add(view("chapel", 11.5, 6, -14.5, 11.5, 9, 0).wide(85));
                out.add(view("gallery", -3.5, 12, -17.5, 2, 13, -4).wide(85));
                out.add(view("stable", 9.5, 0, -10.5, 15, 1, -3).wide(85));
                out.add(view("readyroom", -12.5, 0, -7.5, -7, 1, -2).wide(85));
                out.add(view("belfry", -12.5, 18, -7.5, -7, 20, -2).wide(85));
                out.add(view("yard", -8, 0, -17.5, -13, 2, -9));
                out.add(view("side", 50, 0, 14, 4, 14, -8));
            }
            case CompactBlackGatehouse.NAME -> {
                View front = view("front", -10, 0, 40, -1, 15, -4);
                out.add(front);
                out.add(front.at("front_night", Weather.NIGHT));
                out.add(view("arch", 6, 0, 16, -2, 8, -6));
                out.add(view("passage", -2, 0, 1, 1, 4, -30));
                out.add(view("back", 7, 0, -46, -2, 14, -10));
                out.add(view("stairs", -1, 0, -28, -13, 7, -14));
                out.add(view("winch", 2.5, 12, -12.5, -6, 13, -9).wide(85));
                out.add(view("forge", 7, 0, -2.5, 12, 1.5, -12).wide(85));
                out.add(view("maproom", 11.5, 6, -9, 7, 7, -16).wide(85));
                out.add(view("bunks", 6.5, 6, -5.5, 12, 7, 0).wide(85));
                out.add(view("weights", -9.5, 0, -4.5, -15, 3, -10).wide(85));
                out.add(view("side", -50, 0, 14, -4, 14, -8));
            }
            case TwoTierStoneBridge.NAME -> {
                View deck = view("deck", -19, 0, 1.5, 6, 2, -1);
                out.add(deck);
                out.add(deck.at("deck_night", Weather.NIGHT));
                out.add(view("stalls", 6.5, 0, 2.5, -5, 1.5, -10));
                View under = view("under", -13.5, -8, 17.5, -6, -5, 0);
                out.add(under);
                out.add(under.at("under_night", Weather.NIGHT));
                out.add(view("path", 13.5, -8, -14, 8, -5, 4));
                out.add(view("dock", -12, -8, 9.5, -4, -8, 17));
                out.add(view("stair", 18, 0, 13.5, 17.5, -4, 5));
                out.add(view("stairfoot", 15, -8, 3.5, 20, -5, 5).wide(85));
                out.add(view("bank", -17.5, 0, 25.5, 6, -4, 2));
            }
            case SurvivalBorderSlice.NAME -> {
                View over = view("overview", -60, 62, 92, -24, 0, 0);
                out.add(over);
                out.add(over.at("overview_night", Weather.NIGHT));
                out.add(view("overview_east", 92, 54, 84, -10, 2, 0));
                out.add(view("approach", -130, 0, 14, -60, 12, 0));
                out.add(view("towngate", -60, 0, 0.5, -30, 9, 0));
                View white = view("bridge_to_white", 8, 0, 1.5, -24, 9, 0).evening();
                out.add(white);
                out.add(white.at("bridge_to_white_night", Weather.NIGHT));
                View black = view("bridge_to_black", -8, 0, -1.5, 24, 9, 0);
                out.add(black);
                out.add(black.at("bridge_to_black_night", Weather.NIGHT));
                out.add(view("river", 12.5, -8, 17, -6, 2, -10));
                out.add(view("meadow", 4, 0, 70, -2, 8, 0));
            }
            default -> {
            }
        }
        return out;
    }

    private static void people(String name, ArchPreview p) {
        if (name.equals(DenseTownBlock.NAME)) {
            for (double[] at : new double[][]{{14, 0, 23.5}, {19, 0, 22.5}, {27, 0, 25.5}, {34, 0, 23}, {21.5, 4, 14.5}, {17.5, 0, 38.5}, {8, 8, 23.5}, {12, 4, 9}, {40, 8, 9}}) {
                p.person(at[0], at[1], at[2], false);
            }
        }
    }
}
