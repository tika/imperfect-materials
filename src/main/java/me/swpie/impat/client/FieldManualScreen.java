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
import net.minecraft.world.level.ItemLike;

import java.util.List;

/**
 * Full-screen futuristic holographic 3D schematic viewer with one-click stage pills,
 * large 3D isometric block assemblies, interactive step callouts, and zero navigation clutter.
 */
public final class FieldManualScreen extends Screen {
    // Sleek dark-glass + cyan/amber holographic palette
    private static final int BG_SCRIM = 0xCC0D1117;
    private static final int HUD_BG = 0xE6141A22;
    private static final int HUD_BORDER = 0xFF2B3A4A;
    private static final int ACCENT_CYAN = 0xFF58ACD9;
    private static final int ACCENT_GOLD = 0xFFF2BE49;
    private static final int ACCENT_EMBER = 0xFFF28527;
    private static final int TEXT_MAIN = 0xFFF0F4F8;
    private static final int TEXT_DIM = 0xFF8B9BB0;

    /** One 3D isometric block placed in the holographic diorama (grid coordinates in isometric space). */
    private record HoloNode(ItemStack item, float gx, float gy, float gz, String label, String detail, int color) {}

    private record Stage(String tab, String title, String summary, String failureNote, List<HoloNode> nodes) {}

    private final List<Stage> stages;
    private int stageIdx;
    private int focusIdx;

