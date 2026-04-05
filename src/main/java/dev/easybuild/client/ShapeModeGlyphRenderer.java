package dev.easybuild.client;

import dev.easybuild.ShapeMode;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Wheel icons for each {@link ShapeMode} (horizontal segment, floor diamond, vertical slab, etc.). */
public final class ShapeModeGlyphRenderer {
    private ShapeModeGlyphRenderer() {
    }

    public static void draw(GuiGraphics g, ShapeMode mode, int cx, int cy, int color) {
        switch (mode) {
            case DISABLED -> drawDisabled(g, cx, cy, color);
            case SINGLE -> drawSingle(g, cx, cy, color);
            case LINE_AXIS -> drawLineAxis(g, cx, cy, color);
            case LINE_FREE -> drawLineFree(g, cx, cy, color);
            case FLOOR -> drawFloor(g, cx, cy, color);
            case WALL -> drawWall(g, cx, cy, color);
        }
    }

    private static void drawDisabled(GuiGraphics g, int cx, int cy, int color) {
        line(g, cx - 8, cy - 8, cx + 8, cy + 8, color);
        line(g, cx - 8, cy + 8, cx + 8, cy - 8, color);
    }

    /** Small cube (single block). */
    private static void drawSingle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 4, cy - 4, cx + 5, cy + 5, color);
    }

    /** Axis line: thick horizontal bar only (no vertical cross). */
    private static void drawLineAxis(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 12, cy - 2, cx + 13, cy + 3, color);
    }

    /** Free line: thinner diagonal to distinguish from axis-aligned bar. */
    private static void drawLineFree(GuiGraphics g, int cx, int cy, int color) {
        line(g, cx - 10, cy + 5, cx + 10, cy - 5, color);
        line(g, cx - 10, cy + 6, cx + 10, cy - 4, color);
    }

    /** Horizontal plane in perspective: filled diamond / isometric tile. */
    private static void drawFloor(GuiGraphics g, int cx, int cy, int color) {
        for (int dy = -6; dy <= 6; dy++) {
            int halfW = Mth.floor(10.0f - Math.abs(dy) * (10.0f / 6.5f));
            halfW = Math.max(halfW, 1);
            g.fill(cx - halfW, cy + dy, cx + halfW + 1, cy + dy + 1, color);
        }
    }

    /** Vertical sheet: tall narrow rectangle (no horizontal crossbar). */
    private static void drawWall(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 11, cx + 3, cy + 12, color);
    }

    private static void line(GuiGraphics g, double x0d, double y0d, double x1d, double y1d, int color) {
        int x0 = Mth.floor(x0d);
        int y0 = Mth.floor(y0d);
        int x1 = Mth.floor(x1d);
        int y1 = Mth.floor(y1d);
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        while (true) {
            g.fill(x0, y0, x0 + 1, y0 + 1, color);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
        }
    }
}
