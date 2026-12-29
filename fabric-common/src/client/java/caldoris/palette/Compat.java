package caldoris.palette;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;

public final class Compat {
    private Compat() {
    }

    private static Field mouseHandlerField;
    private static Method grabbedMethod;
    private static boolean grabbedLookup;

    public static boolean mouseGrabbed() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (!grabbedLookup) {
                grabbedLookup = true;
                try {
                    mouseHandlerField = Minecraft.class.getField("mouseHandler");
                    grabbedMethod = mouseHandlerField.getType().getMethod("isMouseGrabbed");
                } catch (ReflectiveOperationException | RuntimeException e) {
                    mouseHandlerField = null;
                    grabbedMethod = null;
                }
            }
            if (mouseHandlerField == null || grabbedMethod == null) return mc.player != null && ReloadRing.screenNow(mc) == null;
            return Boolean.TRUE.equals(grabbedMethod.invoke(mouseHandlerField.get(mc)));
        } catch (ReflectiveOperationException | RuntimeException e) {
            Minecraft mc = Minecraft.getInstance();
            return mc.player != null && ReloadRing.screenNow(mc) == null;
        }
    }

    public static String categoryText(KeyMapping k) {
        Object c = Refl.call(k, "getCategory");
        if (c == Refl.FAIL || c == null) return "";
        String text = String.valueOf(c).toLowerCase(Locale.ROOT);
        Object label = Refl.call(c, "label");
        if (label instanceof Component comp) text += " " + comp.getString().toLowerCase(Locale.ROOT);
        return text;
    }

    public static String categoryLabel(KeyMapping km) {
        Object c = Refl.call(km, "getCategory");
        if (c == Refl.FAIL || c == null) return null;
        Object label = Refl.call(c, "label");
        if (label instanceof Component comp) return comp.getString();
        return String.valueOf(c);
    }

    public static void clearTooltip(AbstractWidget widget) {
        Refl.call(widget, "setTooltip", (Object) null);
    }

    public static void reloadResources(Minecraft mc) {
        Refl.call(mc, "reloadResourcePacks");
    }

    public static void rebuildRenderer(Minecraft mc) {
        try {
            Object lr = Minecraft.class.getField("levelRenderer").get(mc);
            if (lr != null) Refl.call(lr, "allChanged");
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }
}
