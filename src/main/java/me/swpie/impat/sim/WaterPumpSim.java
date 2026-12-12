package me.swpie.impat.sim;

/**
 * Pure simulation of a mechanically driven water pump, free of game types.
 * Without a fitted rubber gasket ({@code sealed == false}), driving the pump with water at its intake leaks
 * instead of discharging. Once sealed, each drive stroke with water at the intake and room above discharges water.
 */
public final class WaterPumpSim {
    /** Ticks a leak or run state stays visible after the last drive stroke. */
    public static final int ACTIVE_WINDOW = 24;

    public enum Outcome {
        NO_WATER,
        LEAKED,
        PUMPED,
        BLOCKED
    }

    private boolean sealed;
    private boolean leaking;
    private boolean running;
    private int activeTicks;

    public boolean isSealed() {
        return sealed;
    }

    public boolean isLeaking() {
        return leaking;
    }

    public boolean isRunning() {
        return running;
    }

    public int activeTicks() {
        return activeTicks;
    }

    public void setSealed(boolean sealed) {
        this.sealed = sealed;
        if (sealed) {
            this.leaking = false;
        } else {
            this.running = false;
        }
    }

    /** Applies one mechanical drive stroke from an adjacent waterwheel. */
    public Outcome driveStroke(boolean hasWaterIntake, boolean canDischarge) {
        if (!hasWaterIntake) {
            leaking = false;
            running = false;
            activeTicks = 0;
            return Outcome.NO_WATER;
        }
        activeTicks = ACTIVE_WINDOW;
        if (!sealed) {
            leaking = true;
            running = false;
            return Outcome.LEAKED;
        }
        leaking = false;
        running = true;
        return canDischarge ? Outcome.PUMPED : Outcome.BLOCKED;
    }

    /** Advances decay timers by one tick. Returns true if leaking or running changed. */
    public boolean tick() {
        if (activeTicks <= 0) return false;
        activeTicks--;
        if (activeTicks == 0) {
            boolean changed = leaking || running;
            leaking = false;
            running = false;
            return changed;
        }
        return false;
    }

    /** Restores saved state, keeping flags consistent with {@code sealed} and {@code activeTicks}. */
    public void restore(boolean sealed, boolean leaking, boolean running, int activeTicks) {
        this.sealed = sealed;
        this.activeTicks = Math.clamp(activeTicks, 0, ACTIVE_WINDOW);
        if (this.activeTicks == 0) {
            this.leaking = false;
            this.running = false;
        } else {
            this.leaking = !sealed && leaking;
            this.running = sealed && running;
        }
    }
}
