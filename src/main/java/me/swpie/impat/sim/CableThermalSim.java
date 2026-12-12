package me.swpie.impat.sim;

/**
 * Pure thermal and failure model for a rubber-insulated copper cable segment, free of game types.
 * Higher-grade copper carries more current safely; sustained overload heats the cable through visible
 * warning stages and trips/burns out the segment until spliced or upgraded.
 */
public final class CableThermalSim {
    /** Extra effective thermal load per block of cable distance from the source. */
    public static final int RESISTANCE_PER_HOP = 6;
    /** Thermal units required to trip/burn out an overloaded cable segment. */
    public static final int BURNOUT_HEAT = 40;
    private static final int[] GRADE_RATINGS = {50, 70, 100, 140, 200};

    private int gradeIndex;
    private int heat;
    private boolean burnedOut;
    private int lastLoad;

    public CableThermalSim(int gradeIndex) {
        this.gradeIndex = clampGrade(gradeIndex);
    }

    public static int ratingForGrade(int gradeIndex) {
        return GRADE_RATINGS[clampGrade(gradeIndex)];
    }

    public static int effectiveLoad(int transferredFe, int hopDistance) {
        if (transferredFe <= 0) return 0;
        return transferredFe + Math.max(0, hopDistance - 1) * RESISTANCE_PER_HOP;
    }

    public int gradeIndex() {
        return gradeIndex;
    }

    public int rating() {
        return ratingForGrade(gradeIndex);
    }

    public int heat() {
        return heat;
    }

    public boolean isBurnedOut() {
        return burnedOut;
    }

    public int lastLoad() {
        return lastLoad;
    }

    /** Visual heat stage for blockstate rendering: 0=cool, 1=warm, 2=hot, 3=burned out. */
    public int visualStage() {
        if (burnedOut) return 3;
        if (heat >= 24) return 2;
        if (heat >= 10) return 1;
        return 0;
    }

    /**
     * Advances thermal state by one tick for the FE carried this tick.
     *
     * @return true on the exact tick the segment burns out
     */
    public boolean tick(int transferredFe, int hopDistance) {
        if (burnedOut) {
            lastLoad = 0;
            return false;
        }
        int load = effectiveLoad(transferredFe, hopDistance);
        lastLoad = load;
        int limit = rating();
        if (load > limit) {
            int step = load >= limit + 25 ? 2 : 1;
            heat = Math.min(BURNOUT_HEAT, heat + step);
            if (heat >= BURNOUT_HEAT) {
                burnedOut = true;
                return true;
            }
        } else if (heat > 0) {
            heat = Math.max(0, heat - 1);
        }
        return false;
    }

    /** Resets a tripped/burned-out cable segment so it can conduct again. */
    public boolean splice() {
        if (!burnedOut && heat == 0) return false;
        burnedOut = false;
        heat = 0;
        return true;
    }

    /** Replaces the conductor with a new copper grade and resets heat/burnout. */
    public void setGradeIndex(int newGradeIndex) {
        this.gradeIndex = clampGrade(newGradeIndex);
        this.burnedOut = false;
        this.heat = 0;
    }

    public void restore(int gradeIndex, int heat, boolean burnedOut, int lastLoad) {
        this.gradeIndex = clampGrade(gradeIndex);
        this.burnedOut = burnedOut;
        this.heat = burnedOut ? BURNOUT_HEAT : Math.clamp(heat, 0, BURNOUT_HEAT - 1);
        this.lastLoad = Math.max(0, lastLoad);
    }

    private static int clampGrade(int gradeIndex) {
        return Math.clamp(gradeIndex, 0, GRADE_RATINGS.length - 1);
    }
}
