package me.swpie.impat.client;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Clean, illustrated in-game Materials Science Field Manual with chapter tabs and rendered item icons. */
public final class FieldManualScreen extends Screen {
    private static final int PANEL_W = 336;
    private static final int PANEL_H = 216;
    private static final int SIDEBAR_W = 104;

    private record Chapter(String tabLabel, String title, List<ItemStack> icons, List<String> lines) {}

    private final List<Chapter> chapters;
    private int current;

    public FieldManualScreen() {
        super(Component.translatable("item.impmat.field_manual"));
        ItemStack copperB = new ItemStack(ImperfectMaterials.COPPER_INGOT.get());
        GradeStacks.setGrade(copperB, MaterialGrade.B);
        ItemStack copperS = new ItemStack(ImperfectMaterials.COPPER_INGOT.get());
        GradeStacks.setGrade(copperS, MaterialGrade.S);
        ItemStack bronze = new ItemStack(ImperfectMaterials.BRONZE_INGOT.get());
        GradeStacks.setGrade(bronze, MaterialGrade.B);
        ItemStack brass = new ItemStack(ImperfectMaterials.BRASS_INGOT.get());
        GradeStacks.setGrade(brass, MaterialGrade.B);

        this.chapters = List.of(
                new Chapter(
                        "Overview",
                        "Materials & Quality",
                        List.of(copperB, bronze, brass, copperS),
                        List.of(
                                "Core Loop: Prospect the vein, choose the right process, and verify the result.",
                                "Quality Tiers (Hold SHIFT for badges I-V):",
                                "  I Crude -> II Impure -> III Standard -> IV Refined -> V Electrolytic",
                                "Vanilla-smelted Iron, Copper, and Gold default to Crude quality.",
                                "Hover any recipe in JEI to see exact machine inputs and minimum quality."
                        )),
                new Chapter(
                        "Age 0: Copper",
                        "Age 0 - Prospecting & Forging",
                        List.of(
                                new ItemStack(ImperfectMaterials.RAW_MALACHITE.get()),
                                new ItemStack(ImperfectMaterials.BLOOMERY_ITEM.get()),
                                new ItemStack(ImperfectMaterials.COPPER_BLOOM.get()),
                                new ItemStack(ImperfectMaterials.TRIP_HAMMER_ITEM.get())),
                        List.of(
                                "1. Mine rich copper pockets for Malachite, Chalcopyrite, or Native Copper.",
                                "2. Load ore + Charcoal into the Bloomery. Sneak-click with an empty hand to pump the bellows.",
                                "3. Place the Copper Bloom on the Trip Hammer anvil with a lit Campfire underneath (or beside) the anvil.",
                                "4. Once glowing, turn the copper crank 4 times. Cold strikes crack the bloom and lower quality!"
                        )),
                new Chapter(
                        "Age 1: Rubber",
                        "Age 1 - Roasting, Ores & Rubber",
                        List.of(
                                new ItemStack(ImperfectMaterials.RAW_CHALCOPYRITE.get()),
                                new ItemStack(ImperfectMaterials.ROASTING_OVEN_ITEM.get()),
                                new ItemStack(ImperfectMaterials.LATEX_TAP.get()),
                                new ItemStack(ImperfectMaterials.CURED_RUBBER.get()),
                                new ItemStack(ImperfectMaterials.RUBBER_GASKET.get())),
                        List.of(
                                "Roasting: Chalcopyrite contains sulfur (-15% purity if smelted raw). Roast it first in the Roasting Oven.",
                                "Geology: Tin spawns shallow (Y 24..96). Zinc straddles stone & deepslate (Y -32..32).",
                                "Rubber Trees: Found in jungles and swamps. Fit a Latex Tap onto a vertical Rubber Log and collect Raw Latex when full.",
                                "Cure Raw Latex in a furnace or campfire into Cured Rubber, then shape into Rubber Gaskets or cable jackets."
                        )),
                new Chapter(
                        "Age 2: Power",
                        "Age 2 - Mechanical Power",
                        List.of(
                                new ItemStack(ImperfectMaterials.WATERWHEEL_ITEM.get()),
                                new ItemStack(ImperfectMaterials.WATER_PUMP_ITEM.get()),
                                new ItemStack(ImperfectMaterials.RUBBER_GASKET.get()),
                                new ItemStack(Items.WATER_BUCKET)),
                        List.of(
                                "Waterwheel: Place beside flowing water (falling or sloped). Its axle automatically drives an adjacent Trip Hammer, Water Pump, or Dynamo.",
                                "Water Pump: Blue ports mark water intake (back/bottom) and discharge (top).",
                                "Breakage & Sealing: An unsealed pump visibly leaks under drive. Right-click with a Rubber Gasket to seal it and lift water upward.",
                                "Look at any idle machine to see subtle corner-bracket guides for missing connections."
                        )),
                new Chapter(
                        "Age 3: Electric",
                        "Age 3 - The Electrical Age",
                        List.of(
                                new ItemStack(ImperfectMaterials.DYNAMO_ITEM.get()),
                                new ItemStack(ImperfectMaterials.COPPER_CABLE_ITEM.get()),
                                new ItemStack(ImperfectMaterials.WORKSHOP_LAMP_ITEM.get()),
                                copperS),
                        List.of(
                                "Dynamo: Coupled to a spinning Waterwheel to generate 120 FE/t (amber ports, NeoForge Energy compatible).",
                                "Thermal Overload: Cable current limit depends on copper quality (Crude 50 -> Electrolytic 200 FE/t) minus 6 FE/t per block of distance.",
                                "Overloaded cables glow hot, smoke, and burn out! Right-click to splice, or right-click with a higher-quality Copper Ingot to upgrade in-place (reclaiming the old ingot).",
                                "Workshop Lamps draw 45 FE/t each (2 lamps = 90 FE/t)."
                        ))
        );
    }

