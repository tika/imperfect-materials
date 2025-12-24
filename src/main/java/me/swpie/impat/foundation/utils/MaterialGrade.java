package me.swpie.impat.foundation.utils;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import net.minecraft.util.StringRepresentable;

public enum MaterialGrade implements StringRepresentable {
    D, C, B, A, S;

    @Override
    public String getSerializedName() {
        // what gets written to disk / sent over network in the CODEC
        return name().toLowerCase(); // "d", "c", ...
    }

    public int modelIndex() {
        return ordinal(); // 0..4
    }
}

