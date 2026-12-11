package me.swpie.impat.sim;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaterwheelDriveTest {
    @Nested
    class SpinningAndPulses {
        @Test
        void staysIdleWithoutFlowingWater() {
            WaterwheelDrive drive = new WaterwheelDrive();
            for (int i = 0; i < WaterwheelDrive.STROKE_PERIOD * 2; i++) {
                assertFalse(drive.tick(false));
                assertFalse(drive.isSpinning());
                assertEquals(0, drive.cycleTicks());
            }
        }

        @Test
        void emitsSteadyPulseEveryStrokePeriod() {
            WaterwheelDrive drive = new WaterwheelDrive();
            int pulses = 0;
            for (int tick = 1; tick <= WaterwheelDrive.STROKE_PERIOD * 3; tick++) {
                boolean pulsed = drive.tick(true);
                assertTrue(drive.isSpinning());
                if (tick % WaterwheelDrive.STROKE_PERIOD == 0) {
                    assertTrue(pulsed, "expected pulse on tick " + tick);
                    assertEquals(0, drive.cycleTicks());
                    pulses++;
                } else {
                    assertFalse(pulsed, "unexpected pulse on tick " + tick);
                    assertEquals(tick % WaterwheelDrive.STROKE_PERIOD, drive.cycleTicks());
                }
            }
            assertEquals(3, pulses);
        }

        @Test
        void stopsAndResetsCycleWhenWaterStops() {
            WaterwheelDrive drive = new WaterwheelDrive();
            for (int i = 0; i < WaterwheelDrive.STROKE_PERIOD - 1; i++) {
                assertFalse(drive.tick(true));
            }
            assertTrue(drive.isSpinning());
            assertEquals(WaterwheelDrive.STROKE_PERIOD - 1, drive.cycleTicks());

            assertFalse(drive.tick(false));
            assertFalse(drive.isSpinning());
            assertEquals(0, drive.cycleTicks());
        }
    }

    @Nested
    class Restore {
        @Test
        void preservesMidCycleSpinningState() {
            WaterwheelDrive drive = new WaterwheelDrive();
            drive.restore(true, WaterwheelDrive.STROKE_PERIOD - 2);
            assertTrue(drive.isSpinning());
            assertEquals(WaterwheelDrive.STROKE_PERIOD - 2, drive.cycleTicks());

            assertFalse(drive.tick(true));
            assertTrue(drive.tick(true));
            assertEquals(0, drive.cycleTicks());
        }

        @Test
        void clampsCycleTicksWhenSpinning() {
            WaterwheelDrive drive = new WaterwheelDrive();
            drive.restore(true, 999);
            assertEquals(WaterwheelDrive.STROKE_PERIOD - 1, drive.cycleTicks());

            drive.restore(true, -5);
            assertEquals(0, drive.cycleTicks());
        }

        @Test
        void clearsCycleTicksWhenStopped() {
            WaterwheelDrive drive = new WaterwheelDrive();
            drive.restore(false, 5);
            assertFalse(drive.isSpinning());
            assertEquals(0, drive.cycleTicks());
        }
    }
}
