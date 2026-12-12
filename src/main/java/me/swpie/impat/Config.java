package me.swpie.impat;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue TECHNICAL_TOOLTIPS = BUILDER
            .comment("Show chemical names and formulas on raw minerals and materials in tooltips.")
            .define("technicalTooltips", false);

    public static final ModConfigSpec.BooleanValue SHOW_WORKSHOP_GUIDES = BUILDER
            .comment("Show subtle in-world corner-bracket guides for missing machine connections.")
            .define("showWorkshopGuides", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
