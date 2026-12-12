package me.swpie.impat.foundation.utils;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

public enum MaterialGrade implements StringRepresentable {
    D("crude", "I", 0xFF9E8E80),
    C("impure", "II", 0xFFC4A77D),
    B("standard", "III", 0xFFECE8DF),
    A("refined", "IV", 0xFFF2BE49),
    S("electrolytic", "V", 0xFF7CE0F5);

    private final String labelKey;
    private final String badge;
    private final int color;

    MaterialGrade(String labelKey, String badge, int color) {
        this.labelKey = labelKey;
        this.badge = badge;
        this.color = color;
    }

    @Override
    public String getSerializedName() {
        // what gets written to disk / sent over network in the CODEC
        return name().toLowerCase(); // "d", "c", ...
    }

    public Component displayName() {
        return Component.translatable("grade.impmat." + labelKey).withColor(color & 0xFFFFFF);
    }

    public String badge() {
        return badge;
    }

    public int color() {
        return color;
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

