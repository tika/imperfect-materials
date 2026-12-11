package me.swpie.impat.sim;

/** What a copper furnace can be charged with. */
public enum Feed {
    ROASTED_COPPER_DUST(0.88F),
    MALACHITE(0.55F),
    NATIVE_COPPER(0.98F),
    CHALCOPYRITE(0.88F);

    private final float nominalPurity;

    Feed(float nominalPurity) {
        this.nominalPurity = nominalPurity;
    }

    /** Purity assumed when the charge carries no measured purity. */
    public float nominalPurity() {
        return nominalPurity;
    }
}
