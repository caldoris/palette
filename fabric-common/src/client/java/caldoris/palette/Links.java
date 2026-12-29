package caldoris.palette;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.file.Path;

public final class Links {
    private Links() {
    }

    public static void open(Screen parent, String url) {
        if (url == null || url.isBlank()) return;
        try {
            Class<?> c = Class.forName("net.minecraft.client.gui.screens.ConfirmLinkScreen");
            for (Method m : c.getMethods()) {
                if (!m.getName().equals("confirmLinkNow") || !Modifier.isStatic(m.getModifiers())) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length < 2 || p.length > 3 || !p[0].isAssignableFrom(Screen.class)) continue;
                Object link = p[1] == String.class ? url : p[1] == URI.class ? URI.create(url) : null;
                if (link == null) continue;
                if (p.length == 2) {
                    m.invoke(null, parent, link);
                    return;
                }
                if (p[2] == boolean.class) {
                    m.invoke(null, parent, link, true);
                    return;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
        try {
            Minecraft.getInstance().keyboardHandler.setClipboard(url);
        } catch (RuntimeException ignored) {
        }
    }

    public static void openFolder(Path dir) {
        try {
            java.nio.file.Files.createDirectories(dir);
        } catch (java.io.IOException ignored) {
        }
        try {
            Class<?> util = Class.forName("net.minecraft.Util");
            Object platform = util.getMethod("getPlatform").invoke(null);
            Object r = Refl.call(platform, "openPath", dir);
            if (r == Refl.FAIL) r = Refl.call(platform, "openFile", dir.toFile());
            if (r != Refl.FAIL) return;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            String path = dir.toAbsolutePath().toString();
            ProcessBuilder pb = os.contains("win") ? new ProcessBuilder("explorer.exe", path)
                    : os.contains("mac") ? new ProcessBuilder("open", path) : new ProcessBuilder("xdg-open", path);
            pb.start();
        } catch (java.io.IOException ignored) {
        }
    }
}
