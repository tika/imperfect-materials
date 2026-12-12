package me.swpie.impat.sim;

import org.jspecify.annotations.Nullable;

/**
 * Pure simulation of the Age 1 crucible and alloying rules, free of game types.
 * Models crucible temperature, refractory lining thermal stress, furnace atmosphere,
 * metal phase/volatility (including zinc vaporization and sealed cementation brass),
 * mass-weighted copper purity blending, and sulfur vulcanization of rubber.
 */
public final class CrucibleSim {
    public static final int AMBIENT_TEMP = 20;
    public static final int NORMAL_TARGET_TEMP = 1050;
    public static final int BELLOWS_TARGET_TEMP = 1250;
    public static final int BLAST_TARGET_TEMP = 1550;
    public static final int MAX_TEMP = 1600;

    /** Temperature rise per tick while burning fuel below the draft target (°C/tick). */
    public static final int HEAT_RATE = 5;
    /** Temperature drop per tick while cooling toward ambient or a lower target (°C/tick). */
    public static final int COOL_RATE = 3;
    /** Ticks spent above the lining's max temperature before thermal stress cracks it. */
    public static final int LINING_STRESS_LIMIT = 20;

    /** Inclusive temperature window for sulfur vulcanization of raw latex into cured rubber (°C). */
    public static final int VULCANIZE_MIN_TEMP = 150;
    public static final int VULCANIZE_MAX_TEMP = 300;
    /** Temperature above which raw latex and sulfur char/burn instead of curing (°C). */
    public static final int VULCANIZE_CHAR_TEMP = 350;

    /** Refractory lining material and its maximum safe operating temperature in °C. */
    public enum Lining {
        CLAY(1150),
        FIREBRICK(1600);

        private final int maxTemp;

        Lining(int maxTemp) {
            this.maxTemp = maxTemp;
        }

        public int maxTemp() {
            return maxTemp;
        }
    }

    /** Furnace atmosphere controlled by the damper and charcoal bed. */
    public enum Atmosphere {
        /** Open damper: roasts sulfides to yield sulfur and cures rubber. */
        OXIDIZING,
        /** Closed damper with charcoal: smelts, melts, and alloys metals. */
        REDUCING
    }

    /** Air draft level determining the equilibrium firing temperature in °C. */
    public enum Draft {
        NORMAL(NORMAL_TARGET_TEMP),
        BELLOWS(BELLOWS_TARGET_TEMP),
        BLAST(BLAST_TARGET_TEMP);

        private final int targetTemp;

        Draft(int targetTemp) {
            this.targetTemp = targetTemp;
        }

        public int targetTemp() {
            return targetTemp;
        }
    }

    /** Pure metals with their real-world melting and boiling points in °C. */
    public enum Metal {
        TIN(232, 2602),
        ZINC(420, 907),
        COPPER(1085, 2562),
        IRON(1538, 2862);

        private final int meltingPoint;
        private final int boilingPoint;

        Metal(int meltingPoint, int boilingPoint) {
            this.meltingPoint = meltingPoint;
            this.boilingPoint = boilingPoint;
        }

        public int meltingPoint() {
            return meltingPoint;
        }

        public int boilingPoint() {
            return boilingPoint;
        }

        public boolean isMoltenAt(int tempC) {
            return tempC >= meltingPoint;
        }

        public boolean isBoilingAt(int tempC) {
            return tempC >= boilingPoint;
        }
    }

    /** Product kinds produced by crucible operations. */
    public enum OutputKind {
        BRONZE,
        BRASS,
        COPPER,
        TIN,
        ZINC,
        IRON,
        CURED_RUBBER
    }

    /** Failure modes reported when a crucible process or thermal limit is violated. */
    public enum Failure {
        LINING_CRACKED,
        ZINC_VAPORIZED,
        RUBBER_CHARRED,
        WRONG_ATMOSPHERE,
        INSUFFICIENT_TEMPERATURE,
        TEMPERATURE_OUT_OF_RANGE,
        INVALID_RECIPE
    }

