package caldoris.palette;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

public final class Clip {
    private Clip() {
    }

    private static Field handlerField;
    private static boolean looked;

    private static Object handler() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (!looked) {
                looked = true;
                for (Field f : Minecraft.class.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers()) && f.getType() == KeyboardHandler.class) {
                        f.setAccessible(true);
                        handlerField = f;
                        break;
                    }
                }
            }
            return handlerField == null ? null : handlerField.get(mc);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    public static String get() {
        Object h = handler();
        Object r = Refl.call(h, "getClipboard");
        if (r instanceof String s) return s;
        try {
            if (!java.awt.GraphicsEnvironment.isHeadless()) {
                Object data = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor);
                if (data instanceof String s) return s;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    public static boolean set(String text) {
        Object h = handler();
        if (Refl.call(h, "setClipboard", text) != Refl.FAIL) return true;
        try {
            if (!java.awt.GraphicsEnvironment.isHeadless()) {
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(text), null);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
