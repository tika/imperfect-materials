package me.swpie.impat.client;

import me.swpie.impat.foundation.material.MaterialGraph;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Minecraft-native pannable, zoomable orthogonal Material Dependency Tree (AE2/GTNH style),
 * driven dynamically from {@link MaterialGraph}.
 */
public final class FieldManualScreen extends Screen {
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
    private static final int ROW_STEP = 38;

    private record Placed(MaterialGraph.Node node, int x, int y) {}

    private final MaterialGraph graph;
    private final List<Placed> placed = new ArrayList<>();
    private final Map<String, Placed> placedById = new HashMap<>();

    private float panX = 18;
    private float panY = 18;
    private float zoom = 0.68F;
    private boolean showGrid = true;
    private boolean dragging;
    private @Nullable String pinnedId;

    private int graphW;
    private int graphH;

    public FieldManualScreen() {
        super(Component.translatable("item.impmat.field_manual"));
        this.graph = MaterialGraph.build();
        layoutGraph();
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new FieldManualScreen());
    }

    private void layoutGraph() {
        int[] counts = new int[5];
        for (MaterialGraph.Node n : graph.nodes()) counts[n.col()]++;
        int maxRows = 0;
        for (int c : counts) maxRows = Math.max(maxRows, c);
        graphW = 5 * COL_STEP + 30;
        graphH = maxRows * ROW_STEP + 40;

        int[] rowIdx = new int[5];
        for (MaterialGraph.Node n : graph.nodes()) {
            int colH = counts[n.col()] * ROW_STEP;
            int startY = 20 + (graphH - 40 - colH) / 2;
            int x = 16 + n.col() * COL_STEP;
            int y = startY + rowIdx[n.col()]++ * ROW_STEP;
            Placed p = new Placed(n, x, y);
            placed.add(p);
            placedById.put(n.id(), p);
        }
    }

    private void fitToView() {
        int vw = Math.max(100, this.width - 24);
        int vh = Math.max(100, this.height - 54);
        zoom = Math.clamp(Math.min((float) vw / graphW, (float) vh / graphH) * 0.96F, 0.32F, 1.35F);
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
            Placed hit = findNodeAt(event.x(), event.y(), vx, vy);
            if (hit != null) {
                pinnedId = hit.node.id().equals(pinnedId) ? null : hit.node.id();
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
        float nextZoom = Math.clamp(zoom * (scrollY > 0 ? 1.12F : 0.89F), 0.32F, 1.85F);
        float wx = ((float) mouseX - vx - panX) / oldZoom;
        float wy = ((float) mouseY - vy - panY) / oldZoom;
        zoom = nextZoom;
        panX = (float) mouseX - vx - wx * zoom;
        panY = (float) mouseY - vy - wy * zoom;
        return true;
    }

    private @Nullable Placed findNodeAt(double mx, double my, int vx, int vy) {
        float wx = ((float) mx - vx - panX) / zoom;
        float wy = ((float) my - vy - panY) / zoom;
        for (Placed p : placed) {
            if (wx >= p.x && wx <= p.x + NODE_W && wy >= p.y && wy <= p.y + NODE_H) {
                return p;
            }
        }
        return null;
    }

    private Set<String> walk(String start, Function<String, List<String>> nextFn) {
        Set<String> seen = new HashSet<>();
        ArrayDeque<String> q = new ArrayDeque<>();
        q.add(start);
        while (!q.isEmpty()) {
            String cur = q.poll();
            for (String nxt : nextFn.apply(cur)) {
                if (seen.add(nxt)) q.add(nxt);
            }
        }
        return seen;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int vx = 8, vy = 26, vw = this.width - 16, vh = this.height - 44;

        g.fill(0, 0, this.width, this.height, WIN_BG);
        g.fill(0, 0, this.width, 2, WIN_HI);
        g.fill(0, 0, 2, this.height, WIN_HI);
        g.fill(0, this.height - 2, this.width, this.height, WIN_SH);
        g.fill(this.width - 2, 0, this.width, this.height, WIN_SH);

        g.text(this.font, "Materials Science Tree · " + placed.size() + " materials", 10, 10, INK, false);

        g.fill(vx - 1, vy - 1, vx + vw + 1, vy + vh + 1, WIN_SH);
        g.fill(vx, vy, vx + vw, vy + vh, CANVAS_BG);

        Placed hovered = findNodeAt(mouseX, mouseY, vx, vy);
        String focusId = pinnedId != null ? pinnedId : (hovered != null ? hovered.node.id() : null);
        Set<String> upSet = focusId != null ? walk(focusId, graph::parentsOf) : Set.of();
        Set<String> downSet = focusId != null ? walk(focusId, graph::childrenOf) : Set.of();

        g.enableScissor(vx, vy, vx + vw, vy + vh);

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

        g.pose().pushMatrix();
        g.pose().translate(vx + panX, vy + panY);
        g.pose().scale(zoom, zoom);

        for (int pass = 0; pass < 2; pass++) {
            for (MaterialGraph.Edge e : graph.edges()) {
                boolean isUp = focusId != null && (e.to().equals(focusId) || upSet.contains(e.to())) && upSet.contains(e.from());
                boolean isDown = focusId != null && (e.from().equals(focusId) || downSet.contains(e.from())) && downSet.contains(e.to());
                boolean highlighted = isUp || isDown;
                if ((pass == 0) == highlighted) continue;

                Placed a = placedById.get(e.from());
                Placed b = placedById.get(e.to());
                if (a == null || b == null) continue;
                int x1 = a.x + NODE_W;
                int y1 = a.y + NODE_H / 2;
                int x2 = b.x;
                int y2 = b.y + NODE_H / 2;
                int midX = (x1 + x2) / 2;
                int col = isUp ? EDGE_UP : isDown ? EDGE_DOWN : (focusId != null ? EDGE_DIM : EDGE_IDLE);
                int t = highlighted ? 2 : 1;

                g.fill(Math.min(x1, midX), y1, Math.max(x1, midX) + t, y1 + t, col);
                g.fill(midX, Math.min(y1, y2), midX + t, Math.max(y1, y2) + t, col);
                g.fill(Math.min(midX, x2), y2, Math.max(midX, x2) + t, y2 + t, col);
            }
        }

        for (Placed p : placed) {
            MaterialGraph.Node n = p.node;
            boolean isFocus = n.id().equals(focusId);
            boolean isUp = upSet.contains(n.id());
            boolean isDown = downSet.contains(n.id());
            int bg = isFocus ? CARD_FOCUS : isUp ? CARD_UP : isDown ? CARD_DOWN : CARD_BG;
            int border = isFocus ? 0xFF2B6B2B : isUp ? EDGE_UP : isDown ? EDGE_DOWN : CARD_BORDER;

            g.fill(p.x, p.y, p.x + NODE_W, p.y + NODE_H, border);
            g.fill(p.x + 1, p.y + 1, p.x + NODE_W - 1, p.y + NODE_H - 1, bg);
            g.item(n.icon(), p.x + 3, p.y + 7);
            g.text(this.font, n.label(), p.x + 22, p.y + 4, INK, false);
            g.fill(p.x + 22, p.y + 15, p.x + NODE_W - 3, p.y + 26, PILL_BG);
            g.text(this.font, n.station(), p.x + 25, p.y + 17, PILL_TEXT, false);
        }

        g.pose().popMatrix();
        g.disableScissor();

        int by = this.height - 13;
        String hint = focusId != null
                ? placedById.get(focusId).node.label() + " · Inputs: " + upSet.size() + " · Unlocks: " + downSet.size()
                  + (pinnedId != null ? " (pinned)" : "")
                : "Hover to trace · Click to pin";
        g.text(this.font, hint, 10, by, INK, false);
        String controls = "Drag: Pan · Scroll: Zoom";
        g.text(this.font, controls, this.width - this.font.width(controls) - 10, by, WIN_SH, false);

        super.extractRenderState(g, mouseX, mouseY, partialTick);

        if (hovered != null) {
            g.setTooltipForNextFrame(this.font, hovered.node.icon(), mouseX, mouseY);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