    /** Result of a crucible batch operation or thermal failure event. */
    public record Outcome(
            @Nullable OutputKind product,
            int count,
            float purity,
            @Nullable Failure failure
    ) {
        public boolean isSuccess() {
            return failure == null && product != null && count > 0;
        }

        public boolean isFailure() {
            return failure != null;
        }

        public static Outcome success(OutputKind product, int count, float purity) {
            return new Outcome(product, count, purity, null);
        }

        public static Outcome failure(Failure failure) {
            return new Outcome(null, 0, 0.0F, failure);
        }
    }

    private Lining lining;
    private Atmosphere atmosphere;
    private Draft draft;
    private boolean sealed;
    private int temperature;
    private int fuelTicks;
    private int liningStress;
    private boolean liningCracked;

    public CrucibleSim() {
        this(Lining.CLAY);
    }

    public CrucibleSim(Lining lining) {
        this.lining = lining != null ? lining : Lining.CLAY;
        this.atmosphere = Atmosphere.OXIDIZING;
        this.draft = Draft.NORMAL;
        this.sealed = false;
        this.temperature = AMBIENT_TEMP;
        this.fuelTicks = 0;
        this.liningStress = 0;
        this.liningCracked = false;
    }

    public Lining lining() {
        return lining;
    }

    public Atmosphere atmosphere() {
        return atmosphere;
    }

    public Draft draft() {
        return draft;
    }

    public boolean isSealed() {
        return sealed;
    }

    public int temperature() {
        return temperature;
    }

    public int fuelTicks() {
        return fuelTicks;
    }

    public boolean isBurning() {
        return fuelTicks > 0;
    }

    public int liningStress() {
        return liningStress;
    }

    public boolean isLiningCracked() {
        return liningCracked;
    }

    public void setAtmosphere(Atmosphere atmosphere) {
        if (atmosphere != null) {
            this.atmosphere = atmosphere;
        }
    }

    public void setDraft(Draft draft) {
        if (draft != null) {
            this.draft = draft;
        }
    }

    public void setSealed(boolean sealed) {
        this.sealed = sealed;
    }

    /** Adds fuel burn duration in ticks. Returns false if {@code ticks <= 0}. */
    public boolean addFuel(int ticks) {
        if (ticks <= 0) return false;
        fuelTicks += ticks;
        return true;
    }

    /** Replaces or repairs the crucible lining and clears accumulated thermal stress. */
    public void replaceLining(Lining newLining) {
        this.lining = newLining != null ? newLining : Lining.CLAY;
        this.liningStress = 0;
        this.liningCracked = false;
    }

    /**
     * Advances temperature and lining thermal stress by one tick.
     *
     * @return {@link Outcome#failure(Failure)} with {@link Failure#LINING_CRACKED} on the exact tick
     *         the lining cracks, or {@code null} otherwise
     */
    public @Nullable Outcome tick() {
        if (fuelTicks > 0) {
            fuelTicks--;
            int target = draft.targetTemp();
            if (temperature < target) {
                temperature = Math.min(target, temperature + HEAT_RATE);
            } else if (temperature > target) {
                temperature = Math.max(target, temperature - COOL_RATE);
            }
        } else if (temperature > AMBIENT_TEMP) {
            temperature = Math.max(AMBIENT_TEMP, temperature - COOL_RATE);
        }

        if (!liningCracked) {
            if (temperature > lining.maxTemp()) {
                liningStress = Math.min(LINING_STRESS_LIMIT, liningStress + 1);
                if (liningStress >= LINING_STRESS_LIMIT) {
                    liningCracked = true;
                    return Outcome.failure(Failure.LINING_CRACKED);
                }
            } else if (liningStress > 0) {
                liningStress--;
            }
        }
        return null;
    }

