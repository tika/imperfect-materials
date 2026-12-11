package me.swpie.impat.sim;

import org.jspecify.annotations.Nullable;

/**
 * The rules of the roasting oven and the bloomery, free of game types.
 * One charge is loaded, fired with one fuel item, worked down tick by tick and turned into a {@link Product}.
 */
public final class Furnace {
    public static final int ROAST_TICKS = 200;
    public static final int BLOOM_TICKS = 320;
    /** How long one pump of the bellows keeps the bloomery on a doubled draft. */
    public static final int DRAFT_TICKS = 50;
    /** Purity lost when chalcopyrite goes into the bloomery without roasting. */
    public static final float DIRECT_SULFIDE_LOSS = 0.15F;

    public enum Kind {
        ROASTER(ROAST_TICKS),
        BLOOMERY(BLOOM_TICKS);

        private final int duration;

        Kind(int duration) {
            this.duration = duration;
        }

        public int duration() {
            return duration;
        }

        public boolean accepts(Feed feed) {
            return this == BLOOMERY || feed == Feed.CHALCOPYRITE;
        }

        /** Charcoal works in both; plain coal only in the roaster. */
        public boolean burnsCoal() {
            return this == ROASTER;
        }
    }

    private final Kind kind;
    private @Nullable Feed charge;
    private @Nullable Float chargePurity;
    private @Nullable Product output;
    private int remainingTicks;
    private int draftTicks;

    public Furnace(Kind kind) {
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public @Nullable Feed charge() {
        return charge;
    }

    public @Nullable Product output() {
        return output;
    }

    public int remainingTicks() {
        return remainingTicks;
    }

    public int draftTicks() {
        return draftTicks;
    }

    public boolean isFiring() {
        return remainingTicks > 0;
    }

    /** Neither firing nor holding a finished batch. */
    public boolean isIdle() {
        return output == null && !isFiring();
    }

    /** Loads one feed item. {@code measuredPurity} may be null. */
    public boolean load(@Nullable Feed feed, @Nullable Float measuredPurity) {
        if (feed == null || !isIdle() || charge != null || !kind.accepts(feed)) return false;
        charge = feed;
        chargePurity = measuredPurity;
        return true;
    }

    /** Lights the loaded charge, consuming one fuel item. */
    public boolean fire() {
        if (!isIdle() || charge == null) return false;
        remainingTicks = kind.duration();
        return true;
    }

    /** Starts a doubled draft in a firing bloomery. Returns false when nothing changed. */
    public boolean bellows() {
        if (kind != Kind.BLOOMERY || !isFiring() || draftTicks > 0) return false;
        draftTicks = DRAFT_TICKS;
        return true;
    }

    /** Advances one tick of work. Returns true on the tick the batch completes. */
    public boolean tick() {
        if (!isFiring()) return false;
        int work = draftTicks > 0 && kind == Kind.BLOOMERY ? 2 : 1;
        if (draftTicks > 0) draftTicks--;
        remainingTicks = Math.max(0, remainingTicks - work);
        if (isFiring()) return false;
        output = result(kind, charge, chargePurity);
        draftTicks = 0;
        charge = null;
        chargePurity = null;
        return true;
    }

    /** Removes the finished batch. */
    public @Nullable Product takeOutput() {
        Product taken = output;
        output = null;
        return taken;
    }

    /** Takes the charge back out of a furnace that is not firing. */
    public @Nullable Feed unload() {
        if (isFiring()) return null;
        Feed taken = charge;
        charge = null;
        chargePurity = null;
        return taken;
    }

    public int progressPercent() {
        return (kind.duration() - remainingTicks) * 100 / kind.duration();
    }

    /** Restores saved state, clamping timers that cannot apply to it. */
    public void restore(@Nullable Feed charge, @Nullable Float chargePurity, @Nullable Product output,
                        int remainingTicks, int draftTicks) {
        this.charge = charge;
        this.chargePurity = charge == null ? null : chargePurity;
        this.output = output;
        this.remainingTicks = charge == null || output != null ? 0 : Math.clamp(remainingTicks, 0, kind.duration());
        this.draftTicks = this.remainingTicks > 0 ? Math.clamp(draftTicks, 0, DRAFT_TICKS) : 0;
    }

    public static Product result(Kind kind, Feed charge, @Nullable Float measuredPurity) {
        if (kind == Kind.ROASTER) {
            return new Product(Product.Kind.ROASTED_COPPER_DUST, measuredPurity);
        }
        float purity = measuredPurity != null ? measuredPurity : charge.nominalPurity();
        // Direct sulfide firing trades a shorter process for a lower grade.
        if (charge == Feed.CHALCOPYRITE) {
            purity = Math.max(0.0F, purity - DIRECT_SULFIDE_LOSS);
        }
        return new Product(Product.Kind.COPPER_BLOOM, purity);
    }
}
