package me.swpie.impat.sim;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CableThermalSimTest {
    @Nested
    class QuantitativeContrast {
        @Test
        void crudeCopperHandlesShortSingleLampButFailsFastOnTwoLamps() {
            // Grade D (index 0, 50 FE/t): holds 1 lamp (45 FE/t) at 1 block cleanly.
            CableThermalSim shortRun = new CableThermalSim(0);
            for (int t = 0; t < 100; t++) {
                assertFalse(shortRun.tick(45, 1));
            }
            assertEquals(0, shortRun.visualStage());
            assertFalse(shortRun.isBurnedOut());

            // Same Grade D on 2 lamps (90 FE/t): visibly warms, glows hot, and trips within 2 seconds (<= 40 ticks).
            CableThermalSim overloaded = new CableThermalSim(0);
            boolean sawWarm = false;
            boolean sawHot = false;
            int burnoutTick = -1;
            for (int t = 1; t <= 40; t++) {
                boolean tripped = overloaded.tick(90, 1);
                if (overloaded.visualStage() == 1) sawWarm = true;
                if (overloaded.visualStage() == 2) sawHot = true;
                if (tripped) {
                    burnoutTick = t;
                    break;
                }
            }
            assertTrue(sawWarm, "should show warm stage before burnout");
            assertTrue(sawHot, "should show glowing hot stage before burnout");
            assertTrue(burnoutTick > 0 && burnoutTick <= 40, "burnout should occur within 2 seconds, was tick " + burnoutTick);
            assertEquals(3, overloaded.visualStage());
        }

        @Test
        void longRunResistanceTripsLowGradeWhileHighGradeHoldsSteady() {
            // 1 lamp (45 FE/t) at 6 blocks = 45 + 5*6 = 75 FE/t effective load.
            CableThermalSim gradeC = new CableThermalSim(1); // 70 FE/t rating
            CableThermalSim gradeA = new CableThermalSim(3); // 140 FE/t rating
            boolean cBurned = false;
            for (int t = 0; t < 60; t++) {
                if (gradeC.tick(45, 6)) cBurned = true;
                assertFalse(gradeA.tick(45, 6));
            }
            assertTrue(cBurned, "Grade C should burn out on a 6-block run");
            assertEquals(0, gradeA.visualStage(), "Grade A should stay cool on the same 6-block run");
            assertTrue(gradeA.rating() >= gradeC.rating() * 2, "Grade A should have >=2x rating of Grade C");
        }

        @Test
        void spliceAndGradeUpgradeRecoverCleanly() {
            CableThermalSim cable = new CableThermalSim(0);
            for (int t = 0; t < 30; t++) cable.tick(90, 1);
            assertTrue(cable.isBurnedOut());

            assertTrue(cable.splice());
            assertFalse(cable.isBurnedOut());
            assertEquals(0, cable.visualStage());

            cable.setGradeIndex(3); // Upgrade to Grade A
            for (int t = 0; t < 100; t++) {
                assertFalse(cable.tick(90, 4));
            }
            assertEquals(0, cable.visualStage());
        }
    }
}
