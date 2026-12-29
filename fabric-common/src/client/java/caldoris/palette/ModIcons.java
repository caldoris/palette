package caldoris.palette;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

public final class ModIcons {
    private ModIcons() {
    }

    private record Icon(Object id, int w, int h) {
    }

    private static final Map<String, Icon> CACHE = new HashMap<>();
    private static final Icon NONE = new Icon(null, 0, 0);

    public static void drawTile(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, String modId, String name, int x, int y, int size) {
        int b = size >= 36 ? 2 : 1;
        int pad = Math.max(1, size / 9);
        Icon icon = CACHE.computeIfAbsent(modId, ModIcons::load);
        if (icon != NONE && icon.id() != null) {
            Gfx.slot(g, x, y, size, 0xFF8B8B8B);
            int is = size - 2 * (b + pad);
            try {
                Object pipeline = pipeline();
                if (pipeline != null && Refl.call(g, "blit", pipeline, icon.id(), x + b + pad, y + b + pad, 0f, 0f, is, is, is, is) != Refl.FAIL) return;
                CACHE.put(modId, NONE);
            } catch (RuntimeException e) {
                CACHE.put(modId, NONE);
            }
        }
        int hue = Math.abs(modId.hashCode()) % 360;
        int rgb = java.awt.Color.HSBtoRGB(hue / 360f, 0.35f, 0.62f) | 0xFF000000;
        Gfx.slot(g, x, y, size, 0xFF8B8B8B);
        g.fill(x + b, y + b, x + size - b, y + size - b, rgb);
        String letter = firstLetter(name, modId);
        float scale = size / 22f;
        float width = font.width(letter) * scale;
        float lx = x + (size - width) / 2f;
        float ly = y + (size - 8 * scale) / 2f + scale;
        Object pose = Refl.call(g, "pose");
        boolean scaled = pose != null && pose != Refl.FAIL && Math.abs(scale - 1f) > 0.01f
                && Refl.call(pose, "pushMatrix") != Refl.FAIL;
        if (scaled) {
            Refl.call(pose, "translate", lx, ly);
            Refl.call(pose, "scale", scale, scale);
            g.text(font, letter, 0, 0, 0xFFFFFFFF, true);
            Refl.call(pose, "popMatrix");
        } else {
            g.text(font, letter, x + (size - font.width(letter)) / 2, y + (size - 8) / 2 + 1, 0xFFFFFFFF, true);
        }
    }

    private static String firstLetter(String name, String modId) {
        String n = name == null ? "" : name.trim();
        for (int i = 0; i < n.length(); i++) {
            if (Character.isLetterOrDigit(n.charAt(i))) return String.valueOf(n.charAt(i)).toUpperCase();
        }
        return modId.isEmpty() ? "?" : modId.substring(0, 1).toUpperCase();
    }

    private static Icon load(String modId) {
        try {
            ModContainer mod = FabricLoader.getInstance().getModContainer(modId).orElse(null);
            if (mod == null) return NONE;
            Optional<String> pathName = mod.getMetadata().getIconPath(64);
            if (pathName.isEmpty()) return NONE;
            Optional<Path> path = mod.findPath(pathName.get());
            if (path.isEmpty()) return NONE;

            try (InputStream in = Files.newInputStream(path.get())) {
                NativeImage image = NativeImage.read(in);
                Object id = makeId(PaletteClient.MOD_ID + ":icons/" + sanitize(modId));
                if (id == null) return NONE;
                if (!register(id, image)) return NONE;
                return new Icon(id, image.getWidth(), image.getHeight());
            }
        } catch (Throwable t) {
            return NONE;
        }
    }

    private static String sanitize(String s) {
        return s.toLowerCase().replaceAll("[^a-z0-9._-]", "_");
    }

    private static boolean register(Object id, NativeImage image) {
        Object textureManager = Minecraft.getInstance().getTextureManager();
        Supplier<String> name = () -> "Palette icon " + id;

        try {
            Class<?> resources = Class.forName("net.minecraft.client.renderer.texture.TextureResources");
            Class<?> provider = Class.forName("net.minecraft.client.renderer.texture.ExternalTextureProvider");
            Method from = null;
            for (Method m : resources.getMethods()) {
                if (m.getName().equals("from2dImage") && Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 2) from = m;
            }
            if (from != null) {
                Object res = from.invoke(null, name, image);
                Object prov = provider.getConstructors()[0].newInstance(res);
                for (Method m : textureManager.getClass().getMethods()) {
                    if (m.getName().equals("registerProvider") && m.getParameterCount() == 2) {
                        m.invoke(textureManager, id, prov);
                        return true;
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }

        try {
            Class<?> dyn = Class.forName("net.minecraft.client.renderer.texture.DynamicTexture");
            Object tex = null;
            for (Constructor<?> c : dyn.getConstructors()) {
                Class<?>[] p = c.getParameterTypes();
                if (p.length == 2 && p[0] == Supplier.class && p[1] == NativeImage.class) tex = c.newInstance(name, image);
                else if (p.length == 1 && p[0] == NativeImage.class && tex == null) tex = c.newInstance(image);
            }
            if (tex != null) {
                for (Method m : textureManager.getClass().getMethods()) {
                    if (m.getName().equals("register") && m.getParameterCount() == 2 && m.getParameterTypes()[0].isInstance(id)) {
                        m.invoke(textureManager, id, tex);
                        return true;
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
        return false;
    }

    private static Object cachedPipeline;
    private static boolean pipelineLooked;

    private static Object pipeline() {
        if (!pipelineLooked) {
            pipelineLooked = true;
            try {
                cachedPipeline = Class.forName("net.minecraft.client.renderer.RenderPipelines").getField("GUI_TEXTURED").get(null);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            }
        }
        return cachedPipeline;
    }

    private static Object makeId(String text) {
        for (String name : new String[]{"net.minecraft.resources.Identifier", "net.minecraft.resources.ResourceLocation"}) {
            try {
                return Class.forName(name).getMethod("tryParse", String.class).invoke(null, text);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            }
        }
        return null;
    }
}
