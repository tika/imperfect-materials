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

/**
 * Minecraft-native two-page leather-and-parchment Field Manual.
 * Left page shows a clear vanilla-slot visual chain (hover any slot for real item tooltips);
 * right page gives concise plain-language steps and the signature failure/fix rule.
 */
public final class FieldManualScreen extends Screen {
    private static final int BOOK_W = 288;
    private static final int BOOK_H = 186;
    private static final int HALF_W = BOOK_W / 2;

    // Palette locked to tools/art/palette.json (warm leather, copper clasps, high-contrast parchment)
    private static final int COL_OUTLINE = 0xFF3E261E;
    private static final int COL_LEATHER = 0xFF704739;
    private static final int COL_LEATHER_HI = 0xFFAE7354;
    private static final int COL_COPPER = 0xFFC17759;
    private static final int COL_PAGE_L = 0xFFF2EAD9;
    private static final int COL_PAGE_R = 0xFFECE2CE;
    private static final int COL_SPINE = 0xFFC9B99B;
    private static final int COL_RULE = 0xFFC4B395;
    private static final int COL_INK = 0xFF2B1E17;
    private static final int COL_INK_MUTED = 0xFF6B5648;
    private static final int COL_WARN_BG = 0xFFE5D2BE;
    private static final int COL_WARN_BAR = 0xFFB84A24;

    private record Step(ItemStack item, String caption) {}

    private record Spread(String bookmark, String title, String subtitle,
                          List<Step> flow, String howTo, String watchOut) {}

    private final List<Spread> spreads;
    private int page;

    public FieldManualScreen() {
        super(Component.translatable("item.impmat.field_manual"));
        ItemStack copperStd = graded(ImperfectMaterials.COPPER_INGOT.get(), MaterialGrade.B);
        ItemStack copperRef = graded(ImperfectMaterials.COPPER_INGOT.get(), MaterialGrade.A);
        ItemStack bronze = graded(ImperfectMaterials.BRONZE_INGOT.get(), MaterialGrade.B);
        ItemStack brass = graded(ImperfectMaterials.BRASS_INGOT.get(), MaterialGrade.B);

        this.spreads = List.of(
                new Spread(
                        "0",
                        "Age 0: Copper",
                        "Smelt ore & forge hot blooms",
                        List.of(
                                new Step(new ItemStack(ImperfectMaterials.RAW_MALACHITE.get()), "Ore"),
                                new Step(new ItemStack(ImperfectMaterials.BLOOMERY_ITEM.get()), "Bloomery"),
                                new Step(new ItemStack(ImperfectMaterials.COPPER_BLOOM.get()), "Bloom"),
                                new Step(new ItemStack(ImperfectMaterials.TRIP_HAMMER_ITEM.get()), "Hammer"),
                                new Step(copperStd, "Ingot")
                        ),
                        "Load ore + Charcoal in the Bloomery (sneak-click to pump bellows). Place the bloom on the Trip Hammer over a lit Campfire and crank 4 times.",
                        "Cold strikes crack the bloom and lower ingot quality. Wait until it glows!"
                ),
                new Spread(
                        "1",
                        "Age 1: Rubber",
                        "Roast sulfides & tap latex",
                        List.of(
                                new Step(new ItemStack(ImperfectMaterials.RAW_CHALCOPYRITE.get()), "Sulfide"),
                                new Step(new ItemStack(ImperfectMaterials.ROASTING_OVEN_ITEM.get()), "Roaster"),
                                new Step(new ItemStack(ImperfectMaterials.RUBBER_LOG_ITEM.get()), "Rubber"),
                                new Step(new ItemStack(ImperfectMaterials.LATEX_TAP.get()), "Tap"),
                                new Step(new ItemStack(ImperfectMaterials.RUBBER_GASKET.get()), "Gasket")
                        ),
                        "Roast Chalcopyrite first to remove sulfur. Fit a Latex Tap on a Rubber Log (jungles/swamps), cure Raw Latex into Cured Rubber, then shape Rubber Gaskets.",
                        "Smelting raw Chalcopyrite directly loses 15% purity to trapped sulfur."
                ),
                new Spread(
                        "2",
                        "Age 2: Water",
                        "Mechanical power & pumping",
                        List.of(
                                new Step(new ItemStack(Items.WATER_BUCKET), "Flow"),
                                new Step(new ItemStack(ImperfectMaterials.WATERWHEEL_ITEM.get()), "Wheel"),
                                new Step(new ItemStack(ImperfectMaterials.WATER_PUMP_ITEM.get()), "Pump"),
                                new Step(new ItemStack(ImperfectMaterials.RUBBER_GASKET.get()), "Seal")
                        ),
                        "Place a Waterwheel beside flowing water and align its axle to a Trip Hammer, Water Pump, or Dynamo. Blue ports mark water intake (back) and outlet (top).",
                        "An unsealed Water Pump visibly leaks under drive. Right-click with a Rubber Gasket to seal it."
                ),
                new Spread(
                        "3",
                        "Age 3: Power",
                        "Dynamos, cables & lamps",
                        List.of(
                                new Step(new ItemStack(ImperfectMaterials.WATERWHEEL_ITEM.get()), "Wheel"),
                                new Step(new ItemStack(ImperfectMaterials.DYNAMO_ITEM.get()), "Dynamo"),
                                new Step(new ItemStack(ImperfectMaterials.COPPER_CABLE_ITEM.get()), "Cable"),
                                new Step(new ItemStack(ImperfectMaterials.WORKSHOP_LAMP_ITEM.get()), "Lamps"),
                                new Step(copperRef, "Upgrade")
                        ),
                        "Couple a Dynamo to a spinning Waterwheel (120 FE/t, amber ports). Connect Workshop Lamps (45 FE/t each) with Insulated Copper Cable.",
                        "Crude cable burns out at 50 FE/t. Right-click to splice, or use Refined Copper to upgrade in-place (0 loss)."
                ),
                new Spread(
                        "M",
                        "Materials",
                        "Quality tiers & alloys",
                        List.of(
                                new Step(copperStd, "Copper"),
                                new Step(graded(ImperfectMaterials.TIN_INGOT.get(), MaterialGrade.B), "Tin"),
                                new Step(graded(ImperfectMaterials.ZINC_INGOT.get(), MaterialGrade.B), "Zinc"),
                                new Step(bronze, "Bronze"),
                                new Step(brass, "Brass")
                        ),
                        "Hold SHIFT in inventories to see colored Quality badges (I Crude -> V Electrolytic). Hover any slot on the left page to inspect its traits.",
                        "Tin spawns shallow (Y 24..96). Zinc straddles stone & deepslate (Y -32..32)."
                )
        );
    }

