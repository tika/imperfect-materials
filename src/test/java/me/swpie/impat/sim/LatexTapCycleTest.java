package me.swpie.impat.sim;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LatexTapCycleTest {
    @Nested
    class FillingAndCollecting {
        @Test
        void fillsAcrossStagesAndStopsWhenFull() {
            LatexTapCycle cycle = new LatexTapCycle();
            int stageChanges = 0;
            for (int i = 0; i < LatexTapCycle.TOTAL_TICKS + 20; i++) {
                if (cycle.tick()) stageChanges++;
            }
            assertEquals(LatexTapCycle.MAX_FILL, stageChanges);
            assertEquals(LatexTapCycle.MAX_FILL, cycle.fill());
            assertEquals(0, cycle.progressTicks());
            assertTrue(cycle.isFull());
            assertEquals(100, cycle.percent());
        }

        @Test
        void collectRequiresFullCupAndResetsToEmpty() {
            LatexTapCycle cycle = new LatexTapCycle();
            for (int i = 0; i < LatexTapCycle.TOTAL_TICKS - 1; i++) {
                cycle.tick();
            }
            assertFalse(cycle.isFull());
            assertFalse(cycle.collect());

            assertTrue(cycle.tick());
            assertTrue(cycle.isFull());
            assertTrue(cycle.collect());
            assertEquals(0, cycle.fill());
            assertEquals(0, cycle.progressTicks());
            assertFalse(cycle.isFull());
            assertFalse(cycle.collect());
        }
    }

    @Nested
    class Restore {
        @Test
        void clampsInvalidValuesAndClearsProgressWhenFull() {
            LatexTapCycle cycle = new LatexTapCycle();
            cycle.restore(99, 50);
            assertEquals(LatexTapCycle.MAX_FILL, cycle.fill());
            assertEquals(0, cycle.progressTicks());

            cycle.restore(-1, -5);
            assertEquals(0, cycle.fill());
            assertEquals(0, cycle.progressTicks());

            cycle.restore(2, LatexTapCycle.TICKS_PER_STAGE - 1);
            assertEquals(2, cycle.fill());
            assertEquals(LatexTapCycle.TICKS_PER_STAGE - 1, cycle.progressTicks());
            assertTrue(cycle.tick());
            assertTrue(cycle.isFull());
        }
    }
}