    /**
     * Alloys 3 Copper + 1 Tin in a reducing atmosphere at {@code >= 1085°C} into 4 Bronze,
     * preserving the mass-weighted average purity of the copper inputs.
     */
    public Outcome alloyBronze(float copperPurity1, float copperPurity2, float copperPurity3) {
        return alloyBronze(3, 1, copperPurity1, copperPurity2, copperPurity3);
    }

    /**
     * Alloys copper and tin in a 3:1 ratio in a reducing atmosphere at {@code >= 1085°C}.
     */
    public Outcome alloyBronze(int copperCount, int tinCount, float... copperPurities) {
        if (liningCracked) {
            return Outcome.failure(Failure.LINING_CRACKED);
        }
        if (tinCount <= 0 || copperCount != tinCount * 3
                || copperPurities == null || copperPurities.length != copperCount) {
            return Outcome.failure(Failure.INVALID_RECIPE);
        }
        if (atmosphere != Atmosphere.REDUCING) {
            return Outcome.failure(Failure.WRONG_ATMOSPHERE);
        }
        if (!Metal.COPPER.isMoltenAt(temperature)) {
            return Outcome.failure(Failure.INSUFFICIENT_TEMPERATURE);
        }
        float avgPurity = blendPurity(copperPurities);
        return Outcome.success(OutputKind.BRONZE, copperCount + tinCount, avgPurity);
    }

    /**
     * Alloys 3 Copper + 1 Zinc via sealed cementation in a reducing atmosphere at {@code >= 1085°C}
     * into 4 Brass. Fails with {@link Failure#ZINC_VAPORIZED} if unsealed at {@code >= 907°C}.
     */
    public Outcome alloyBrass(float copperPurity1, float copperPurity2, float copperPurity3) {
        return alloyBrass(3, 1, copperPurity1, copperPurity2, copperPurity3);
    }

    /**
     * Alloys copper and zinc in a 3:1 ratio via sealed cementation in a reducing atmosphere
     * at {@code >= 1085°C}. Fails with {@link Failure#ZINC_VAPORIZED} if unsealed at {@code >= 907°C}.
     */
    public Outcome alloyBrass(int copperCount, int zincCount, float... copperPurities) {
        if (liningCracked) {
            return Outcome.failure(Failure.LINING_CRACKED);
        }
        if (zincCount <= 0 || copperCount != zincCount * 3
                || copperPurities == null || copperPurities.length != copperCount) {
            return Outcome.failure(Failure.INVALID_RECIPE);
        }
        if (atmosphere != Atmosphere.REDUCING) {
            return Outcome.failure(Failure.WRONG_ATMOSPHERE);
        }
        if (!sealed && Metal.ZINC.isBoilingAt(temperature)) {
            return Outcome.failure(Failure.ZINC_VAPORIZED);
        }
        if (!Metal.COPPER.isMoltenAt(temperature)) {
            return Outcome.failure(Failure.INSUFFICIENT_TEMPERATURE);
        }
        float avgPurity = blendPurity(copperPurities);
        return Outcome.success(OutputKind.BRASS, copperCount + zincCount, avgPurity);
    }

    /**
     * Melts and blends {@code N} copper inputs with individual purities into {@code N} copper
     * with mass-weighted average purity (never rounding upward).
     */
    public Outcome meltCopper(float... purities) {
        if (purities == null || purities.length == 0) {
            return Outcome.failure(Failure.INVALID_RECIPE);
        }
        return meltMetal(Metal.COPPER, purities.length, purities);
    }