    public FieldManualScreen() {
        super(Component.translatable("item.impmat.field_manual"));
        ItemStack copperStd = graded(ImperfectMaterials.COPPER_INGOT.get(), MaterialGrade.B);
        ItemStack copperRef = graded(ImperfectMaterials.COPPER_INGOT.get(), MaterialGrade.A);
        ItemStack bronze = graded(ImperfectMaterials.BRONZE_INGOT.get(), MaterialGrade.B);
        ItemStack brass = graded(ImperfectMaterials.BRASS_INGOT.get(), MaterialGrade.B);

        this.stages = List.of(
                new Stage(
                        "Age 0: Copper",
                        "AGE 0 // COPPER & FORGING",
                        "Smelt copper minerals into blooms, heat over a hearth, and forge into ingots.",
                        "FAILURE: Cold strikes crack the bloom and drop quality. Wait until it glows!",
                        List.of(
                                new HoloNode(new ItemStack(ImperfectMaterials.RAW_MALACHITE.get()), -2.0F, 0.2F, 0,
                                        "1. Ore", "Mine rich pockets for Malachite, Chalcopyrite, or Native Copper.", ACCENT_CYAN),
                                new HoloNode(new ItemStack(ImperfectMaterials.BLOOMERY_ITEM.get()), -0.8F, 0.2F, 0,
                                        "2. Bloomery", "Load ore + Charcoal. Sneak-click empty-handed to pump bellows.", ACCENT_GOLD),
                                new HoloNode(new ItemStack(Items.CAMPFIRE), 0.7F, -0.75F, 0,
                                        "3. Hearth", "Recess a lit Campfire directly underneath the Trip Hammer anvil.", ACCENT_EMBER),
                                new HoloNode(new ItemStack(ImperfectMaterials.TRIP_HAMMER_ITEM.get()), 0.7F, 0.25F, 0,
                                        "4. Trip Hammer", "Place bloom on anvil; once glowing, turn copper crank 4 times.", ACCENT_GOLD),
                                new HoloNode(copperStd, 2.0F, 0.2F, 0,
                                        "5. Ingot", "Collect your forged Copper Ingot (Standard quality or higher).", ACCENT_CYAN)
                        )),
                new Stage(
                        "Age 1: Rubber",
                        "AGE 1 // ROASTING & RUBBER",
                        "Drive sulfur out of sulfides and tap jungle/swamp Rubber Trees for seals.",
                        "FAILURE: Smelting raw Chalcopyrite directly loses 15% purity to sulfur.",
                        List.of(
                                new HoloNode(new ItemStack(ImperfectMaterials.RAW_CHALCOPYRITE.get()), -2.0F, 0.2F, 0,
                                        "1. Chalcopyrite", "Sulfide copper ore — roast first to preserve purity.", ACCENT_GOLD),
                                new HoloNode(new ItemStack(ImperfectMaterials.ROASTING_OVEN_ITEM.get()), -0.7F, 0.2F, 0,
                                        "2. Roasting Oven", "Load Chalcopyrite + Coal/Charcoal -> Roasted Copper Dust.", ACCENT_EMBER),
                                new HoloNode(new ItemStack(ImperfectMaterials.RUBBER_LOG_ITEM.get()), 0.6F, -0.35F, 0,
                                        "3. Rubber Tree", "Found in jungles & swamps. Right-click trunk with a Latex Tap.", ACCENT_CYAN),
                                new HoloNode(new ItemStack(ImperfectMaterials.LATEX_TAP.get()), 0.6F, 0.65F, 0,
                                        "4. Latex Tap", "Cup visibly fills in 3 stages -> collect Raw Latex.", ACCENT_GOLD),
                                new HoloNode(new ItemStack(ImperfectMaterials.RUBBER_GASKET.get()), 1.9F, 0.2F, 0,
                                        "5. Gasket", "Cure Raw Latex -> Cured Rubber -> craft circular Rubber Gaskets.", ACCENT_CYAN)
                        )),
                new Stage(
                        "Age 2: Water",
                        "AGE 2 // MECHANICAL POWER",
                        "Harness flowing water to drive hammers, pumps, and dynamos automatically.",
                        "FAILURE: Unsealed Water Pumps spray water at the flange until fitted with a Gasket.",
                        List.of(
                                new HoloNode(new ItemStack(Items.WATER_BUCKET), -1.1F, 1.05F, 0,
                                        "1. Flowing Water", "Falling or sloped water beside/above turns the wheel.", ACCENT_CYAN),
                                new HoloNode(new ItemStack(ImperfectMaterials.WATERWHEEL_ITEM.get()), -1.1F, 0.0F, 0,
                                        "2. Waterwheel", "Align its axle directly to a Hammer, Water Pump, or Dynamo.", ACCENT_GOLD),
                                new HoloNode(new ItemStack(ImperfectMaterials.WATER_PUMP_ITEM.get()), 0.3F, 0.0F, 0,
                                        "3. Water Pump", "Blue ports mark water intake (back/bottom) & discharge (top).", ACCENT_CYAN),
                                new HoloNode(new ItemStack(ImperfectMaterials.RUBBER_GASKET.get()), 1.6F, 0.0F, 0,
                                        "4. Seal Flange", "Right-click the pump with a Rubber Gasket to stop leaks & pump upward.", ACCENT_EMBER)
                        )),
                new Stage(
                        "Age 3: Electric",
                        "AGE 3 // THE ELECTRICAL AGE",
                        "Generate 120 FE/t from waterpower and test copper conductivity under load.",
                        "FAILURE: Crude copper burns out at 50 FE/t. Upgrade cable in-place with Refined copper!",
                        List.of(
                                new HoloNode(new ItemStack(ImperfectMaterials.WATERWHEEL_ITEM.get()), -1.9F, 0.1F, 0,
                                        "1. Waterwheel", "Spins the adjacent Dynamo axle continuously.", ACCENT_CYAN),
                                new HoloNode(new ItemStack(ImperfectMaterials.DYNAMO_ITEM.get()), -0.6F, 0.1F, 0,
                                        "2. Dynamo", "Generates 120 FE/t via NeoForge Energy (amber power ports).", ACCENT_GOLD),
                                new HoloNode(new ItemStack(ImperfectMaterials.COPPER_CABLE_ITEM.get()), 0.65F, 0.1F, 0,
                                        "3. Copper Cable", "Rating scales with copper quality (50-200 FE/t) minus 6/block.", ACCENT_EMBER),
                                new HoloNode(new ItemStack(ImperfectMaterials.WORKSHOP_LAMP_ITEM.get()), 1.9F, 0.1F, 0,
                                        "4. Workshop Lamp", "Draws 45 FE/t each (2 lamps = 90 FE/t overload test).", ACCENT_GOLD),
                                new HoloNode(copperRef, 0.65F, 1.1F, 0,
                                        "5. Upgrade", "Right-click cable with Refined Copper to upgrade (old ingot returned).", ACCENT_CYAN)
                        )),
                new Stage(
                        "Materials",
                        "MATERIALS // TRAITS & GEOLOGY",
                        "No two materials are the same — hover any 3D specimen to inspect its traits.",
                        "TIP: Hold SHIFT in any inventory to see colored Roman quality badges (I - V).",
                        List.of(
                                new HoloNode(copperStd, -2.0F, 0.15F, 0,
                                        "Copper (Cu)", "Ductile & Conductive. Quality drives cable thermal limit.", ACCENT_GOLD),
                                new HoloNode(graded(ImperfectMaterials.TIN_INGOT.get(), MaterialGrade.B), -1.0F, 0.15F, 0,
                                        "Tin (Sn)", "Low-Melting. Spawns shallow in stone (Y 24..96).", ACCENT_CYAN),
                                new HoloNode(graded(ImperfectMaterials.ZINC_INGOT.get(), MaterialGrade.B), 0.0F, 0.15F, 0,
                                        "Zinc (Zn)", "Volatile (boils 907 C). Stone & Deepslate (Y -32..32).", ACCENT_CYAN),
                                new HoloNode(bronze, 1.0F, 0.15F, 0,
                                        "Bronze (Cu-Sn)", "Hardened alloy for durable workshop tooling.", ACCENT_GOLD),
                                new HoloNode(brass, 2.0F, 0.15F, 0,
                                        "Brass (Cu-Zn)", "Corrosion-Resistant alloy for valves & instruments.", ACCENT_GOLD)
                        ))
        );
    }

