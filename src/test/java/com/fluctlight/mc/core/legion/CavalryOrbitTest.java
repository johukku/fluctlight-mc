package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import static com.fluctlight.mc.core.legion.CavalryPosture.CLUSTER_SKIRMISH;
import static com.fluctlight.mc.core.legion.CavalryPosture.DISPERSED_ENCIRCLE;
import static org.junit.jupiter.api.Assertions.*;

class CavalryOrbitTest {
    @Test
    void theyKeepOutOfReach() {
        for (double spread = 0.0; spread <= 20.0; spread += 0.5) {
            double wide = CavalryOrbit.radius(DISPERSED_ENCIRCLE, spread);
            double near = CavalryOrbit.radius(CLUSTER_SKIRMISH, spread);
            assertTrue(wide >= 16.0 && wide <= 22.0, "" + wide);
            assertTrue(near >= 14.0 && near <= 20.0, "" + near);
            assertTrue(near > FormationDoctrine.DEFAULT.profile().braceTriggerDistance() - 1e-9 || spread > 0.0);
        }
    }

    @Test
    void manyAreAllAroundAndFewAreCloseTogether() {
        for (int riders = 2; riders <= 8; riders++) {
            for (int i = 1; i < riders; i++) {
                double apart = CavalryOrbit.offset(DISPERSED_ENCIRCLE, i, riders, 18.0) - CavalryOrbit.offset(DISPERSED_ENCIRCLE, i - 1, riders, 18.0);
                assertEquals(2.0 * Math.PI / riders, apart, 1e-9);
                double behind = CavalryOrbit.offset(CLUSTER_SKIRMISH, i, riders, 16.0) - CavalryOrbit.offset(CLUSTER_SKIRMISH, i - 1, riders, 16.0);
                assertEquals(CavalryOrbit.NOSE_TO_TAIL, behind * 16.0, 1e-9);
            }
            assertEquals(0.0, CavalryOrbit.offset(CLUSTER_SKIRMISH, 0, riders, 16.0) + CavalryOrbit.offset(CLUSTER_SKIRMISH, riders - 1, riders, 16.0), 1e-9);
        }
        assertEquals(0.0, CavalryOrbit.offset(DISPERSED_ENCIRCLE, 0, 1, 18.0));
    }

    /** From wherever a rider starts, it comes to its place on the circle, and stays with it. */
    @Test
    void everyoneFindsItsPlace() {
        CavalryOrbit.Rein rein = new CavalryOrbit.Rein();
        for (int way = -1; way <= 1; way += 2) {
            for (int start = 0; start < 360; start += 30) {
                for (double from : new double[]{0.0, 6.0, 18.0, 40.0}) {
                    double x = from * Math.cos(Math.toRadians(start));
                    double z = from * Math.sin(Math.toRadians(start));
                    double wanted = 0.0;
                    for (int t = 0; t < 900; t++) {
                        wanted += way * CavalryOrbit.turning(18.0);
                        CavalryOrbit.steer(x, z, 18.0, wanted, way, rein);
                        assertEquals(1.0, Math.hypot(rein.x, rein.z), 1e-9);
                        assertTrue(rein.pace >= CavalryOrbit.SLOWEST - 1e-9 && rein.pace <= CavalryOrbit.FASTEST + 1e-9);
                        x += rein.x * rein.pace;
                        z += rein.z * rein.pace;
                    }
                    String all = "from " + from + " at " + start + ", way " + way;
                    assertEquals(18.0, Math.hypot(x, z), 1.0, all);
                    assertEquals(0.0, CavalryOrbit.wrap(Math.atan2(z, x) - wanted), 0.25, all);
                }
            }
        }
    }

    @Test
    void anglesAreWrapped() {
        for (double a = -20.0; a <= 20.0; a += 0.1) {
            double w = CavalryOrbit.wrap(a);
            assertTrue(w >= -Math.PI && w <= Math.PI);
            assertEquals(Math.sin(a), Math.sin(w), 1e-9);
            assertEquals(Math.cos(a), Math.cos(w), 1e-9);
        }
    }
}
