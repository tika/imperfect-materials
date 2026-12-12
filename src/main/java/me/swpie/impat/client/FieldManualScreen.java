package me.swpie.impat.client;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Minecraft-native pannable, zoomable orthogonal Material Dependency Tree (AE2/GTNH style).
 * Left-most column = natural world ores & reserves; progresses right through extraction,
 * refined metals/ceramics/gases, alloys/stations, and final workshop payoffs.
 * Hover any card to light up its full upstream (amber) and downstream (blue) dependency web.
 */
public final class FieldManualScreen extends Screen {
    // Classic Minecraft beveled GUI palette
    private static final int WIN_BG = 0xFFC6C6C6;
    private static final int WIN_HI = 0xFFFFFFFF;
    private static final int WIN_SH = 0xFF555555;
    private static final int CANVAS_BG = 0xFFE6E6E6;
    private static final int GRID_DOT = 0xFFCCCCCC;
    private static final int CARD_BG = 0xFFD9D9D9;
    private static final int CARD_BORDER = 0xFF7B7B7B;
    private static final int CARD_UP = 0xFFE8C86A;
    private static final int CARD_DOWN = 0xFF7DC0E8;
    private static final int CARD_FOCUS = 0xFFC2E8A8;
    private static final int EDGE_IDLE = 0xFF9A9A9A;
    private static final int EDGE_DIM = 0xFFD4D4D4;
    private static final int EDGE_UP = 0xFFD48A18;
    private static final int EDGE_DOWN = 0xFF1F82C4;
    private static final int INK = 0xFF222222;
    private static final int PILL_BG = 0xFF3A3F45;
    private static final int PILL_TEXT = 0xFFEAEAEA;

    private static final int NODE_W = 112;
    private static final int NODE_H = 30;
    private static final int COL_STEP = 148;
    private static final int ROW_STEP = 40;

    private record Node(String id, int col, String label, String station, ItemStack icon, int x, int y) {}
    private record Edge(String from, String to) {}

    private final List<Node> nodes = new ArrayList<>();
    private final Map<String, Node> byId = new HashMap<>();
    private final List<Edge> edges = new ArrayList<>();
    private final Map<String, List<String>> parents = new HashMap<>();
    private final Map<String, List<String>> children = new HashMap<>();

    private float panX = 18;
    private float panY = 18;
    private float zoom = 0.72F;
    private boolean showGrid = true;
    private boolean dragging;
    private @Nullable String pinnedId;

    private int graphW;
    private int graphH;