    /**
     * Melts a single metal type in a reducing atmosphere.
     * Melting zinc at {@code >= 907°C} while unsealed fails with {@link Failure#ZINC_VAPORIZED}.
     */
    public Outcome meltMetal(Metal metal, int count, float... purities) {
        if (liningCracked) {
            return Outcome.failure(Failure.LINING_CRACKED);
        }
        if (metal == null || count <= 0) {
            return Outcome.failure(Failure.INVALID_RECIPE);
        }
        if (atmosphere != Atmosphere.REDUCING) {
            return Outcome.failure(Failure.WRONG_ATMOSPHERE);
        }
        if (metal == Metal.ZINC && !sealed && Metal.ZINC.isBoilingAt(temperature)) {
            return Outcome.failure(Failure.ZINC_VAPORIZED);
        }
        if (!metal.isMoltenAt(temperature)) {
            return Outcome.failure(Failure.INSUFFICIENT_TEMPERATURE);
        }
        float purity = (purities != null && purities.length > 0) ? blendPurity(purities) : 1.0F;
        return Outcome.success(outputKindFor(metal), count, purity);
    }

    /**
     * Vulcanizes raw latex with sulfur in an oxidizing atmosphere between {@code 150°C} and {@code 300°C}.
     * Above {@code 350°C}, the batch chars and fails with {@link Failure#RUBBER_CHARRED}.
     */
    public Outcome vulcanizeRubber(int rawLatexCount, int sulfurCount) {
        if (liningCracked) {
            return Outcome.failure(Failure.LINING_CRACKED);
        }
        if (rawLatexCount <= 0 || sulfurCount <= 0 || rawLatexCount != sulfurCount) {
            return Outcome.failure(Failure.INVALID_RECIPE);
        }
        if (atmosphere != Atmosphere.OXIDIZING) {
            return Outcome.failure(Failure.WRONG_ATMOSPHERE);
        }
        if (temperature > VULCANIZE_CHAR_TEMP) {
            return Outcome.failure(Failure.RUBBER_CHARRED);
        }
        if (temperature < VULCANIZE_MIN_TEMP) {
            return Outcome.failure(Failure.INSUFFICIENT_TEMPERATURE);
        }
        if (temperature > VULCANIZE_MAX_TEMP) {
            return Outcome.failure(Failure.TEMPERATURE_OUT_OF_RANGE);
        }
        return Outcome.success(OutputKind.CURED_RUBBER, rawLatexCount, 1.0F);
    }

    /**
     * Computes the mass-weighted average purity {@code sum(p_i) / N}, clamped to {@code [0, 1]}
     * and guaranteed never to round upward above the exact mathematical mean.
     */
    public static float blendPurity(float... purities) {
        if (purities == null || purities.length == 0) {
            return 0.0F;
        }
        double sum = 0.0;
        for (float p : purities) {
            sum += Math.clamp(p, 0.0F, 1.0F);
        }
        double exactMean = sum / purities.length;
        float result = (float) exactMean;
        if (result > exactMean) {
            result = Math.nextDown(result);
        }
        return Math.clamp(result, 0.0F, 1.0F);
    }

    /** Restores saved state, clamping all fields to valid bounds for clean NBT persistence. */
    public void restore(
            @Nullable Lining lining,
            @Nullable Atmosphere atmosphere,
            @Nullable Draft draft,
            boolean sealed,
            int temperature,
            int fuelTicks,
            int liningStress,
            boolean liningCracked
    ) {
        this.lining = lining != null ? lining : Lining.CLAY;
        this.atmosphere = atmosphere != null ? atmosphere : Atmosphere.OXIDIZING;
        this.draft = draft != null ? draft : Draft.NORMAL;
        this.sealed = sealed;
        this.temperature = Math.clamp(temperature, AMBIENT_TEMP, MAX_TEMP);
        this.fuelTicks = Math.max(0, fuelTicks);
        this.liningCracked = liningCracked;
        this.liningStress = liningCracked
                ? LINING_STRESS_LIMIT
                : Math.clamp(liningStress, 0, LINING_STRESS_LIMIT - 1);
    }

    private static OutputKind outputKindFor(Metal metal) {
        return switch (metal) {
            case TIN -> OutputKind.TIN;
            case ZINC -> OutputKind.ZINC;
            case COPPER -> OutputKind.COPPER;
            case IRON -> OutputKind.IRON;
        };
    }
}
