package caldoris.palette;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import org.lwjgl.input.Mouse;

public final class Gfx {
    private Gfx() {
    }

    public static final int WHITE = 0xFFFFFFFF;
    public static final int GRAY = 0xFFAAAAAA;

    public static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static boolean leftDown() {
        return Mouse.isButtonDown(0);
    }

    public static void text(FontRenderer fr, String s, int x, int y, int color) {
        fr.drawStringWithShadow(s, x, y, color);
    }

    public static void centered(FontRenderer fr, String s, int cx, int y, int color) {
        fr.drawStringWithShadow(s, cx - fr.getStringWidth(s) / 2, y, color);
    }

    public static String ellipsize(FontRenderer fr, String s, int maxW) {
        if (fr.getStringWidth(s) <= maxW) return s;
        return fr.trimStringToWidth(s, Math.max(0, maxW - fr.getStringWidth("..."))) + "...";
    }

    public static void scrollbar(int x, int y, int w, int h, int scroll, int visible, int total) {
        Gui.drawRect(x, y, x + w, y + h, 0xFF000000);
        if (total <= visible) return;
        int max = total - visible;
        int thumbH = Math.max(12, (h - 2) * visible / total);
        int ty = y + 1 + (int) ((long) (h - 2 - thumbH) * scroll / max);
        Gui.drawRect(x, ty, x + w, ty + thumbH, 0xFF808080);
        Gui.drawRect(x, ty, x + w - 1, ty + thumbH - 1, 0xFFC0C0C0);
    }

    public static int scrollFromMouse(int my, int y, int h, int visible, int total) {
        int max = Math.max(0, total - visible);
        if (max == 0) return 0;
        int thumbH = Math.max(12, (h - 2) * visible / total);
        double frac = (my - y - 1 - thumbH / 2.0) / Math.max(1, h - 2 - thumbH);
        return (int) Math.max(0, Math.min(max, Math.round(frac * max)));
    }

    public static void slot(int x, int y, int size, int inner) {
        int b = size >= 36 ? 2 : 1;
        Gui.drawRect(x, y, x + size, y + size, inner);
        Gui.drawRect(x, y, x + size - b, y + b, 0xFF373737);
        Gui.drawRect(x, y, x + b, y + size - b, 0xFF373737);
        Gui.drawRect(x + b, y + size - b, x + size, y + size, 0xFFFFFFFF);
        Gui.drawRect(x + size - b, y + b, x + size, y + size, 0xFFFFFFFF);
    }

    public static void altArrow(int x, int y, int h, int minY) {
        int mid = y + h / 2;
        int color = 0xFFB4B4B4;
        Gui.drawRect(x + 4, Math.max(mid - 7, minY), x + 5, mid + 1, color);
        Gui.drawRect(x + 4, mid, x + 38, mid + 1, color);
        for (int k = 0; k < 4; k++) {
            Gui.drawRect(x + 34 + k, mid - 3 + k, x + 35 + k, mid - 2 + k, color);
            Gui.drawRect(x + 34 + k, mid + 3 - k, x + 35 + k, mid + 4 - k, color);
        }
    }

    public static void divider(int x0, int x1, int y, boolean shadowBelow) {
        Gui.drawRect(x0, y, x1, y + 1, 0xFF000000);
        Gui.drawRect(x0, y + 1, x1, y + 2, 0xFF3C3C3C);
        for (int i = 0; i < 5; i++) {
            int a = (0xB0 >> i) << 24;
            if (shadowBelow) Gui.drawRect(x0, y + 2 + i, x1, y + 3 + i, a);
            else Gui.drawRect(x0, y - i - 1, x1, y - i, a);
        }
    }

    public static void listPanel(int x0, int y0, int x1, int y1) {
        Gui.drawRect(x0, y0, x1, y1, 0x48000000);
        Gui.drawRect(x0, y0, x1, y0 + 1, 0xFF000000);
        Gui.drawRect(x0, y1 - 1, x1, y1, 0xFF000000);
        Gui.drawRect(x0, y0, x0 + 1, y1, 0xFF000000);
        Gui.drawRect(x1 - 1, y0, x1, y1, 0xFF000000);
    }

    public static void selection(int x0, int y0, int x1, int y1, boolean selected, boolean hover) {
        if (selected) {
            Gui.drawRect(x0, y0, x1, y1, 0x50FFFFFF);
            Gui.drawRect(x0, y0, x0 + 2, y1, 0xFFFFFFFF);
        } else if (hover) {
            Gui.drawRect(x0, y0, x1, y1, 0x28FFFFFF);
        }
    }

    public static void dropArrow(int cx, int cy) {
        for (int pass = 0; pass < 2; pass++) {
            int o = pass == 0 ? 1 : 0;
            int color = pass == 0 ? 0xFF3F3F3F : 0xFFFFFFFF;
            Gui.drawRect(cx - 4 + o, cy - 2 + o, cx + 5 + o, cy - 1 + o, color);
            Gui.drawRect(cx - 3 + o, cy - 1 + o, cx + 4 + o, cy + o, color);
            Gui.drawRect(cx - 2 + o, cy + o, cx + 3 + o, cy + 1 + o, color);
            Gui.drawRect(cx - 1 + o, cy + 1 + o, cx + 2 + o, cy + 2 + o, color);
            Gui.drawRect(cx + o, cy + 2 + o, cx + 1 + o, cy + 3 + o, color);
        }
    }
}
