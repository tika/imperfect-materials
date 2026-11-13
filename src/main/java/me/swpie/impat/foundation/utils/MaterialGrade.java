package me.swpie.impat.foundation.utils;

import net.minecraft.util.StringRepresentable;

public enum MaterialGrade implements StringRepresentable {
    D, C, B, A, S;

    @Override
    public String getSerializedName() {
        // what gets written to disk / sent over network in the CODEC
        return name().toLowerCase(); // "d", "c", ...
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

