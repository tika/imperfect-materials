package me.swpie.impat.foundation.utils;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public enum MaterialGrade {
    D("Scrap", ChatFormatting.DARK_GRAY),
    C("Standard", ChatFormatting.WHITE),
    B("Refined", ChatFormatting.AQUA),
    A("High-Spec", ChatFormatting.GOLD),
    S("Perfect", ChatFormatting.LIGHT_PURPLE);

    private final String displayName;
    private final ChatFormatting colour;

    MaterialGrade(String displayName, ChatFormatting colour) {
        this.displayName = displayName;
        this.colour = colour;
    }

    public Component getTooltip() {
        return Component.literal("Grade: " + this.name() + " (" + displayName + ")")
                .withStyle(this.colour);
    }

    public String getSuffix() {
        return "_" + this.name().toLowerCase();
    }
}