    private static ItemStack graded(ItemLike item, MaterialGrade grade) {
        ItemStack stack = new ItemStack(item);
        GradeStacks.setGrade(stack, grade);
        return stack;
    }

    public static void open() {
        Minecraft.getInstance().gui.setScreen(new FieldManualScreen());
    }

    @Override
    protected void init() {
        int btnW = 86;
        int gap = 6;
        int totalW = stages.size() * btnW + (stages.size() - 1) * gap;
        int startX = (this.width - totalW) / 2;
        int barY = this.height - 30;

        for (int i = 0; i < stages.size(); i++) {
            final int idx = i;
            addRenderableWidget(Button.builder(Component.literal(stages.get(i).tab()), b -> {
                stageIdx = idx;
                focusIdx = 0;
            }).bounds(startX + i * (btnW + gap), barY, btnW, 20).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Full-screen translucent holographic backdrop + subtle grid
        graphics.fill(0, 0, this.width, this.height, BG_SCRIM);
        for (int gx = 24; gx < this.width; gx += 32) {
            for (int gy = 48; gy < this.height - 48; gy += 32) {
                graphics.fill(gx, gy, gx + 1, gy + 1, 0x334A6078);
            }
        }

        Stage stage = stages.get(stageIdx);
        int cx = this.width / 2;
        int cy = this.height / 2 - 12;

        // Top minimal floating header
        graphics.centeredText(this.font, stage.title(), cx, 14, ACCENT_CYAN);
        graphics.centeredText(this.font, stage.summary(), cx, 26, TEXT_DIM);
        graphics.fill(cx - 140, 39, cx + 140, 40, HUD_BORDER);

        // Draw holographic connector lines between sequential nodes
        List<HoloNode> nodes = stage.nodes();
        float scale = 2.6F;
        int spacingX = Math.min(82, Math.max(58, (this.width - 100) / Math.max(1, nodes.size())));
        int spacingY = 58;

        for (int i = 0; i + 1 < nodes.size(); i++) {
            HoloNode a = nodes.get(i);
            HoloNode b = nodes.get(i + 1);
            int ax = cx + Math.round(a.gx * spacingX);
            int ay = cy - Math.round(a.gy * spacingY);
            int bx = cx + Math.round(b.gx * spacingX);
            int by = cy - Math.round(b.gy * spacingY);
            if (Math.abs(ay - by) < 10) {
                int x1 = Math.min(ax, bx) + 24;
                int x2 = Math.max(ax, bx) - 24;
                if (x2 > x1) {
                    graphics.fill(x1, ay, x2, ay + 2, 0x8858ACD9);
                }
            }
        }

        // Render large floating 3D isometric blocks + interactive hover focus
        ItemStack hoveredStack = ItemStack.EMPTY;
        int hoveredNodeIdx = -1;
        for (int i = 0; i < nodes.size(); i++) {
            HoloNode n = nodes.get(i);
            int nx = cx + Math.round(n.gx * spacingX);
            int ny = cy - Math.round(n.gy * spacingY);
            int boxHalf = 24;
            boolean isHover = mouseX >= nx - boxHalf && mouseX <= nx + boxHalf
                    && mouseY >= ny - boxHalf && mouseY <= ny + boxHalf;
            if (isHover) {
                hoveredStack = n.item();
                hoveredNodeIdx = i;
                focusIdx = i;
            }
            boolean active = (i == focusIdx);

            // Futuristic corner brackets around the 3D hologram node
            int col = active ? n.color() : 0x664A6078;
            drawBrackets(graphics, nx - boxHalf, ny - boxHalf, nx + boxHalf, ny + boxHalf, col, active ? 7 : 5);
            if (active) {
                graphics.fill(nx - boxHalf + 2, ny - boxHalf + 2, nx + boxHalf - 2, ny + boxHalf - 2, 0x2258ACD9);
            }

            // Large 3D isometric item/block render
            graphics.pose().pushMatrix();
            graphics.pose().translate(nx - 8 * scale, ny - 8 * scale);
            graphics.pose().scale(scale, scale);
            graphics.item(n.item(), 0, 0);
            graphics.pose().popMatrix();

            // Crisp floating caption underneath
            graphics.centeredText(this.font, n.label(), nx, ny + boxHalf + 5, active ? TEXT_MAIN : TEXT_DIM);
        }

        // Focused step detail readout + failure warning bar (above bottom stage pills)
        HoloNode focused = nodes.get(Math.clamp(focusIdx, 0, nodes.size() - 1));
        int infoW = Math.min(440, this.width - 32);
        int infoX = cx - infoW / 2;
        int infoY = this.height - 88;
        graphics.fill(infoX, infoY, infoX + infoW, infoY + 48, HUD_BG);
        graphics.fill(infoX, infoY, infoX + infoW, infoY + 1, focused.color());
        graphics.fill(infoX, infoY + 47, infoX + infoW, infoY + 48, HUD_BORDER);

        graphics.text(this.font, focused.label() + "  —  ", infoX + 10, infoY + 7, focused.color(), false);
        int detailX = infoX + 10 + this.font.width(focused.label() + "  —  ");
        List<FormattedCharSequence> detailLines = this.font.split(Component.literal(focused.detail()), infoW - (detailX - infoX) - 10);
        if (!detailLines.isEmpty()) {
            graphics.text(this.font, detailLines.get(0), detailX, infoY + 7, TEXT_MAIN, false);
        }

        // Failure / tip line at bottom of HUD card
        graphics.text(this.font, stage.failureNote(), infoX + 10, infoY + 28, ACCENT_EMBER, false);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        if (!hoveredStack.isEmpty() && hoveredNodeIdx >= 0) {
            graphics.setTooltipForNextFrame(this.font, hoveredStack, mouseX, mouseY);
        }
    }

    private static void drawBrackets(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c, int len) {
        g.fill(x1, y1, x1 + len, y1 + 1, c); g.fill(x1, y1, x1 + 1, y1 + len, c);
        g.fill(x2 - len, y1, x2, y1 + 1, c); g.fill(x2 - 1, y1, x2, y1 + len, c);
        g.fill(x1, y2 - 1, x1 + len, y2, c); g.fill(x1, y2 - len, x1 + 1, y2, c);
        g.fill(x2 - len, y2 - 1, x2, y2, c); g.fill(x2 - 1, y2 - len, x2, y2, c);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
