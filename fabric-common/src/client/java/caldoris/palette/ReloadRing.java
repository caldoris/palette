package caldoris.palette;

import caldoris.palette.core.PaletteConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

public final class ReloadRing {
    private ReloadRing() {
    }

    private static final int BACKGROUND = 0xFF141414;
    private static Field progressField;
    private static Field fadeField;
    private static boolean looked;
    private static boolean scissored;
    private static volatile long hiddenStamp;
    private static Field screenField;
    private static Field guiField;
    private static Field guiScreenField;
    private static boolean screenLooked;

    public static boolean hidden() {
        return PaletteConfig.hideReloadScreen && System.nanoTime() - hiddenStamp < 400_000_000L;
    }

    public static boolean hiddenInput() {
        return PaletteConfig.reloadInput && hidden() && noScreen();
    }

    public static boolean hiddenPause() {
        return PaletteConfig.reloadUnpause && hidden() && noScreen();
    }

    private static boolean noScreen() {
        return screenNow(Minecraft.getInstance()) == null;
    }

    private static volatile boolean broken;
    private static Field[] overlayFields;

    private static void fail(Throwable t) {
        if (broken) return;
        broken = true;
        System.err.println("[Palette] reload screen replacement turned off for this session: " + t);
        t.printStackTrace();
    }

    public static boolean overlayPresent(Minecraft mc) {
        try {
            if (overlayFields == null) {
                java.util.List<Field> found = new java.util.ArrayList<>();
                for (Field f : Minecraft.class.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers()) && Overlay.class.isAssignableFrom(f.getType())) found.add(f);
                }
                for (Field f : Gui.class.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers()) && Overlay.class.isAssignableFrom(f.getType())) found.add(f);
                }
                for (Field f : found) f.setAccessible(true);
                overlayFields = found.toArray(new Field[0]);
            }
            screenNow(mc);
            for (Field f : overlayFields) {
                Object owner = f.getDeclaringClass() == Minecraft.class ? mc : (guiField == null ? null : guiField.get(mc));
                if (owner != null && f.get(owner) != null) return true;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return false;
    }

    public static Screen screenNow(Minecraft mc) {
        try {
            if (!screenLooked) {
                screenLooked = true;
                for (Field f : Minecraft.class.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers())) continue;
                    if (f.getType() == Gui.class && guiField == null) {
                        f.setAccessible(true);
                        guiField = f;
                    } else if (Screen.class.isAssignableFrom(f.getType()) && screenField == null) {
                        f.setAccessible(true);
                        screenField = f;
                    }
                }
                if (guiField != null) {
                    for (Field f : Gui.class.getDeclaredFields()) {
                        if (Modifier.isStatic(f.getModifiers()) || !Screen.class.isAssignableFrom(f.getType())) continue;
                        f.setAccessible(true);
                        guiScreenField = f;
                        break;
                    }
                }
            }
            if (guiField != null && guiScreenField != null) return (Screen) guiScreenField.get(guiField.get(mc));
            if (screenField != null) return (Screen) screenField.get(mc);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return null;
    }

    private static void lookup(Object overlay) {
        if (looked) return;
        looked = true;
        for (Field f : overlay.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            if (f.getType() == float.class && progressField == null) progressField = f;
            if (f.getType() == boolean.class && fadeField == null) fadeField = f;
        }
        if (progressField != null) progressField.setAccessible(true);
        if (fadeField != null) fadeField.setAccessible(true);
    }

    private static boolean fadeIn(Object overlay) {
        try {
            lookup(overlay);
            return fadeField != null && fadeField.getBoolean(overlay);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static float progress(Object overlay) {
        try {
            lookup(overlay);
            return progressField == null ? 0f : Math.max(0f, Math.min(1f, progressField.getFloat(overlay)));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0f;
        }
    }

    public static void begin(GuiGraphicsExtractor g, Object overlay, int mouseX, int mouseY, float delta) {
        scissored = false;
        if (broken) return;
        try {
            PaletteConfig.load();
            boolean reload = fadeIn(overlay);
            if (!(reload ? PaletteConfig.hideReloadScreen : PaletteConfig.hideStartupScreen)) return;
            Minecraft mc = Minecraft.getInstance();
            if (reload) {
                hiddenStamp = System.nanoTime();
                Screen screen = screenNow(mc);
                if (screen == null) {
                } else if (PaletteConfig.reloadDrawScreen) {
                    screen.extractBackground(g, mouseX, mouseY, delta);
                    screen.extractRenderState(g, mouseX, mouseY, delta);
                } else {
                    g.fill(0, 0, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), BACKGROUND);
                }
            } else {
                g.fill(0, 0, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), BACKGROUND);
            }
            g.enableScissor(0, 0, 0, 0);
            scissored = true;
        } catch (Throwable t) {
            fail(t);
        }
    }

    public static void end(GuiGraphicsExtractor g, Object overlay) {
        if (!scissored) return;
        scissored = false;
        try {
            g.disableScissor();
            Minecraft mc = Minecraft.getInstance();
            draw(g, progress(overlay), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), mc.getWindow().getGuiScale());
        } catch (Throwable t) {
            fail(t);
        }
    }

    private static void draw(GuiGraphicsExtractor g, float progress, int width, int height, double guiScale) {
        float outer = (float) Math.max(5.0, Math.min(12.0, 20.0 / guiScale));
        float inner = outer * 0.7f;
        float margin = outer * 0.9f + 2f;
        float cx = width - margin - outer;
        float cy = height - margin - outer;
        int x0 = (int) Math.floor(cx - outer) - 1;
        int x1 = (int) Math.ceil(cx + outer) + 1;
        int y0 = (int) Math.floor(cy - outer) - 1;
        int y1 = (int) Math.ceil(cy + outer) + 1;
        final int n = 4;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                int hit = 0;
                int lit = 0;
                for (int sy = 0; sy < n; sy++) {
                    for (int sx = 0; sx < n; sx++) {
                        float dx = x + (sx + 0.5f) / n - cx;
                        float dy = y + (sy + 0.5f) / n - cy;
                        float d = (float) Math.sqrt(dx * dx + dy * dy);
                        if (d < inner || d > outer) continue;
                        hit++;
                        double angle = Math.atan2(dx, -dy);
                        if (angle < 0) angle += Math.PI * 2;
                        if (angle / (Math.PI * 2) <= progress) lit++;
                    }
                }
                if (hit == 0) continue;
                float t = lit / (float) hit;
                float cover = hit / (float) (n * n);
                int gray = (int) (0x5A + t * (0xF2 - 0x5A));
                int alpha = (int) (cover * (0.55f + 0.4f * t) * 255f);
                g.fill(x, y, x + 1, y + 1, (alpha << 24) | (gray << 16) | (gray << 8) | gray);
            }
        }
    }
}
