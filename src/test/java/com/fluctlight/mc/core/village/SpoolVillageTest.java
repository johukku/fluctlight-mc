package com.fluctlight.mc.core.village;

import com.fluctlight.mc.core.arch.ArchAudit;
import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchGrid;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureAudit;
import com.fluctlight.mc.core.arch.FixtureKind;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SpoolVillageTest {
    private static ArchBlueprint plan;
    private static ArchGrid grid;
    private static List<ArchAudit.House> houses;
    private static final Set<String> SOLID = new HashSet<>();

    @BeforeAll
    static void build() {
        plan = SpoolVillage.draw();
        grid = ArchGrid.build(plan);
        houses = SpoolVillage.houses();
        for (Fixture f : plan.fixtures()) {
            if (f.kind().inTheWay() && f.kind() != FixtureKind.PANE || f.kind() == FixtureKind.BLOSSOM) {
                FixtureAudit.places(f).forEach(at -> SOLID.add(at[0] + " " + at[1] + " " + at[2]));
            }
        }
    }

    @Test
    void peopleCanLiveHere() {
        ArchAudit.Report report = ArchAudit.auditHouses(plan, grid, houses);
        System.out.println(report);
        assertTrue(report.passed(), report.toString());
        FixtureAudit.Report inside = FixtureAudit.audit(plan, grid);
        System.out.println(inside);
        assertTrue(inside.passes(), inside.toString());
        assertEquals(1, inside.bells());
        assertTrue(inside.beds() <= SpoolVillage.MOST_BEDS, inside.beds() + " beds");
        assertEquals(inside.beds(), SpoolVillage.beds().size());
    }

    @Test
    void thereAreTwentyFourHousesAndADoorToEach() {
        assertEquals(24, houses.size());
        Set<String> doors = new HashSet<>();
        plan.vows().doors().forEach(d -> doors.add(d.name()));
        for (ArchAudit.House h : houses) {
            assertTrue(doors.contains(h.name()), "no door to " + h.name());
            assertTrue(h.ridge() <= 2 * 13, h.name() + " is taller than the steps below the bell allow");
        }
        // Nobody on the west lane stands in the light of the tower
        houses.stream().filter(h -> h.name().startsWith("west lane")).forEach(h -> assertTrue(h.ridge() >= 14 && h.ridge() <= 16, h.toString()));
        // The boxes hold the eaves too, one cell on every side: those may pass over each other, walls may not
        for (int i = 0; i < houses.size(); i++) {
            for (int j = 0; j < i; j++) {
                Box a = houses.get(i).box();
                Box b = houses.get(j).box();
                assertFalse(a.x0() + 1 < b.x1() - 1 && b.x0() + 1 < a.x1() - 1 && a.z0() + 1 < b.z1() - 1 && b.z0() + 1 < a.z1() - 1,
                        houses.get(i) + " stands in " + houses.get(j));
            }
        }
    }

    @Test
    void theRoofOfTheInnPassesOverItsNeighboursAndCutsNoneOfThem() {
        for (int z = 22; z <= 23; z++) {
            assertEaves(15, 3, z);
            assertEaves(15, 9, z);
        }
        for (int z = 19; z <= 23; z++) {
            assertEaves(31, 5, z);
            assertEaves(31, 9, z);
        }
    }

    private static void assertEaves(int x, int y, int z) {
        BlockRole role = Cell.role(grid.cell(x, y, z));
        assertTrue(Set.of(BlockRole.TILE, BlockRole.COPPER, BlockRole.RIDGE).contains(role), role + " at " + x + " " + y + " " + z);
    }

    @Test
    void theBellHangsUnderTheSkyAndTheMastHasItsPlace() {
        Fixture bell = plan.fixtures().stream().filter(f -> f.kind() == FixtureKind.BELL).findFirst().orElseThrow();
        assertEquals(List.of(0, SpoolVillage.DAIS, 0), List.of(bell.x(), bell.y(), bell.z()));
        for (int y = SpoolVillage.DAIS + 1; y < SpoolVillage.BOUNDS.y1(); y++) {
            assertTrue(isFree(0, y, 0));
        }
        int[] seat = SpoolVillage.BANNER_SEAT;
        int below = grid.cell(seat[0], seat[1] - 1, seat[2]);
        assertTrue(Cell.isMass(below) && Cell.shape(below).name().equals("FULL"));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int up = 0; up < 7; up++) {
                    assertTrue(isFree(seat[0] + dx, seat[1] + up, seat[2] + dz), "something is in the way of the mast");
                }
            }
        }
    }

    @Test
    void theTowerOfTheWhiteWallIsSeenFromTheSquareTheStreetAndTheCornerWindow() {
        int[] s = SpoolVillage.spawn();
        assertTrue(isFree(s[0], s[1], s[2]) && isFree(s[0], s[1] + 1, s[2]));
        assertEquals(0, SpoolVillage.ground(s[0], s[2]));
        int seen = 0;
        for (double z = -18; z <= 18; z += 2) {
            for (double y = 20; y <= 84; y += 4) {
                assertTrue(y < 30 || sees(-20, 1.62, 0, -96, y, z) || Math.abs(z) > 8, "the street is not open at " + y + " " + z);
                seen += sees(s[0] + 0.5, 1.62, s[2] + 0.5, -96, y, z) ? 1 : 0;
            }
        }
        assertTrue(seen > 17 * 19 * 0.7, "from where a story begins one sees only " + seen + " of " + 17 * 19);
        int framed = 0;
        for (double y = 30; y <= 60; y += 5) {
            for (double z = -12; z <= 12; z += 4) {
                // From the bed one sees less, from the chair enough
                framed += sees(17.5, 6.62, 20.5, -96, y, z) ? 1 : 0;
            }
        }
        assertTrue(framed >= 40, "the corner window shows " + framed + " of 49 points of the tower");
    }

    @Test
    void theLandJoinsWhatIsAround() {
        Box b = SpoolVillage.BOUNDS;
        for (int x = b.x0(); x < b.x1(); x++) {
            assertEquals(0, SpoolVillage.ground(x, b.z0()));
            assertEquals(0, SpoolVillage.ground(x, b.z1() - 1));
        }
        int lowest = 0;
        for (int z = b.z0(); z < b.z1(); z++) {
            assertEquals(0, SpoolVillage.ground(b.x0(), z));
            assertEquals(0, SpoolVillage.ground(b.x1() - 1, z));
            for (int x = b.x0(); x < b.x1(); x++) {
                lowest = Math.min(lowest, SpoolVillage.ground(x, z));
            }
        }
        assertEquals(-4, lowest);
    }

    /** Roofs and walls keep the colour of clay, lime and stone whatever the village mends with. */
    @Test
    void onlyClothTakesTheColourOfTheYarn() {
        ArchBlueprint other = SpoolVillage.draw(VillageCloth.of(0, 2));
        assertEquals(grid, ArchGrid.build(other));
        assertEquals(plan.fixtures().size(), other.fixtures().size());
        for (int x = -60; x < 60; x++) {
            for (int z = -40; z < 60; z++) {
                for (int y = 0; y < 16; y++) {
                    BlockRole role = Cell.role(grid.cell(x, y, z));
                    assertFalse(role == BlockRole.CLOTH || role == BlockRole.CLOTH_MARK || role == BlockRole.AWNING);
                }
            }
        }
    }

    private static boolean isFree(int x, int y, int z) {
        return Cell.isVoid(grid.cell(x, y, z)) && !SOLID.contains(x + " " + y + " " + z);
    }

    private static boolean sees(double x, double y, double z, double tx, double ty, double tz) {
        double far = Math.sqrt((tx - x) * (tx - x) + (ty - y) * (ty - y) + (tz - z) * (tz - z));
        for (double t = 0; t < far; t += 0.1) {
            if (!isFree((int) Math.floor(x + (tx - x) * t / far), (int) Math.floor(y + (ty - y) * t / far), (int) Math.floor(z + (tz - z) * t / far))) {
                return false;
            }
        }
        return true;
    }
}
