package me.swpie.impat.sim;

/**
 * Pure simulation of a standalone waterwheel's mechanical drive cycle, free of game types.
 * While adjacent flowing water turns the wheel, it emits a cam stroke pulse every {@link #STROKE_PERIOD} ticks.
 */
public final class WaterwheelDrive {
    /** Ticks between consecutive cam strokes while the wheel is spinning. */
    public static final int STROKE_PERIOD = 12;

    private boolean spinning;
    private int cycleTicks;

    public boolean isSpinning() {
        return spinning;
    }

    public int cycleTicks() {
        return cycleTicks;
    }

    /**
     * Advances the wheel by one tick.
     *
     * @param hasFlowingWater whether adjacent flowing water is present this tick
     * @return true on ticks when the cam completes a revolution and delivers a stroke pulse
     */
    public boolean tick(boolean hasFlowingWater) {
        if (!hasFlowingWater) {
            spinning = false;
            cycleTicks = 0;
            return false;
        }
        spinning = true;
        cycleTicks++;
        if (cycleTicks >= STROKE_PERIOD) {
            cycleTicks = 0;
            return true;
        }
        return false;
    }

    /** Restores saved state, clamping the cycle counter to valid bounds. */
    public void restore(boolean spinning, int cycleTicks) {
        this.spinning = spinning;
        this.cycleTicks = spinning ? Math.clamp(cycleTicks, 0, STROKE_PERIOD - 1) : 0;
    }
}