    public static void open() {
        Minecraft.getInstance().gui.setScreen(new FieldManualScreen());
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        for (int i = 0; i < chapters.size(); i++) {
            final int index = i;
            addRenderableWidget(Button.builder(Component.literal(chapters.get(i).tabLabel()), b -> current = index)
                    .bounds(left + 8, top + 28 + i * 26, SIDEBAR_W - 14, 20)
                    .build());
        }

        int contentLeft = left + SIDEBAR_W + 10;
        int bottomY = top + PANEL_H - 26;
        addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> current = Math.max(0, current - 1))
                .bounds(contentLeft, bottomY, 56, 18)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Next >"), b -> current = Math.min(chapters.size() - 1, current + 1))
                .bounds(left + PANEL_W - 66, bottomY, 56, 18)
                .build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Outer cast-iron bezel + copper accent border
        graphics.fill(left - 2, top - 2, left + PANEL_W + 2, top + PANEL_H + 2, 0xFF262B2E);
        graphics.fill(left - 1, top - 1, left + PANEL_W + 1, top + PANEL_H + 1, 0xFFAA6240);
        // Dark slate sidebar
        graphics.fill(left, top, left + SIDEBAR_W, top + PANEL_H, 0xFF33383A);
        // Warm parchment content page
        graphics.fill(left + SIDEBAR_W, top, left + PANEL_W, top + PANEL_H, 0xFFEEE8D8);
        // Divider line
        graphics.fill(left + SIDEBAR_W, top, left + SIDEBAR_W + 1, top + PANEL_H, 0xFF613A32);

        // Sidebar header
        graphics.text(this.font, "Field Manual", left + 10, top + 10, 0xFFDFA483, true);

        Chapter ch = chapters.get(current);
        int cx = left + SIDEBAR_W + 12;
        int cy = top + 12;
        int textWidth = PANEL_W - SIDEBAR_W - 24;

        // Chapter title
        graphics.text(this.font, ch.title(), cx, cy, 0xFF3A241C, false);
        graphics.fill(cx, cy + 11, cx + textWidth, cy + 12, 0xFFAE7354);

        // Featured item icon strip
        int ix = cx;
        int iy = cy + 16;
        for (ItemStack icon : ch.icons()) {
            graphics.fill(ix - 1, iy - 1, ix + 17, iy + 17, 0xFFD6CBB6);
            graphics.item(icon, ix, iy);
            ix += 22;
        }

        // Body paragraphs
        int y = iy + 24;
        for (String paragraph : ch.lines()) {
            List<FormattedCharSequence> wrapped = this.font.split(Component.literal(paragraph), textWidth);
            for (FormattedCharSequence line : wrapped) {
                if (y > top + PANEL_H - 36) break;
                graphics.text(this.font, line, cx, y, 0xFF2B2420, false);
                y += 10;
            }
            y += 4;
        }

        // Page indicator
        String pageStr = (current + 1) + " / " + chapters.size();
        graphics.centeredText(this.font, pageStr, left + SIDEBAR_W + (PANEL_W - SIDEBAR_W) / 2, top + PANEL_H - 21, 0xFF613A32);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
