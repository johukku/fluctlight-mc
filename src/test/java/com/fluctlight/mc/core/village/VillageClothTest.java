package com.fluctlight.mc.core.village;

import com.fluctlight.mc.core.realm.RealmAtlas;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class VillageClothTest {
    /** The wool of the game, as its textures average out. */
    private static final int[] WOOL = {0xE9ECEC, 0xF07613, 0xBD44B3, 0x3AAFD9, 0xF8C627, 0x70B919, 0xED8DAC, 0x3E4447, 0x8E8E86, 0x158991, 0x792AAC, 0x35399D, 0x724728,
            0x546D1B, 0xA12722, 0x141519};

    @Test
    void everyYarnOfTheAtlasHasItsCloth() {
        Set<Integer> yarns = new HashSet<>();
        Set<VillageCloth> cloths = new HashSet<>();
        for (long id = 1; id < 4000; id++) {
            yarns.add(RealmAtlas.villageStitchColor(id));
            cloths.add(VillageCloth.of(id));
            assertEquals(VillageCloth.of(id), VillageCloth.of(id));
        }
        assertEquals(VillageCloth.yarns(), yarns.size());
        for (int i = 0; i < VillageCloth.yarns(); i++) {
            assertTrue(yarns.contains(VillageCloth.yarn(i)), "nobody mends with " + Integer.toHexString(VillageCloth.yarn(i)));
        }
        // Eleven dyes in three widths of stripes
        assertEquals(33, cloths.size());
    }

    @Test
    void theDyeIsAColourAndNearItsYarn() {
        for (int i = 0; i < VillageCloth.yarns(); i++) {
            VillageCloth c = VillageCloth.of(i, 0);
            assertFalse(c.dye() == VillageCloth.WHITE || c.dye() == 7 || c.dye() == 8 || c.dye() == 15, "grey cloth for yarn " + i);
            double own = hue(VillageCloth.yarn(i)) - hue(WOOL[c.dye()]);
            own = Math.abs(own - 360.0 * Math.round(own / 360.0));
            assertTrue(own < 45.0, "yarn " + i + " is " + own + " degrees off");
        }
    }

    private static double hue(int rgb) {
        return java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null)[0] * 360.0;
    }

    @Test
    void stripesAreAsBroadAsTheySay() {
        for (int[] s : new int[][]{{0, 1, 1}, {1, 2, 1}, {2, 1, 2}}) {
            VillageCloth c = VillageCloth.of(5, s[0]);
            int colour = 0;
            for (int i = -30; i < 30; i++) {
                colour += c.at(i) == c.dye() ? 1 : 0;
                assertTrue(c.at(i) == c.dye() || c.at(i) == VillageCloth.WHITE);
            }
            assertEquals(60 * s[1] / (s[1] + s[2]), colour);
        }
    }
}
