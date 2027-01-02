package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.RouteGraph.Node;
import com.fluctlight.mc.core.arch.RouteGraph.Route;
import com.fluctlight.mc.core.arch.RouteGraph.Traveller;
import com.fluctlight.mc.core.arch.kit.CanopyBridgePrototype;
import com.fluctlight.mc.core.arch.kit.MonumentalKit;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Above one another is not the same place. */
class RouteGraphTest {
    private static final RouteGraph BRIDGE = CanopyBridgePrototype.draw().routes();

    @Test
    void whoeverStandsUnderTheBridgeIsUnderTheBridge() {
        assertSame(Layer.UNDER_ROAD, BRIDGE.nearest(5, 96, 0).layer());
        assertSame(Layer.BRIDGE_DECK, BRIDGE.nearest(5, 144, 0).layer());
        assertSame(Layer.VALLEY_FLOOR, BRIDGE.nearest(88, 56, 90).layer());
        assertEquals(96, BRIDGE.nearest(0, 99, 0).y(), "a little above the old road is still the old road");
    }

    @Test
    void theStairsLeadFromTheValleyToTheSquare() {
        Node valley = BRIDGE.node("valley/east/south");
        Node deck = BRIDGE.node("deck/middle");
        Route way = BRIDGE.route(valley, deck, Traveller.ON_FOOT);
        assertNotNull(way);
        Set<Layer> layers = way.nodes().stream().map(Node::layer).collect(Collectors.toCollection(() -> EnumSet.noneOf(Layer.class)));
        assertTrue(layers.contains(Layer.INTERIOR_STAIR), layers.toString());
        assertTrue(way.nodes().stream().anyMatch(n -> n.y() == CanopyBridgePrototype.UNDER), "past the floor of the old road");
        assertNull(BRIDGE.route(valley, deck, Traveller.MOUNTED), "no horse climbs a stair");
        assertNotNull(BRIDGE.route(BRIDGE.node("deck/west"), BRIDGE.node("deck/east"), Traveller.MOUNTED));
        assertNotNull(BRIDGE.route(BRIDGE.node("under/west"), BRIDGE.node("under/east"), Traveller.WITH_BANNER));
        assertNotNull(BRIDGE.route(BRIDGE.node("under/west"), deck, Traveller.ON_FOOT), "from the old road to the square");
    }

    @Test
    void everyPlaceOfEveryBuildingIsConnected() {
        for (ArchBlueprint plan : MonumentalKit.all()) {
            RouteGraph g = plan.routes();
            for (Node n : g.nodes()) {
                boolean gates = plan.name().endsWith("CurtainWall") && n.layer() == Layer.ROAD;
                assertTrue(gates || g.route(g.node(0), n, Traveller.ON_FOOT) != null, plan.name() + ": nobody gets to " + n.name());
            }
        }
    }

    @Test
    void anEdgeKnowsWhoFitsThrough() {
        RouteGraph g = small();
        assertEquals(20.0, g.route(g.node("a"), g.node("b"), Traveller.ON_FOOT).length(), 1e-9);
        assertEquals(40.0, g.route(g.node("a"), g.node("b"), Traveller.MOUNTED).length(), 1e-9);
        assertNull(g.route(g.node("b"), g.node("alone"), Traveller.ON_FOOT));
        assertNull(g.node("nowhere"));
    }

    private static RouteGraph small() {
        RouteGraph.Builder b = new RouteGraph.Builder();
        b.node("a", 0, 0, 0, Layer.ROAD);
        b.node("b", 20, 0, 0, Layer.ROAD);
        b.node("c", 10, 0, 0, Layer.ROAD);
        b.node("d", 0, 0, 10, Layer.ROAD);
        b.node("e", 20, 0, 10, Layer.ROAD);
        b.node("alone", 0, 9, 0, Layer.PARAPET);
        b.join("a", "c", Layer.INTERIOR, 2, 3, false).join("c", "b", Layer.INTERIOR, 2, 3, false);
        b.join("a", "d", Layer.ROAD, 8, 9, true).join("d", "e", Layer.ROAD, 8, 9, true).join("e", "b", Layer.ROAD, 8, 9, true);
        assertThrows(IllegalArgumentException.class, () -> b.node("a", 1, 1, 1, Layer.ROAD));
        assertThrows(IllegalArgumentException.class, () -> b.join("a", "nowhere", Layer.ROAD, 1, 1, false));
        return b.build();
    }

    @Test
    void anAnswerTakesLessThanAMillisecond() {
        // As large as a whole capital: 40 by 40 crossings on two levels
        RouteGraph.Builder b = new RouteGraph.Builder();
        int n = 40;
        for (int level = 0; level < 2; level++) {
            for (int i = 0; i < n * n; i++) {
                b.node(level + "/" + i, i % n * 16, level * 12, i / n * 16, level == 0 ? Layer.UNDER_ROAD : Layer.BRIDGE_DECK);
            }
        }
        for (int level = 0; level < 2; level++) {
            for (int i = 0; i < n * n; i++) {
                if (i % n + 1 < n) {
                    b.join(level + "/" + i, level + "/" + (i + 1), Layer.ROAD, 8, 8, true);
                }
                if (i + n < n * n) {
                    b.join(level + "/" + i, level + "/" + (i + n), Layer.ROAD, 8, 8, true);
                }
            }
        }
        b.join("0/0", "1/0", Layer.INTERIOR_STAIR, 3, 3, false);
        RouteGraph g = b.build();
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 300; i++) {
            long t = System.nanoTime();
            Route way = g.route(g.nearest(600, 0, 600), g.nearest(300, 12, 320), Traveller.ON_FOOT);
            best = Math.min(best, System.nanoTime() - t);
            assertNotNull(way);
            assertSame(Layer.BRIDGE_DECK, way.nodes().getLast().layer());
        }
        assertTrue(best < 1_000_000L, best + " ns");
    }
}
