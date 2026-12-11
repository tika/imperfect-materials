package me.swpie.impat.sim;

import org.jspecify.annotations.Nullable;

/**
 * A finished furnace batch. {@code purity} is null only for roasted dust made from an unmeasured charge.
 */
public record Product(Kind kind, @Nullable Float purity) {
    public enum Kind { ROASTED_COPPER_DUST, COPPER_BLOOM }
}
