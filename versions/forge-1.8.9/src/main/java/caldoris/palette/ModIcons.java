package caldoris.palette;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.ModContainer;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class ModIcons {
    private ModIcons() {
    }

    private static final Map<String, ResourceLocation> CACHE = new HashMap<String, ResourceLocation>();
    private static final ResourceLocation NONE = new ResourceLocation("palette", "none");

    private static ResourceLocation load(ModEntry mod) {
        ResourceLocation cached = CACHE.get(mod.id);
        if (cached != null) return cached;
        ResourceLocation result = NONE;
        try {
            String logo = mod.container.getMetadata() == null ? null : mod.container.getMetadata().logoFile;
            if (logo != null && !logo.isEmpty()) {
                BufferedImage image = read(mod.container, logo);
                if (image != null) {
                    DynamicTexture texture = new DynamicTexture(image);
                    result = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("palette_" + mod.id.toLowerCase(Locale.ROOT), texture);
                }
            }
        } catch (Exception ignored) {
        }
        CACHE.put(mod.id, result);
        return result;
    }

    private static BufferedImage read(ModContainer c, String path) throws Exception {
        String clean = path.startsWith("/") ? path.substring(1) : path;
        File src = c.getSource();
        if (src == null) return null;
        if (src.isDirectory()) {
            File f = new File(src, clean);
            return f.isFile() ? ImageIO.read(f) : null;
        }
        ZipFile zip = new ZipFile(src);
        try {
            ZipEntry entry = zip.getEntry(clean);
            if (entry == null) return null;
            InputStream in = zip.getInputStream(entry);
            try {
                return ImageIO.read(in);
            } finally {
                in.close();
            }
        } finally {
            zip.close();
        }
    }

    public static void drawTile(Minecraft mc, FontRenderer font, ModEntry mod, int x, int y, int size) {
        int b = size >= 36 ? 2 : 1;
        int pad = Math.max(1, size / 9);
        ResourceLocation loc = load(mod);
        if (loc != NONE) {
            Gfx.slot(x, y, size, 0xFF8B8B8B);
            int is = size - 2 * (b + pad);
            mc.getTextureManager().bindTexture(loc);
            GlStateManager.enableBlend();
            GlStateManager.color(1f, 1f, 1f, 1f);
            Gui.drawModalRectWithCustomSizedTexture(x + b + pad, y + b + pad, 0f, 0f, is, is, is, is);
            return;
        }
        int hue = Math.abs(mod.id.hashCode()) % 360;
        int rgb = Color.HSBtoRGB(hue / 360f, 0.35f, 0.62f) | 0xFF000000;
        Gfx.slot(x, y, size, 0xFF8B8B8B);
        Gui.drawRect(x + b, y + b, x + size - b, y + size - b, rgb);
        String letter = firstLetter(mod.name, mod.id);
        float scale = size / 22f;
        float width = font.getStringWidth(letter) * scale;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + (size - width) / 2f, y + (size - 8 * scale) / 2f + scale, 0f);
        GlStateManager.scale(scale, scale, 1f);
        font.drawStringWithShadow(letter, 0, 0, 0xFFFFFFFF);
        GlStateManager.popMatrix();
    }

    private static String firstLetter(String name, String id) {
        String n = name == null ? "" : name.trim();
        for (int i = 0; i < n.length(); i++) {
            if (Character.isLetterOrDigit(n.charAt(i))) return String.valueOf(n.charAt(i)).toUpperCase(Locale.ROOT);
        }
        return id.isEmpty() ? "?" : id.substring(0, 1).toUpperCase(Locale.ROOT);
    }
}