    private static ItemStack graded(net.minecraft.world.level.ItemLike item, MaterialGrade grade) {
        ItemStack stack = new ItemStack(item);
        GradeStacks.setGrade(stack, grade);
        return stack;
    }

    public static void open() {
        Minecraft.getInstance().gui.setScreen(new FieldManualScreen());
    }

    @Override
    protected void init() {
        int left = (this.width - BOOK_W) / 2;
        int top = (this.height - BOOK_H) / 2;

        // Bookmark tabs along the left spine edge
        for (int i = 0; i < spreads.size(); i++) {
            final int idx = i;
            addRenderableWidget(Button.builder(Component.literal(spreads.get(i).bookmark()), b -> page = idx)
                    .bounds(left - 22, top + 14 + i * 24, 20, 20)
                    .build());
        }

        // Clean Prev / Next page buttons
        addRenderableWidget(Button.builder(Component.literal("<"), b -> page = Math.max(0, page - 1))
                .bounds(left + 12, top + BOOK_H - 26, 22, 16)
                .build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> page = Math.min(spreads.size() - 1, page + 1))
                .bounds(left + BOOK_W - 34, top + BOOK_H - 26, 22, 16)
                .build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = (this.width - BOOK_W) / 2;
        int top = (this.height - BOOK_H) / 2;

        // Leather book cover with pixel bevel & copper corner rivets
        graphics.fill(left - 5, top - 5, left + BOOK_W + 5, top + BOOK_H + 5, COL_OUTLINE);
        graphics.fill(left - 4, top - 4, left + BOOK_W + 4, top + BOOK_H + 4, COL_LEATHER);
        graphics.fill(left - 4, top - 4, left + BOOK_W + 4, top - 3, COL_LEATHER_HI);
        graphics.fill(left - 4, top - 4, left - 3, top + BOOK_H + 4, COL_LEATHER_HI);
        // Copper corner clasps
        graphics.fill(left - 4, top - 4, left + 2, top + 2, COL_COPPER);
        graphics.fill(left + BOOK_W - 2, top - 4, left + BOOK_W + 4, top + 2, COL_COPPER);
        graphics.fill(left - 4, top + BOOK_H - 2, left + 2, top + BOOK_H + 4, COL_COPPER);
        graphics.fill(left + BOOK_W - 2, top + BOOK_H - 2, left + BOOK_W + 4, top + BOOK_H + 4, COL_COPPER);

        // Two warm parchment pages + center spine crease
        graphics.fill(left, top, left + HALF_W, top + BOOK_H, COL_PAGE_L);
        graphics.fill(left + HALF_W, top, left + BOOK_W, top + BOOK_H, COL_PAGE_R);
        graphics.fill(left + HALF_W - 1, top, left + HALF_W + 1, top + BOOK_H, COL_SPINE);

        Spread s = spreads.get(page);

        // ---- LEFT PAGE: Title + Vanilla-Slot Visual Flow ----
        int lx = left + 12;
        int ly = top + 12;
        graphics.text(this.font, s.title(), lx, ly, COL_INK, false);
        graphics.text(this.font, s.subtitle(), lx, ly + 11, COL_INK_MUTED, false);
        graphics.fill(lx, ly + 23, left + HALF_W - 10, ly + 24, COL_RULE);

        // Render flow steps in a crisp 2-row vanilla-slot grid with arrows
        ItemStack hovered = ItemStack.EMPTY;
        List<Step> flow = s.flow();
        for (int i = 0; i < flow.size(); i++) {
            Step step = flow.get(i);
            int col = i % 3;
            int row = i / 3;
            int sx = lx + col * 42;
            int sy = ly + 34 + row * 48;

            // Classic vanilla 18x18 recessed item slot
            drawVanillaSlot(graphics, sx, sy);
            graphics.item(step.item(), sx + 1, sy + 1);
            graphics.centeredText(this.font, step.caption(), sx + 9, sy + 21, COL_INK_MUTED);

            // Pixel arrow to next step in the same row
            if (i + 1 < flow.size() && col < 2) {
                int ax = sx + 22;
                int ay = sy + 8;
                graphics.fill(ax, ay, ax + 12, ay + 2, COL_COPPER);
                graphics.fill(ax + 9, ay - 2, ax + 11, ay + 4, COL_COPPER);
                graphics.fill(ax + 11, ay - 1, ax + 13, ay + 3, COL_COPPER);
            }

            if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
                hovered = step.item();
            }
        }