    public FieldManualScreen() {
        super(Component.translatable("item.impmat.field_manual"));
        buildGraph();
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new FieldManualScreen());
    }

    private void buildGraph() {
        record RawNode(String id, int col, String label, String station, ItemStack icon) {}
        List<RawNode> raw = List.of(
                // Col 0: Natural World
                new RawNode("malachite",   0, "Malachite",     "Shallow Vein",   stack(ImperfectMaterials.RAW_MALACHITE.get())),
                new RawNode("chalco",      0, "Chalcopyrite",  "Sulfide Vein",   stack(ImperfectMaterials.RAW_CHALCOPYRITE.get())),
                new RawNode("tin_ore",     0, "Tin / Gravel",  "Y 24..96",       stack(ImperfectMaterials.TIN_ORE_ITEM.get())),
                new RawNode("zinc_ore",    0, "Zinc Ore",      "Y -32..32",      stack(ImperfectMaterials.ZINC_ORE_ITEM.get())),
                new RawNode("galena_ore",  0, "Galena Ore",    "Y -48..16",      stack(ImperfectMaterials.GALENA_ORE_ITEM.get())),
                new RawNode("clay",        0, "River Clay",    "Surface",        stack(Items.CLAY_BALL)),
                new RawNode("kaolin_ore",  0, "Kaolin Clay",   "Y 48..112",      stack(ImperfectMaterials.KAOLIN_ORE_ITEM.get())),
                new RawNode("limestone",   0, "Limestone",     "Y 16..72",       stack(ImperfectMaterials.LIMESTONE_ITEM.get())),
                new RawNode("bone",        0, "Bone",          "Biological",     stack(Items.BONE)),
                new RawNode("quartz",      0, "Quartz",        "Silica",         stack(Items.QUARTZ)),
                new RawNode("rubber_tree", 0, "Rubber Tree",   "Jungle/Swamp",   stack(ImperfectMaterials.RUBBER_LOG_ITEM.get())),
                new RawNode("oil_shale",   0, "Oil Shale",     "Y -16..68",      stack(ImperfectMaterials.OIL_SHALE_ITEM.get())),
                new RawNode("sulfur_vent", 0, "Sulfur Vent",   "Y -48..20",      stack(ImperfectMaterials.SULFUR_VENT_ITEM.get())),

                // Col 1: Extraction & Precursors
                new RawNode("roasted_cu",  1, "Roasted Cu",    "Roasting Oven",  stack(ImperfectMaterials.ROASTED_COPPER_DUST.get())),
                new RawNode("cu_bloom",    1, "Copper Bloom",  "Bloomery",       stack(ImperfectMaterials.COPPER_BLOOM.get())),
                new RawNode("raw_tin",     1, "Raw Tin",       "Mine / Pan",     stack(ImperfectMaterials.RAW_TIN.get())),
                new RawNode("raw_zinc",    1, "Raw Zinc",      "Mine",           stack(ImperfectMaterials.RAW_ZINC.get())),
                new RawNode("raw_galena",  1, "Raw Galena",    "PbS (+Ag)",      stack(ImperfectMaterials.RAW_GALENA.get())),
                new RawNode("unfired_c",   1, "Unfired Pot",   "Hand Shape",     stack(ImperfectMaterials.UNFIRED_CRUCIBLE.get())),
                new RawNode("kaolin",      1, "Kaolin Ball",   "Mined",          stack(ImperfectMaterials.KAOLIN_CLAY.get())),
                new RawNode("quicklime",   1, "Quicklime",     "Calcined CaO",   stack(ImperfectMaterials.QUICKLIME.get())),
                new RawNode("bone_ash",    1, "Bone Ash",      "Calcined Flux",  stack(ImperfectMaterials.BONE_ASH.get())),
                new RawNode("cryst_seed",  1, "Crystal Seed",  "SiO2 + Flux",    stack(ImperfectMaterials.CRYSTAL_SEED.get())),
                new RawNode("raw_latex",   1, "Raw Latex",     "Latex Tap",      stack(ImperfectMaterials.RAW_LATEX.get())),
                new RawNode("bitumen",     1, "Raw Bitumen",   "Hydrocarbon",    stack(ImperfectMaterials.RAW_BITUMEN.get())),
                new RawNode("sulfur",      1, "Sulfur",        "Roast / Vent",   stack(ImperfectMaterials.SULFUR.get())),

                // Col 2: Refined Metals, Ceramics & Gases
                new RawNode("copper",      2, "Copper Ingot",  "Trip Hammer",    graded(ImperfectMaterials.COPPER_INGOT.get())),
                new RawNode("tin",         2, "Tin Ingot",     "232 C Melt",     graded(ImperfectMaterials.TIN_INGOT.get())),
                new RawNode("zinc",        2, "Zinc Ingot",    "907 C Boil!",    graded(ImperfectMaterials.ZINC_INGOT.get())),
                new RawNode("lead",        2, "Lead Ingot",    "Dense Pb",       graded(ImperfectMaterials.LEAD_INGOT.get())),
                new RawNode("clay_cruc",   2, "Clay Crucible", "1150 C Max",     stack(ImperfectMaterials.CLAY_CRUCIBLE.get())),
                new RawNode("firebrick",   2, "Firebrick",     "1600 C Lining",  stack(ImperfectMaterials.FIREBRICK.get())),
                new RawNode("porcelain",   2, "Porcelain",     "Insulator",      stack(ImperfectMaterials.PORCELAIN.get())),
                new RawNode("cured_rub",   2, "Cured Rubber",  "Vulcanized",     stack(ImperfectMaterials.CURED_RUBBER.get())),
                new RawNode("tar_pitch",   2, "Tar Pitch",     "2400t Fuel",     stack(ImperfectMaterials.TAR_PITCH.get())),
                new RawNode("gas_bottle",  2, "Gas Bottle",    "Rubber Stopper", stack(ImperfectMaterials.GAS_BOTTLE.get())),
                new RawNode("so2",         2, "SO2 Gas",       "Sulfur / Vent",  stack(ImperfectMaterials.SO2_BOTTLE.get())),
                new RawNode("h2so4",       2, "Sulfuric Acid", "Quench Bubble",  stack(ImperfectMaterials.SULFURIC_ACID.get())),
                new RawNode("h2",          2, "Hydrogen H2",   "+400 C Flare",   stack(ImperfectMaterials.HYDROGEN_BOTTLE.get())),

                // Col 3: Alloys & Workshop Stations
                new RawNode("crucible",    3, "Alloy Crucible","Age 1 Hearth",   stack(ImperfectMaterials.ALLOY_CRUCIBLE_ITEM.get())),
                new RawNode("bronze",      3, "Bronze Ingot",  "3 Cu + 1 Sn",    graded(ImperfectMaterials.BRONZE_INGOT.get())),
                new RawNode("brass",       3, "Brass Ingot",   "Sealed Cu+Zn",   graded(ImperfectMaterials.BRASS_INGOT.get())),
                new RawNode("silver",      3, "Silver Ingot",  "Cupelled Ag",    graded(ImperfectMaterials.SILVER_INGOT.get())),
                new RawNode("solder",      3, "Tin-Pb Solder", "Eutectic 183 C", stack(ImperfectMaterials.SOLDER_INGOT.get())),
                new RawNode("gasket",      3, "Rubber Gasket", "Pressure Seal",  stack(ImperfectMaterials.RUBBER_GASKET.get())),
                new RawNode("ceramic_jar", 3, "Ceramic Jar",   "16x Storage",    stack(ImperfectMaterials.CERAMIC_JAR_ITEM.get())),
                new RawNode("quench",      3, "Quench Trough", "Pan/Cool/Acid",  stack(ImperfectMaterials.QUENCH_TROUGH_ITEM.get())),

                // Col 4: Payoffs, Instruments & Systems
                new RawNode("bronze_pick", 4, "Bronze Pick",   "Hardened Tool",  stack(ImperfectMaterials.BRONZE_PICKAXE.get())),
                new RawNode("pyrometer",   4, "Pyrometer",     "Live C Gauge",   stack(ImperfectMaterials.PYROMETER.get())),
                new RawNode("piezo",       4, "Piezo Crystal", "Shock->Redstone",stack(ImperfectMaterials.PIEZO_CRYSTAL_ITEM.get())),
                new RawNode("dilatant",    4, "Dilatant Pad",  "0 Fall Damage",  stack(ImperfectMaterials.DILATANT_PAD_ITEM.get())),
                new RawNode("water_pump",  4, "Water Pump",    "Sealed Lift",    stack(ImperfectMaterials.WATER_PUMP_ITEM.get())),
                new RawNode("dynamo",      4, "Electrical Grid","120 FE/t",      stack(ImperfectMaterials.DYNAMO_ITEM.get()))
        );

        int[] counts = new int[5];
        for (RawNode r : raw) counts[r.col]++;
        int maxRows = 0;
        for (int c : counts) maxRows = Math.max(maxRows, c);
        graphW = 5 * COL_STEP + 30;
        graphH = maxRows * ROW_STEP + 40;

        int[] rowIdx = new int[5];
        for (RawNode r : raw) {
            int colH = counts[r.col] * ROW_STEP;
            int startY = 20 + (graphH - 40 - colH) / 2;
            int x = 16 + r.col * COL_STEP;
            int y = startY + rowIdx[r.col]++ * ROW_STEP;
            Node node = new Node(r.id, r.col, r.label, r.station, r.icon, x, y);
            nodes.add(node);
            byId.put(r.id, node);
            parents.put(r.id, new ArrayList<>());
            children.put(r.id, new ArrayList<>());
        }

        String[][] links = {
                {"malachite", "cu_bloom"}, {"chalco", "roasted_cu"}, {"chalco", "sulfur"}, {"chalco", "cu_bloom"},
                {"roasted_cu", "cu_bloom"}, {"cu_bloom", "copper"},
                {"tin_ore", "raw_tin"}, {"quench", "raw_tin"}, {"raw_tin", "tin"},
                {"zinc_ore", "raw_zinc"}, {"raw_zinc", "zinc"},
                {"galena_ore", "raw_galena"}, {"raw_galena", "lead"},
                {"clay", "unfired_c"}, {"unfired_c", "clay_cruc"}, {"clay_cruc", "crucible"},
                {"clay", "firebrick"}, {"bone_ash", "firebrick"}, {"firebrick", "crucible"},
                {"kaolin_ore", "kaolin"}, {"kaolin", "porcelain"}, {"bone_ash", "porcelain"}, {"quartz", "porcelain"},
                {"porcelain", "ceramic_jar"}, {"limestone", "quicklime"}, {"bone", "bone_ash"},
                {"quartz", "cryst_seed"}, {"bone_ash", "cryst_seed"},
                {"rubber_tree", "raw_latex"}, {"raw_latex", "cured_rub"}, {"sulfur", "cured_rub"},
                {"oil_shale", "bitumen"}, {"bitumen", "tar_pitch"},
                {"sulfur_vent", "sulfur"}, {"sulfur_vent", "so2"},
                {"cured_rub", "gas_bottle"}, {"gas_bottle", "so2"}, {"sulfur", "so2"},
                {"so2", "h2so4"}, {"quench", "h2so4"}, {"h2so4", "h2"}, {"zinc", "h2"}, {"gas_bottle", "h2"},
                {"h2", "crucible"},
                {"copper", "bronze"}, {"tin", "bronze"}, {"crucible", "bronze"},
                {"copper", "brass"}, {"zinc", "brass"}, {"crucible", "brass"},
                {"raw_galena", "silver"}, {"bone_ash", "silver"}, {"crucible", "silver"},
                {"lead", "solder"}, {"tin", "solder"}, {"crucible", "solder"},
                {"cured_rub", "gasket"},
                {"raw_latex", "ceramic_jar"}, {"h2so4", "ceramic_jar"}, {"tar_pitch", "ceramic_jar"},
                {"bronze", "bronze_pick"}, {"brass", "pyrometer"}, {"copper", "pyrometer"},
                {"cryst_seed", "piezo"}, {"brass", "piezo"}, {"quartz", "piezo"},
                {"cured_rub", "dilatant"}, {"bone_ash", "dilatant"}, {"clay", "dilatant"},
                {"gasket", "water_pump"}, {"copper", "water_pump"},
                {"copper", "dynamo"}, {"cured_rub", "dynamo"}
        };
        for (String[] l : links) {
            if (byId.containsKey(l[0]) && byId.containsKey(l[1])) {
                edges.add(new Edge(l[0], l[1]));
                children.get(l[0]).add(l[1]);
                parents.get(l[1]).add(l[0]);
            }
        }
    }

    private static ItemStack stack(ItemLike item) {
        return new ItemStack(item);
    }

    private static ItemStack graded(ItemLike item) {
        ItemStack s = new ItemStack(item);
        GradeStacks.setGrade(s, MaterialGrade.B);
        return s;
    }

    private void fitToView() {
        int vw = Math.max(100, this.width - 24);
        int vh = Math.max(100, this.height - 54);
        zoom = Math.clamp(Math.min((float) vw / graphW, (float) vh / graphH) * 0.96F, 0.35F, 1.35F);
        panX = (vw - graphW * zoom) * 0.5F;
        panY = (vh - graphH * zoom) * 0.5F;
    }

    @Override
    protected void init() {
        fitToView();
        int top = 6;
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                .bounds(this.width - 134, top, 42, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Fit"), b -> fitToView())
                .bounds(this.width - 88, top, 36, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Grid"), b -> showGrid = !showGrid)
                .bounds(this.width - 48, top, 40, 16).build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        int vx = 8, vy = 26, vw = this.width - 16, vh = this.height - 44;
        if (event.x() >= vx && event.x() <= vx + vw && event.y() >= vy && event.y() <= vy + vh) {
            Node hit = findNodeAt(event.x(), event.y(), vx, vy);
            if (hit != null) {
                pinnedId = hit.id.equals(pinnedId) ? null : hit.id;
                return true;
            }
            pinnedId = null;
            dragging = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) {
            panX += (float) dx;
            panY += (float) dy;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int vx = 8, vy = 26;
        float oldZoom = zoom;
        float nextZoom = Math.clamp(zoom * (scrollY > 0 ? 1.12F : 0.89F), 0.35F, 1.85F);
        float wx = ((float) mouseX - vx - panX) / oldZoom;
        float wy = ((float) mouseY - vy - panY) / oldZoom;
        zoom = nextZoom;
        panX = (float) mouseX - vx - wx * zoom;
        panY = (float) mouseY - vy - wy * zoom;
        return true;
    }

    private @Nullable Node findNodeAt(double mx, double my, int vx, int vy) {
        float wx = ((float) mx - vx - panX) / zoom;
        float wy = ((float) my - vy - panY) / zoom;
        for (Node n : nodes) {
            if (wx >= n.x && wx <= n.x + NODE_W && wy >= n.y && wy <= n.y + NODE_H) {
                return n;
            }
        }
        return null;
    }

    private Set<String> walk(String start, Map<String, List<String>> adj) {
        Set<String> seen = new HashSet<>();
        ArrayDeque<String> q = new ArrayDeque<>();
        q.add(start);
        while (!q.isEmpty()) {
            String cur = q.poll();
            for (String nxt : adj.getOrDefault(cur, List.of())) {
                if (seen.add(nxt)) q.add(nxt);
            }
        }
        return seen;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int vx = 8, vy = 26, vw = this.width - 16, vh = this.height - 44;

        // Classic vanilla beveled window outer frame
        g.fill(0, 0, this.width, this.height, WIN_BG);
        g.fill(0, 0, this.width, 2, WIN_HI);
        g.fill(0, 0, 2, this.height, WIN_HI);
        g.fill(0, this.height - 2, this.width, this.height, WIN_SH);
        g.fill(this.width - 2, 0, this.width, this.height, WIN_SH);

        g.text(this.font, "Materials Science Tree · " + nodes.size() + " materials", 10, 10, INK, false);

        // Recessed graph viewport border
        g.fill(vx - 1, vy - 1, vx + vw + 1, vy + vh + 1, WIN_SH);
        g.fill(vx, vy, vx + vw, vy + vh, CANVAS_BG);

        Node hovered = findNodeAt(mouseX, mouseY, vx, vy);
        String focusId = pinnedId != null ? pinnedId : (hovered != null ? hovered.id : null);
        Set<String> upSet = focusId != null ? walk(focusId, parents) : Set.of();
        Set<String> downSet = focusId != null ? walk(focusId, children) : Set.of();

        g.enableScissor(vx, vy, vx + vw, vy + vh);

        // Subtle engineering dot grid
        if (showGrid) {
            int step = Math.max(12, Math.round(24 * zoom));
            int ox = Math.floorMod(Math.round(panX), step);
            int oy = Math.floorMod(Math.round(panY), step);
            for (int gx = vx + ox; gx < vx + vw; gx += step) {
                for (int gy = vy + oy; gy < vy + vh; gy += step) {
                    g.fill(gx, gy, gx + 1, gy + 1, GRID_DOT);
                }
            }
        }

        // World-space transform for orthogonal edges + cards
        g.pose().pushMatrix();
        g.pose().translate(vx + panX, vy + panY);
        g.pose().scale(zoom, zoom);

        // 1. Draw idle/dimmed orthogonal edges first, then highlighted edges on top
        for (int pass = 0; pass < 2; pass++) {
            for (Edge e : edges) {
                boolean isUp = focusId != null && (e.to.equals(focusId) || upSet.contains(e.to)) && upSet.contains(e.from);
                boolean isDown = focusId != null && (e.from.equals(focusId) || downSet.contains(e.from)) && downSet.contains(e.to);
                boolean highlighted = isUp || isDown;
                if ((pass == 0) == highlighted) continue;

                Node a = byId.get(e.from);
                Node b = byId.get(e.to);
                if (a == null || b == null) continue;
                int x1 = a.x + NODE_W;
                int y1 = a.y + NODE_H / 2;
                int x2 = b.x;
                int y2 = b.y + NODE_H / 2;
                int midX = (x1 + x2) / 2;
                int col = isUp ? EDGE_UP : isDown ? EDGE_DOWN : (focusId != null ? EDGE_DIM : EDGE_IDLE);
                int t = highlighted ? 2 : 1;

                // Crisp orthogonal Manhattan connector: horizontal -> vertical -> horizontal
                g.fill(Math.min(x1, midX), y1, Math.max(x1, midX) + t, y1 + t, col);
                g.fill(midX, Math.min(y1, y2), midX + t, Math.max(y1, y2) + t, col);
                g.fill(Math.min(midX, x2), y2, Math.max(midX, x2) + t, y2 + t, col);
            }
        }

        // 2. Draw compact Minecraft item cards
        for (Node n : nodes) {
            boolean isFocus = n.id.equals(focusId);
            boolean isUp = upSet.contains(n.id);
            boolean isDown = downSet.contains(n.id);
            int bg = isFocus ? CARD_FOCUS : isUp ? CARD_UP : isDown ? CARD_DOWN : CARD_BG;
            int border = isFocus ? 0xFF2B6B2B : isUp ? EDGE_UP : isDown ? EDGE_DOWN : CARD_BORDER;

            g.fill(n.x, n.y, n.x + NODE_W, n.y + NODE_H, border);
            g.fill(n.x + 1, n.y + 1, n.x + NODE_W - 1, n.y + NODE_H - 1, bg);
            // Rendered real 16x16 Minecraft item icon
            g.item(n.icon, n.x + 3, n.y + 7);
            // Item title
            g.text(this.font, n.label, n.x + 22, n.y + 4, INK, false);
            // Dark station pill bar underneath (matching AE2/GTNH machine badge)
            g.fill(n.x + 22, n.y + 15, n.x + NODE_W - 3, n.y + 26, PILL_BG);
            g.text(this.font, n.station, n.x + 25, n.y + 17, PILL_TEXT, false);
        }

        g.pose().popMatrix();
        g.disableScissor();

        // Bottom status bar
        int by = this.height - 13;
        String hint = focusId != null
                ? byId.get(focusId).label + " · Inputs: " + upSet.size() + " · Unlocks: " + downSet.size()
                  + (pinnedId != null ? " (pinned)" : "")
                : "Hover to trace · Click to pin";
        g.text(this.font, hint, 10, by, INK, false);
        String controls = "Drag: Pan · Scroll: Zoom";
        g.text(this.font, controls, this.width - this.font.width(controls) - 10, by, WIN_SH, false);

        super.extractRenderState(g, mouseX, mouseY, partialTick);

        if (hovered != null) {
            g.setTooltipForNextFrame(this.font, hovered.icon, mouseX, mouseY);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
