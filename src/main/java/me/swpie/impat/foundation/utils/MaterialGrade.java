package me.swpie.impat.foundation.utils;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

public enum MaterialGrade implements StringRepresentable {
    D("crude", "I"),
    C("impure", "II"),
    B("standard", "III"),
    A("refined", "IV"),
    S("electrolytic", "V");

    private final String labelKey;
    private final String badge;

    MaterialGrade(String labelKey, String badge) {
        this.labelKey = labelKey;
        this.badge = badge;
    }

    @Override
    public String getSerializedName() {
        // what gets written to disk / sent over network in the CODEC
        return name().toLowerCase(); // "d", "c", ...
    }

    public Component displayName() {
        return Component.translatable("grade.impmat." + labelKey);
    }

    public String badge() {
        return badge;
    }

    public static MaterialGrade fromPurity(float purity) {
        if (purity >= 0.999F) return S;
        if (purity >= 0.95F) return A;
        if (purity >= 0.85F) return B;
        if (purity >= 0.60F) return C;
        return D;
    }

    public int modelIndex() {
        return ordinal(); // 0..4
    }
}