        // ---- RIGHT PAGE: Plain-language How To + Watch Out ----
        int rx = left + HALF_W + 12;
        int ry = top + 12;
        int rw = HALF_W - 24;

        graphics.text(this.font, "How to Build", rx, ry, COL_INK, false);
        graphics.fill(rx, ry + 10, rx + rw, ry + 11, COL_RULE);

        int y = ry + 16;
        for (FormattedCharSequence line : this.font.split(Component.literal(s.howTo()), rw)) {
            graphics.text(this.font, line, rx, y, COL_INK, false);
            y += 10;
        }

        // Watch Out callout box (clear terracotta accent bar + label)
        int wy = Math.max(y + 10, top + 98);
        List<FormattedCharSequence> warnLines = this.font.split(Component.literal(s.watchOut()), rw - 10);
        int wh = 16 + warnLines.size() * 10;
        graphics.fill(rx, wy, rx + rw, wy + wh, COL_WARN_BG);
        graphics.fill(rx, wy, rx + 2, wy + wh, COL_WARN_BAR);
        graphics.text(this.font, "Watch Out", rx + 6, wy + 4, COL_WARN_BAR, false);
        int wyText = wy + 15;
        for (FormattedCharSequence line : warnLines) {
            graphics.text(this.font, line, rx + 6, wyText, COL_INK, false);
            wyText += 10;
        }

        // Page counter at bottom center of right page
        graphics.centeredText(this.font, (page + 1) + " / " + spreads.size(),
                left + HALF_W + HALF_W / 2, top + BOOK_H - 21, COL_INK_MUTED);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        if (!hovered.isEmpty()) {
            graphics.setTooltipForNextFrame(this.font, hovered, mouseX, mouseY);
        }
    }

    private static void drawVanillaSlot(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        g.fill(x, y, x + 17, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + 17, 0xFF373737);
        g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
