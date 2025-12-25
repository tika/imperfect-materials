package me.swpie.impat.foundation.item;

public record PurityBand(int minPct, int maxPct) {
    @Override public String toString() { return minPct + "–" + maxPct + "%"; }
}
