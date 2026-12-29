package caldoris.palette;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

public final class Gfx {
    private Gfx() {
    }

    public static final int WHITE = 0xFFFFFFFF;
    public static final int GRAY = 0xFFAAAAAA;

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static boolean leftDown() {
        return Input.mouseDown(0);
    }

    public static void text(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color) {
        g.text(font, s, x, y, color, true);
    }

    public static void centered(GuiGraphicsExtractor g, Font font, String s, int cx, int y, int color) {
        g.text(font, s, cx - font.width(s) / 2, y, color, true);
    }

    public static void scrollbar(GuiGraphicsExtractor g, int x, int y, int w, int h, int scroll, int visible, int total) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        if (total <= visible) return;
        int max = total - visible;
        int thumbH = Math.max(12, (h - 2) * visible / total);
        int ty = y + 1 + (int) ((long) (h - 2 - thumbH) * scroll / max);
        g.fill(x, ty, x + w, ty + thumbH, 0xFF808080);
        g.fill(x, ty, x + w - 1, ty + thumbH - 1, 0xFFC0C0C0);
    }

    public static int scrollFromMouse(double my, int y, int h, int visible, int total) {
        int max = Math.max(0, total - visible);
        if (max == 0) return 0;
        int thumbH = Math.max(12, (h - 2) * visible / total);
        double frac = (my - y - 1 - thumbH / 2.0) / Math.max(1, h - 2 - thumbH);
        return (int) Math.max(0, Math.min(max, Math.round(frac * max)));
    }

    public static void tooltip(GuiGraphicsExtractor g, Font font, String title, String body, int mx, int my, int sw, int sh) {
        int maxW = Math.min(200, sw - 30);
        List<String> lines = body == null || body.isEmpty() ? List.of() : wrap(font, body, maxW);
        int w = title == null ? 0 : font.width(title);
        for (String l : lines) w = Math.max(w, font.width(l));
        int h = (title == null ? 0 : (lines.isEmpty() ? 8 : 12)) + lines.size() * 10;
        int x = mx + 12;
        int y = my - 12;
        if (x + w + 6 > sw) x = Math.max(6, mx - w - 18);
        if (y + h + 6 > sh) y = Math.max(6, sh - h - 6);
        if (y < 6) y = 6;
        int x0 = x - 3, y0 = y - 3, x1 = x + w + 3, y1 = y + h + 3;
        int bg = 0xF0100010;
        g.fill(x0 + 1, y0, x1 - 1, y1, bg);
        g.fill(x0, y0 + 1, x1, y1 - 1, bg);
        int top = 0x505000FF;
        int bottom = 0x5028007F;
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, top);
        g.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, bottom);
        g.fill(x0 + 1, y0 + 2, x0 + 2, y1 - 2, top);
        g.fill(x1 - 2, y0 + 2, x1 - 1, y1 - 2, bottom);
        int ty = y;
        if (title != null) {
            g.text(font, title, x, ty, WHITE, true);
            ty += lines.isEmpty() ? 0 : 12;
        }
        for (String l : lines) {
            g.text(font, l, x, ty, GRAY, true);
            ty += 10;
        }
    }

    public static String ellipsize(Font font, String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        String dots = "...";
        int end = s.length();
        while (end > 0 && font.width(s.substring(0, end)) + font.width(dots) > maxW) end--;
        return s.substring(0, end) + dots;
    }

    public static List<String> wrap(Font font, String text, int maxW) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String trial = line.length() == 0 ? word : line + " " + word;
            if (font.width(trial) > maxW && line.length() > 0) {
                out.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(trial);
            }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    public static void slot(GuiGraphicsExtractor g, int x, int y, int size, int inner) {
        int b = size >= 36 ? 2 : 1;
        g.fill(x, y, x + size, y + size, inner);
        g.fill(x, y, x + size - b, y + b, 0xFF373737);
        g.fill(x, y, x + b, y + size - b, 0xFF373737);
        g.fill(x + b, y + size - b, x + size, y + size, 0xFFFFFFFF);
        g.fill(x + size - b, y + b, x + size, y + size, 0xFFFFFFFF);
    }

    public static void altArrow(GuiGraphicsExtractor g, int x, int y, int h, int minY) {
        int mid = y + h / 2;
        int color = 0xFFB4B4B4;
        g.fill(x + 4, Math.max(mid - 7, minY), x + 5, mid + 1, color);
        g.fill(x + 4, mid, x + 38, mid + 1, color);
        for (int k = 0; k < 4; k++) {
            g.fill(x + 34 + k, mid - 3 + k, x + 35 + k, mid - 2 + k, color);
            g.fill(x + 34 + k, mid + 3 - k, x + 35 + k, mid + 4 - k, color);
        }
    }

    public static void fadeDown(GuiGraphicsExtractor g, int x0, int x1, int y) {
        for (int i = 0; i < 5; i++) g.fill(x0, y + i, x1, y + i + 1, ((0xB0 >> i) << 24));
    }

    public static void fadeUp(GuiGraphicsExtractor g, int x0, int x1, int y) {
        for (int i = 0; i < 5; i++) g.fill(x0, y - i - 1, x1, y - i, ((0xB0 >> i) << 24));
    }

    public static void divider(GuiGraphicsExtractor g, int x0, int x1, int y, boolean shadowBelow) {
        g.fill(x0, y, x1, y + 1, 0xFF000000);
        g.fill(x0, y + 1, x1, y + 2, 0xFF3C3C3C);
        if (shadowBelow) fadeDown(g, x0, x1, y + 2);
        else fadeUp(g, x0, x1, y);
    }

    public static void listPanel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, 0x48000000);
        g.fill(x0, y0, x1, y0 + 1, 0xFF000000);
        g.fill(x0, y1 - 1, x1, y1, 0xFF000000);
        g.fill(x0, y0, x0 + 1, y1, 0xFF000000);
        g.fill(x1 - 1, y0, x1, y1, 0xFF000000);
    }

    public static void selection(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, boolean selected, boolean hover) {
        if (selected) {
            g.fill(x0, y0, x1, y1, 0x50FFFFFF);
            g.fill(x0, y0, x0 + 2, y1, 0xFFFFFFFF);
        } else if (hover) {
            g.fill(x0, y0, x1, y1, 0x28FFFFFF);
        }
    }

    public static void dropArrow(GuiGraphicsExtractor g, int cx, int cy) {
        for (int pass = 0; pass < 2; pass++) {
            int ox = pass == 0 ? 1 : 0;
            int color = pass == 0 ? 0xFF3F3F3F : 0xFFFFFFFF;
            g.fill(cx - 4 + ox, cy - 2 + ox, cx + 5 + ox, cy - 1 + ox, color);
            g.fill(cx - 3 + ox, cy - 1 + ox, cx + 4 + ox, cy + ox, color);
            g.fill(cx - 2 + ox, cy + ox, cx + 3 + ox, cy + 1 + ox, color);
            g.fill(cx - 1 + ox, cy + 1 + ox, cx + 2 + ox, cy + 2 + ox, color);
            g.fill(cx + ox, cy + 2 + ox, cx + 1 + ox, cy + 3 + ox, color);
        }
    }
}
