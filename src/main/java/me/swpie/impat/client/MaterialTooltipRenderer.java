package me.swpie.impat.client;

import me.swpie.impat.foundation.material.MaterialProfiles;
import me.swpie.impat.foundation.material.MaterialTrait;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;

/**
 * Renders a crisp visual Materials Science tooltip block:
 * - Row 1 (if graded): 5-pip quality meter + colored quality label (+ optional chemical formula)
 * - Row 2 (if traits): custom-bordered dark pill badges with 7x7 pixel-art trait icons
 */
public final class MaterialTooltipRenderer implements ClientTooltipComponent {
    private static final int PIP_SIZE = 5;
    private static final int PIP_GAP = 2;
    private static final int PILL_H = 12;
    private static final int PILL_GAP = 4;
    private static final int ICON_SIZE = 7;

    private final MaterialProfiles.TooltipData data;

    public MaterialTooltipRenderer(MaterialProfiles.TooltipData data) {
        this.data = data;
    }

    @Override
    public int getHeight(Font font) {
        int h = 0;
        if (data.grade() != null || data.formula() != null) h += 12;
        if (!data.traits().isEmpty()) h += PILL_H + 3;
        return Math.max(h, 10);
    }

    @Override
    public int getWidth(Font font) {
        int row1 = 0;
        if (data.grade() != null) {
            row1 += 5 * (PIP_SIZE + PIP_GAP) + 3;
            row1 += font.width(qualityLabel());
        }
        if (data.formula() != null) {
            if (row1 > 0) row1 += 8;
            row1 += font.width(data.formula());
        }
        int row2 = 0;
        for (int i = 0; i < data.traits().size(); i++) {
            if (i > 0) row2 += PILL_GAP;
            row2 += pillWidth(font, data.traits().get(i));
        }
        return Math.max(row1, row2);
    }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        int cy = y;
        if (data.grade() != null || data.formula() != null) {
            if (data.grade() != null) {
                int filled = data.grade().ordinal() + 1;
                int color = data.orHigher() ? 0xFFF2BE49 : data.grade().color();
                int px = x;
                int py = cy + 2;
                for (int i = 0; i < 5; i++) {
                    // 1px dark border + filled/empty pip interior
                    graphics.fill(px, py, px + PIP_SIZE, py + PIP_SIZE, 0xFF1A1D22);
                    int inner = i < filled ? color : 0xFF3A4048;
                    graphics.fill(px + 1, py + 1, px + PIP_SIZE - 1, py + PIP_SIZE - 1, inner);
                    px += PIP_SIZE + PIP_GAP;
                }
            }
            cy += 12;
        }

        if (!data.traits().isEmpty()) {
            int px = x;
            for (MaterialTrait trait : data.traits()) {
                int pw = pillWidth(font, trait);
                int border = (trait.accentColor() & 0x00FFFFFF) | 0xCC000000;
                // Bordered pixel pill (subtle chamfered corners: top/bottom inset by 1px)
                graphics.fill(px + 1, cy, px + pw - 1, cy + PILL_H, border);
                graphics.fill(px, cy + 1, px + pw, cy + PILL_H - 1, border);
                graphics.fill(px + 1, cy + 1, px + pw - 1, cy + PILL_H - 1, trait.bgColor());

                // 7x7 pixel-art trait icon
                drawMask(graphics, trait.iconMask(), px + 3, cy + 2, trait.accentColor());
                px += pw + PILL_GAP;
            }
        }
    }

    @Override
    public void extractText(GuiGraphicsExtractor graphics, Font font, int x, int y) {
        int cy = y;
        if (data.grade() != null || data.formula() != null) {
            int tx = x;
            if (data.grade() != null) {
                tx += 5 * (PIP_SIZE + PIP_GAP) + 3;
                Component label = qualityLabel();
                int labelColor = data.orHigher() ? 0xFFF2BE49 : data.grade().color();
                graphics.text(font, label, tx, cy + 1, labelColor, true);
                tx += font.width(label);
            }
            if (data.formula() != null) {
                if (data.grade() != null) tx += 6;
                graphics.text(font, data.formula(), tx, cy + 1, 0xFF9BA4B0, false);
            }
            cy += 12;
        }

        if (!data.traits().isEmpty()) {
            int px = x;
            for (MaterialTrait trait : data.traits()) {
                int pw = pillWidth(font, trait);
                graphics.text(font, trait.label(), px + 3 + ICON_SIZE + 3, cy + 2, trait.accentColor(), false);
                px += pw + PILL_GAP;
            }
        }
    }

    private Component qualityLabel() {
        MaterialGrade g = data.grade();
        if (g == null) return Component.empty();
        if (data.orHigher()) {
            return Component.translatable("tooltip.impmat.grade_or_higher_short", g.displayName());
        }
        return g.displayName();
    }

    private static int pillWidth(Font font, MaterialTrait trait) {
        return 3 + ICON_SIZE + 3 + font.width(trait.label()) + 4;
    }

    private static void drawMask(GuiGraphicsExtractor graphics, String[] mask, int x, int y, int color) {
        for (int row = 0; row < mask.length; row++) {
            String line = mask[row];
            for (int col = 0; col < line.length(); col++) {
                if (line.charAt(col) == '#') {
                    graphics.fill(x + col, y + row, x + col + 1, y + row + 1, color);
                }
            }
        }
    }
}
