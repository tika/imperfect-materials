package me.swpie.impat.sim;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaterPumpSimTest {
    @Nested
    class GasketAndPumping {
        @Test
        void leaksWhenUnsealedWithWaterIntake() {
            WaterPumpSim pump = new WaterPumpSim();
            assertEquals(WaterPumpSim.Outcome.LEAKED, pump.driveStroke(true, true));
            assertTrue(pump.isLeaking());
            assertFalse(pump.isRunning());
            assertEquals(WaterPumpSim.ACTIVE_WINDOW, pump.activeTicks());
        }

        @Test
        void stopsLeakingAndPumpsOnceGasketIsFitted() {
            WaterPumpSim pump = new WaterPumpSim();
            assertEquals(WaterPumpSim.Outcome.LEAKED, pump.driveStroke(true, true));
            assertTrue(pump.isLeaking());

            pump.setSealed(true);
            assertFalse(pump.isLeaking());

            assertEquals(WaterPumpSim.Outcome.PUMPED, pump.driveStroke(true, true));
            assertTrue(pump.isRunning());
            assertFalse(pump.isLeaking());

            assertEquals(WaterPumpSim.Outcome.BLOCKED, pump.driveStroke(true, false));
            assertTrue(pump.isRunning());
        }

        @Test
        void staysIdleWithoutIntakeWaterAndDecaysAfterDriveStops() {
            WaterPumpSim pump = new WaterPumpSim();
            pump.setSealed(true);
            assertEquals(WaterPumpSim.Outcome.NO_WATER, pump.driveStroke(false, true));
            assertFalse(pump.isRunning());

            assertEquals(WaterPumpSim.Outcome.PUMPED, pump.driveStroke(true, true));
            for (int i = 0; i < WaterPumpSim.ACTIVE_WINDOW - 1; i++) {
                assertFalse(pump.tick());
                assertTrue(pump.isRunning());
            }
            assertTrue(pump.tick());
            assertFalse(pump.isRunning());
            assertEquals(0, pump.activeTicks());
        }
    }

    @Nested
    class Restore {
        @Test
        void enforcesConsistencyBetweenSealedAndFlags() {
            WaterPumpSim pump = new WaterPumpSim();
            pump.restore(true, true, true, 10);
            assertTrue(pump.isSealed());
            assertFalse(pump.isLeaking());
            assertTrue(pump.isRunning());
            assertEquals(10, pump.activeTicks());

            pump.restore(false, true, true, 0);
            assertFalse(pump.isLeaking());
            assertFalse(pump.isRunning());
        }
    }
}
