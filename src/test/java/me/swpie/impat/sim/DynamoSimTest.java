package me.swpie.impat.sim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DynamoSimTest {
    @Test
    void generatesSteadyPowerWhileDrivenAndStopsWhenIdle() {
        DynamoSim dynamo = new DynamoSim();
        assertFalse(dynamo.isGenerating());
        assertFalse(dynamo.tick());
        assertEquals(0, dynamo.stored());

        dynamo.driveStroke();
        assertTrue(dynamo.isGenerating());
        assertTrue(dynamo.tick());
        assertEquals(DynamoSim.OUTPUT_PER_TICK, dynamo.stored());
        assertEquals(90, dynamo.extract(90));
        assertEquals(DynamoSim.OUTPUT_PER_TICK - 90, dynamo.stored());

        for (int i = 0; i < DynamoSim.ACTIVE_WINDOW; i++) {
            dynamo.tick();
        }
        assertFalse(dynamo.isGenerating());
        assertEquals(DynamoSim.CAPACITY, dynamo.stored());
    }

    @Test
    void clampsRestoredState() {
        DynamoSim dynamo = new DynamoSim();
        dynamo.restore(9999, 999);
        assertEquals(DynamoSim.CAPACITY, dynamo.stored());
        assertEquals(DynamoSim.ACTIVE_WINDOW, dynamo.activeTicks());
    }
}
