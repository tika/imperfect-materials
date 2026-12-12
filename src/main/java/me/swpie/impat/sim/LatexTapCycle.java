package me.swpie.impat.sim;

/**
 * Pure simulation of a tapped rubber trunk's latex collection cup, free of game types.
 * The cup fills across {@link #MAX_FILL} discrete visual stages, taking {@link #TICKS_PER_STAGE} ticks per stage.
 */
public final class LatexTapCycle {
    public static final int MAX_FILL = 3;
    public static final int TICKS_PER_STAGE = 30;
    public static final int TOTAL_TICKS = MAX_FILL * TICKS_PER_STAGE;

    private int fill;
    private int progressTicks;

    public int fill() {
        return fill;
    }

    public int progressTicks() {
        return progressTicks;
    }

    public boolean isFull() {
        return fill >= MAX_FILL;
    }

    public int percent() {
        if (isFull()) return 100;
        int total = fill * TICKS_PER_STAGE + progressTicks;
        return Math.min(99, (total * 100) / TOTAL_TICKS);
    }

    /**
     * Advances the tap by one tick.
     *
     * @return true if the visible fill stage increased
     */
    public boolean tick() {
        if (isFull()) return false;
        progressTicks++;
        if (progressTicks >= TICKS_PER_STAGE) {
            progressTicks = 0;
            fill++;
            return true;
        }
        return false;
    }

    /** Collects a full cup of latex, resetting the cup to empty. Returns true if a full cup was collected. */
    public boolean collect() {
        if (!isFull()) return false;
        fill = 0;
        progressTicks = 0;
        return true;
    }

    /** Restores saved state, clamping both fields to valid bounds. */
    public void restore(int fill, int progressTicks) {
        this.fill = Math.clamp(fill, 0, MAX_FILL);
        this.progressTicks = this.fill >= MAX_FILL ? 0 : Math.clamp(progressTicks, 0, TICKS_PER_STAGE - 1);
    }
}
