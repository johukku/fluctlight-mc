package com.fluctlight.mc.core.realm;

import com.fluctlight.mc.core.legion.NationId;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RealmAtlasTest {
    @Test
    void sameSeedSameLand() {
        RealmAtlas a = new RealmAtlas(42L);
        RealmAtlas b = new RealmAtlas(42L);
        RealmAtlas other = new RealmAtlas(43L);
        int differs = 0;
        for (int i = -40; i < 40; i++) {
            long shire = RealmAtlas.pack(i, 3 * i + 1);
            assertEquals(a.homelandOf(shire), b.homelandOf(shire));
            assertEquals(a.shireAt(i * 211, i * -97), b.shireAt(i * 211, i * -97));
            differs += a.shireAt(i * 211, i * -97) == other.shireAt(i * 211, i * -97) ? 0 : 1;
        }
        assertTrue(differs > 0, "every world is cut the same way");
    }

    /** In a thousand worlds, the first border is a walk away, and really is one. */
    @Test
    void realmsMeetWithinAWalkFromTheBeginning() {
        for (long seed = 0; seed < 1000; seed++) {
            RealmAtlas atlas = new RealmAtlas(seed * 7919L - 400_000L);
            double far = Math.hypot(atlas.contactX(), atlas.contactZ());
            assertTrue(far >= RealmAtlas.CONTACT_FROM && far <= RealmAtlas.CONTACT_TO, "contact at " + far + " with seed " + atlas.seed());
            long white = atlas.contactShire(NationId.CANDELIS);
            long black = atlas.contactShire(NationId.ORDVARG);
            assertEquals(NationId.CANDELIS, atlas.homelandOf(white));
            assertEquals(NationId.ORDVARG, atlas.homelandOf(black));
            double dx = atlas.centerX(RealmAtlas.shireX(black), RealmAtlas.shireZ(black)) - atlas.contactX();
            double dz = atlas.centerZ(RealmAtlas.shireX(black), RealmAtlas.shireZ(black)) - atlas.contactZ();
            double length = Math.hypot(dx, dz);
            // Three steps to either side one stands in the one land and in the other
            assertEquals(black, atlas.shireAt((int) Math.floor(atlas.contactX() + 3 * dx / length), (int) Math.floor(atlas.contactZ() + 3 * dz / length)));
            assertEquals(white, atlas.shireAt((int) Math.floor(atlas.contactX() - 3 * dx / length), (int) Math.floor(atlas.contactZ() - 3 * dz / length)));
        }
    }

    /** The nine cells around are enough: looking at 49 never finds a closer center. */
    @Test
    void nineCellsAreEnough() {
        RealmAtlas atlas = new RealmAtlas(-77L);
        Random rng = new Random(5L);
        for (int i = 0; i < 20_000; i++) {
            int x = rng.nextInt(200_000) - 100_000;
            int z = rng.nextInt(200_000) - 100_000;
            long best = 0L;
            double nearest = Double.POSITIVE_INFINITY;
            int cx = Math.floorDiv(x, RealmAtlas.SHIRE);
            int cz = Math.floorDiv(z, RealmAtlas.SHIRE);
            for (int sx = cx - 3; sx <= cx + 3; sx++) {
                for (int sz = cz - 3; sz <= cz + 3; sz++) {
                    double d = Math.hypot(atlas.centerX(sx, sz) - x - 0.5, atlas.centerZ(sx, sz) - z - 0.5);
                    if (d < nearest) {
                        nearest = d;
                        best = RealmAtlas.pack(sx, sz);
                    }
                }
            }
            assertEquals(best, atlas.shireAt(x, z), "at " + x + " " + z);
        }
    }

    /** Out to the edge of the world, on either side of zero. */
    @Test
    void edgeOfTheWorldIsLikeItsMiddle() {
        RealmAtlas atlas = new RealmAtlas(99L);
        int edge = 30_000_000;
        for (int x : new int[]{-edge, -edge + 511, -513, -512, -511, -1, 0, 1, 511, 512, edge - 1, edge}) {
            for (int z : new int[]{-edge, -6145, -6144, -1, 0, 6143, 6144, edge}) {
                long shire = atlas.shireAt(x, z);
                double dx = atlas.centerX(RealmAtlas.shireX(shire), RealmAtlas.shireZ(shire)) - x;
                double dz = atlas.centerZ(RealmAtlas.shireX(shire), RealmAtlas.shireZ(shire)) - z;
                assertTrue(Math.hypot(dx, dz) < 1.07 * RealmAtlas.SHIRE, "center too far at " + x + " " + z);
                long march = RealmAtlas.marchOf(shire);
                int index = RealmAtlas.indexInMarch(shire);
                assertTrue(index >= 0 && index < RealmAtlas.SHIRES_IN_MARCH);
                assertEquals(shire, RealmAtlas.shireOfMarch(march, index), "in and out of the march at " + x + " " + z);
                assertEquals(Math.floorDiv(RealmAtlas.shireX(shire), 12), RealmAtlas.shireX(march));
            }
        }
        assertEquals(-1, RealmAtlas.shireX(RealmAtlas.marchOf(RealmAtlas.pack(-1, 5))));
        assertEquals(-1, RealmAtlas.shireZ(RealmAtlas.pack(7, -1)));
    }

    /** All three kinds of land in quantity; and no row or column of shires belongs to one realm for miles. */
    @Test
    void landIsMixedAndWithoutStripes() {
        Map<NationId, Integer> total = new EnumMap<>(NationId.class);
        int size = 60;
        for (long seed = 1; seed <= 12; seed++) {
            RealmAtlas atlas = new RealmAtlas(seed);
            for (int turn = 0; turn < 2; turn++) {
                int uniform = 0;
                for (int row = -size; row < size; row++) {
                    Set<NationId> seen = new HashSet<>();
                    for (int i = -size; i < size; i++) {
                        NationId n = atlas.homelandOf(turn == 0 ? RealmAtlas.pack(row, i) : RealmAtlas.pack(i, row));
                        seen.add(n);
                        total.merge(n, 1, Integer::sum);
                    }
                    uniform += seen.size() == 1 ? 1 : 0;
                }
                assertTrue(uniform < size / 4, uniform + " rows of one color with seed " + seed);
            }
        }
        int all = total.values().stream().mapToInt(Integer::intValue).sum();
        for (NationId n : new NationId[]{NationId.NONE, NationId.CANDELIS, NationId.ORDVARG}) {
            assertTrue(total.getOrDefault(n, 0) > all / 8, n + " has " + total.get(n) + " of " + all);
        }
    }

    /** 120 ns in the design. The bound here is generous: what is tested is that nobody has made it search. */
    @Test
    void lookupIsCheap() {
        RealmAtlas atlas = new RealmAtlas(1234L);
        long sum = 0L;
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 12; round++) {
            long start = System.nanoTime();
            for (int i = 0; i < 100_000; i++) {
                sum += atlas.shireAt(i * 37 - 1_000_000, i * -53);
            }
            best = Math.min(best, System.nanoTime() - start);
        }
        assertNotEquals(0L, sum);
        assertTrue(best / 100_000 < 1000, best / 100_000 + " ns per lookup");
        System.out.println("shireAt: " + best / 100_000 + " ns");
    }

    @Test
    void villageKeepsItsColorAndItsName() {
        Set<Integer> colors = new HashSet<>();
        for (int i = 0; i < 400; i++) {
            long id = RealmAtlas.settlementId(5L, i * 300, 70, -i * 170);
            int color = RealmAtlas.villageStitchColor(id);
            assertNotEquals(0L, id);
            assertNotEquals(0, color);
            assertEquals(0, color >>> 24, "color with alpha");
            assertEquals(color, RealmAtlas.villageStitchColor(id));
            assertTrue(RealmAtlas.nameHead(id) >= 0 && RealmAtlas.nameHead(id) < RealmAtlas.HEADS);
            assertTrue(RealmAtlas.nameTail(id) >= 0 && RealmAtlas.nameTail(id) < RealmAtlas.TAILS);
            colors.add(color);
        }
        assertTrue(colors.size() >= 12, "only " + colors.size() + " colors");
    }
}
