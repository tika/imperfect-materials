package me.swpie.impat.sim;

/**
 * Pure simulation of a waterwheel-driven electrical dynamo, free of game types.
 * Each mechanical drive stroke keeps the rotor spinning for {@link #ACTIVE_WINDOW} ticks,
 * generating {@link #OUTPUT_PER_TICK} FE/t into an internal buffer.
 */
public final class DynamoSim {
    public static final int CAPACITY = 600;
    public static final int OUTPUT_PER_TICK = 120;
    public static final int ACTIVE_WINDOW = 24;

    private int stored;
    private int activeTicks;

    public int stored() {
        return stored;
    }

    public int activeTicks() {
        return activeTicks;
    }

    public boolean isGenerating() {
        return activeTicks > 0;
    }

    /** Applies one mechanical stroke from an adjacent waterwheel. */
    public void driveStroke() {
        activeTicks = ACTIVE_WINDOW;
    }

    /** Advances by one tick, generating FE while the rotor is turning. */
    public boolean tick() {
        if (activeTicks <= 0) return false;
        activeTicks--;
        int before = stored;
        stored = Math.min(CAPACITY, stored + OUTPUT_PER_TICK);
        return stored != before || activeTicks == 0;
    }

    /** Extracts up to {@code maxAmount} FE from the internal buffer. */
    public int extract(int maxAmount) {
        if (maxAmount <= 0 || stored <= 0) return 0;
        int taken = Math.min(stored, maxAmount);
        stored -= taken;
        return taken;
    }

    public void restore(int stored, int activeTicks) {
        this.stored = Math.clamp(stored, 0, CAPACITY);
        this.activeTicks = Math.clamp(activeTicks, 0, ACTIVE_WINDOW);
    }
}
