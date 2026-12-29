package caldoris.palette;

import caldoris.palette.core.Text;
import caldoris.palette.core.ModInfo;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.ModMetadata;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ModEntry implements ModInfo {
    public final String id;
    public final String name;
    public final String version;
    public final String description;
    public final String authors;
    public final String url;
    public final String issues;
    public final ModContainer container;
    public final File jar;
    public final boolean hasSettings;

    private ModEntry(ModContainer c) {
        ModMetadata md = c.getMetadata();
        this.container = c;
        this.id = c.getModId();
        this.name = c.getName();
        this.version = c.getVersion();
        this.description = md == null || md.description == null ? "" : md.description;
        this.authors = md == null || md.authorList == null ? "" : Text.authors(md.authorList);
        String link = md == null || md.url == null ? "" : md.url.trim();
        this.url = link.isEmpty() ? null : link;
        this.issues = link.contains("github.com") ? (link.endsWith("/") ? link + "issues" : link + "/issues") : null;
        File src = c.getSource();
        this.jar = src != null && src.isFile() && src.getName().toLowerCase(Locale.ROOT).endsWith(".jar") ? src : null;
        this.hasSettings = factoryClass(c) != null;
    }

    private static Class<? extends GuiScreen> factoryClass(ModContainer c) {
        try {
            IModGuiFactory f = FMLClientHandler.instance().getGuiFactoryFor(c);
            return f == null ? null : f.mainConfigGuiClass();
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String version() {
        return version;
    }

    @Override
    public Path jar() {
        return jar == null ? null : jar.toPath();
    }

    @Override
    public String contact(String key) {
        if ("issues".equals(key)) return issues;
        if ("homepage".equals(key) || "sources".equals(key)) return url;
        return null;
    }

    public GuiScreen settingsScreen(GuiScreen parent) {
        Class<? extends GuiScreen> cls = factoryClass(container);
        if (cls == null) return null;
        try {
            return cls.getConstructor(GuiScreen.class).newInstance(parent);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    public static List<ModEntry> all() {
        List<ModEntry> out = new ArrayList<ModEntry>();
        for (ModContainer c : Loader.instance().getModList()) {
            if ("mcp".equals(c.getModId())) continue;
            out.add(new ModEntry(c));
        }
        Collections.sort(out, new Comparator<ModEntry>() {
            @Override
            public int compare(ModEntry a, ModEntry b) {
                return a.name.toLowerCase(Locale.ROOT).compareTo(b.name.toLowerCase(Locale.ROOT));
            }
        });
        return out;
    }
}
