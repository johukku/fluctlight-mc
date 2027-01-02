package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.ArchAudit.Report;
import com.fluctlight.mc.core.arch.ArchBlueprint.Approach;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.Draft.Masonry;
import com.fluctlight.mc.core.arch.kit.BlackGrandGate;
import com.fluctlight.mc.core.arch.kit.CanopyBridgePrototype;
import com.fluctlight.mc.core.arch.kit.MonumentalKit;
import com.fluctlight.mc.core.arch.kit.WhiteGrandGate;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** What is built from now on passes every gate. What was built before does not, and the auditor can say why. */
class ArchAuditTest {
    @TestFactory
    Stream<DynamicTest> everyPrototypePassesEveryGate() {
        List<ArchBlueprint> all = MonumentalKit.all();
        assertEquals(List.of("WhiteCurtainWall", "BlackCurtainWall", "WhiteGrandGate", "BlackGrandGate", "CanopyBridgePrototype"), all.stream().map(ArchBlueprint::name).toList());
        return all.stream().map(plan -> DynamicTest.dynamicTest(plan.name(), () -> {
            Report report = ArchAudit.audit(plan, ArchGrid.build(plan));
            System.out.println(report);
            assertEquals(16, report.gates().size());
            assertTrue(report.passed(), report.toString());
            // Not by being empty
            assertFalse(plan.vows().doors().isEmpty());
            assertFalse(plan.vows().lanes().isEmpty());
            assertFalse(plan.vows().fronts().isEmpty());
            assertTrue(plan.routes().nodes().size() >= 12);
        }));
    }

    @Test
    void theValleyOfOldDoesNotPass() {
        Report report = ValleyVoxels.audit();
        System.out.println(report);
        assertFalse(report.passed());
        assertTrue(report.failures().containsAll(List.of("seams", "accent", "screen at 200 m", "floors on foot", "roads on horseback", "open flank")), report.toString());
        assertTrue(report.gate("seams").value() > 2 * 0.25 - 0.05, "its walls were speckled: " + report.gate("seams"));
        // It was small, not badly laid: an auditor who finds fault with everything is no use either
        assertTrue(report.gate("floating blocks").passed());
        assertTrue(report.gate("floating water").passed());
    }

    @Test
    void thePrototypesHaveTheSizeThatWasOrdered() {
        ArchBlueprint white = WhiteGrandGate.draw();
        assertEquals(152, white.bounds().width());
        assertEquals(139, white.bounds().y1());
        ArchBlueprint black = BlackGrandGate.draw();
        assertEquals(224, black.bounds().width());
        assertEquals(120, black.bounds().y1());
        ArchBlueprint bridge = CanopyBridgePrototype.draw();
        assertEquals(384, bridge.bounds().width());
        assertEquals(93, CanopyBridgePrototype.DECK - CanopyBridgePrototype.BED);
        ArchBlueprint.Lane square = bridge.vows().lanes().stream().filter(l -> l.name().equals("square")).findFirst().orElseThrow();
        assertEquals(192, square.x1() - square.x0());
        assertEquals(224, square.z1() - square.z0());
        for (ArchBlueprint gate : List.of(white, black)) {
            ArchBlueprint.Lane road = gate.vows().lanes().stream().filter(l -> l.name().equals("road")).findFirst().orElseThrow();
            assertEquals(48, road.x1() - road.x0(), gate.name());
        }
    }

    // ---- The auditor itself ---------------------------------------------------------------------------

    /** A plain box, or the same with something wrong with it. */
    private static Report box(java.util.function.Consumer<Draft> flaw, Masonry masonry) {
        Draft d = new Draft(ArchStyle.CANDELIS);
        d.mass(new Box(0, -1, 0, 64, 32, 16), masonry);
        flaw.accept(d);
        d.entry(-2, 0, 0).lane("road", 0, 20, 64, 24, 0, 6);
        ArchBlueprint plan = d.finish("box", new Box(0, -1, 0, 64, 40, 32), Site.flat(0), Side.SOUTH, new int[]{0, 64, 0, 32}, new Approach(32, 1.62, 216, 32, 16));
        return ArchAudit.audit(plan, ArchGrid.build(plan));
    }

    @Test
    void aPlainBoxIsTurnedDownForBeingPlain() {
        Report r = box(d -> {
        }, Masonry.of(BlockRole.ASHLAR));
        assertTrue(r.failures().containsAll(List.of("depth layers", "relief", "screen at 200 m", "blank wall")), r.toString());
        assertEquals(0.0, r.gate("seams").value());
        assertEquals(32.0, r.gate("blank wall").value() + 20.0, "twelve blocks up is as far as somebody looks");
    }

    @Test
    void speckledStoneIsFound() {
        Report r = box(d -> {
        }, (x, y, z) -> (x + y + z & 1) == 0 ? BlockRole.ASHLAR : BlockRole.TRIM);
        assertEquals(1.0, r.gate("seams").value(), 1e-9);
        assertFalse(r.gate("seams").passed());
    }

    @Test
    void tooMuchGoldIsFound() {
        Report r = box(d -> d.paint(new Box(0, 0, 15, 64, 4, 16), BlockRole.ACCENT), Masonry.of(BlockRole.ASHLAR));
        assertFalse(r.gate("accent").passed());
    }

    @Test
    void aFloorWithoutStairsAndABlockedRoadAreFound() {
        Report r = box(d -> {
            d.carve(new Box(4, 8, 4, 12, 12, 12)).paint(new Box(4, 7, 4, 12, 8, 12), BlockRole.FLOOR);
            d.mass(new Box(30, 0, 20, 31, 2, 21), Masonry.of(BlockRole.TRIM));
        }, Masonry.of(BlockRole.ASHLAR));
        assertEquals(0.0, r.gate("floors on foot").value());
        assertFalse(r.gate("roads on horseback").passed());
    }

    @Test
    void aGreatStoneInTheAirIsFound() {
        // Larger than what the sweep ties up by itself: that is a mistake in the drawing
        Report r = box(d -> d.mass(new Box(10, 36, 20, 30, 38, 24), Masonry.of(BlockRole.TRIM)), Masonry.of(BlockRole.ASHLAR));
        assertEquals(160.0, r.gate("floating blocks").value());
    }
}
