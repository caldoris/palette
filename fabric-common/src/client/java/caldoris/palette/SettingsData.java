package caldoris.palette;

import caldoris.palette.core.PaletteConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class SettingsData {
    private SettingsData() {
    }

    public enum Cat {
        VIDEO, AUDIO, CONTROLS, KEYBINDS, CHAT, ACCESSIBILITY, GENERAL, MODS;

        public String langKey() {
            return "palette.cat." + name().toLowerCase(Locale.ROOT);
        }
    }

    public static final class Setting {
        public final Cat cat;
        public final String groupLabel;
        public final int groupIdx;
        public final int prio;
        public final String key;
        public final String label;
        public final String desc;
        public final AbstractWidget widget;

        public final AbstractWidget extra;
        public final boolean keyRow;

        public final Runnable refresh;

        public final KeyMapping mapping;

        public boolean dropdown;

        public AbstractWidget plus;

        public int altIndex = -1;

        public String sortLabel = "";

        public String modPage;

        Setting(Cat cat, String groupLabel, int groupIdx, int prio, String key, String label, String desc, AbstractWidget widget,
                AbstractWidget extra, boolean keyRow, Runnable refresh, KeyMapping mapping) {
            this.cat = cat;
            this.groupLabel = groupLabel;
            this.groupIdx = groupIdx;
            this.prio = prio;
            this.key = key;
            this.label = label;
            this.desc = desc;
            this.widget = widget;
            this.extra = extra;
            this.keyRow = keyRow;
            this.refresh = refresh;
            this.mapping = mapping;
        }
    }

    private static final Map<Cat, String[][]> GROUPS = new LinkedHashMap<>();

    static {
        GROUPS.put(Cat.VIDEO, new String[][]{
                {"display", "fullscreen", "guiscale", "framerate", "vsync", "inactivity", "gamma"},
                {"performance", "renderdistance", "simulation", "entitydistance", "chunk"},
                {"quality", "graphics", "cloud", "particles", ".ao", "biomeblend", "mipmap", "anisotropy", "shadow", "leaves",
                        "transparency", "glint"},
                {"view", "fov", "bobbing", "attackindicator", "damagetilt", "autosave"},
                {"other"}});
        GROUPS.put(Cat.AUDIO, new String[][]{
                {"volume", "soundcategory"},
                {"output", "audiodevice", "directional", "subtitle", "sound"},
                {"other"}});
        GROUPS.put(Cat.CONTROLS, new String[][]{
                {"mouse", "sensitivity", "invertmouse", "mousewheel", "discrete", "rawmouse", "touchscreen"},
                {"movement", "autojump", "sneak", "sprint", "toggle"},
                {"other"}});
        GROUPS.put(Cat.CHAT, new String[][]{
                {"appearance", "opacity", "scale", "spacing", "width", "height", "color", "background"},
                {"behaviour"}});
        GROUPS.put(Cat.ACCESSIBILITY, new String[][]{
                {"narration", "narrator", "subtitle"},
                {"visual", "contrast", "text_background", "panorama", "blurriness", "lightning"},
                {"motion", "screeneffect", "foveffect", "darkness", "damagetilt", "bobbing"},
                {"other"}});
        GROUPS.put(Cat.GENERAL, new String[][]{{"other"}, {"pages"}});
    }

    private static final String[] PRIORITY = {
            "options.fov", "options.renderDistance", "options.simulationDistance", "options.framerateLimit",
            "options.vsync", "options.guiScale", "options.fullscreen", "options.graphics", "options.gamma",
            "soundCategory.master", "soundCategory.music", "options.sensitivity", "options.chat.visibility"};

    public static List<Setting> collect(Minecraft mc, SettingsScreen host, Screen vanilla, int colWidth) {
        List<Setting> out = new ArrayList<>();

        Set<String> seenKeys = new HashSet<>();
        for (OptionInstance<?> inst : allOptions(mc.options)) {
            Opt o = Opt.of(inst);
            if (o == null || o.label.isEmpty() || !seenKeys.add(o.key)) continue;
            Cat cat = categorise(o.key);
            int gi = groupIndex(cat, o.key);
            String groupLabel = Lang.get("palette.group." + groupId(cat, gi));
            String desc = Lang.settingDesc(o.key, o.label);

            AbstractWidget w;
            Runnable refresh = null;
            if (o.kind == Opt.Kind.DROPDOWN) {
                final Button[] holder = new Button[1];
                Button b = Button.builder(Component.literal(o.label + ": " + o.text(o.get())), btn -> host.openDropdown(() -> choicesFor(o), holder[0]))
                        .bounds(0, 0, colWidth, 20).build();
                holder[0] = b;
                final Opt oo = o;

                refresh = () -> b.setMessage(Component.literal(
                        Gfx.ellipsize(mc.font, oo.label + ": " + oo.text(oo.get()), Math.max(40, b.getWidth() - 36))));
                w = b;
            } else {
                w = o.createNative(mc.options, colWidth);
                if (w == null) continue;
            }
            Compat.clearTooltip(w);
            Setting st = new Setting(cat, groupLabel, gi, priority(o.key), o.key, o.label, desc, w, null, false, refresh, null);
            st.dropdown = o.kind == Opt.Kind.DROPDOWN;
            out.add(st);
        }

        String particleGroup = Lang.get("palette.group.particletypes");
        boolean sodiumExtra = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium-extra");
        if (!sodiumExtra) {
            List<String> allParticles = Particles.all();
            Button enableAll = Button.builder(Component.literal(Lang.get("palette.particle.enableall")), b -> PaletteConfig.setParticlesDisabled(allParticles, false))
                    .bounds(0, 0, colWidth, 20).build();
            Button disableAll = Button.builder(Component.literal(Lang.get("palette.particle.disableall")), b -> PaletteConfig.setParticlesDisabled(allParticles, true))
                    .bounds(0, 0, colWidth, 20).build();
            out.add(new Setting(Cat.VIDEO, particleGroup, 50, -2, "particle.enableall", Lang.get("palette.particle.enableall"),
                    Lang.get("palette.particle.bulk.desc"), enableAll, null, false, null, null));
            out.add(new Setting(Cat.VIDEO, particleGroup, 50, -1, "particle.disableall", Lang.get("palette.particle.disableall"),
                    Lang.get("palette.particle.bulk.desc"), disableAll, null, false, null, null));
        }
        for (String id : sodiumExtra ? List.<String>of() : Particles.all()) {
            String label = Particles.label(id);
            out.add(toggle(Cat.VIDEO, particleGroup, 50, "particle." + id, label, I18n.get("palette.particle.desc", label), colWidth, mc,
                    () -> !PaletteConfig.isParticleDisabled(id), v -> PaletteConfig.setParticleDisabled(id, !v)));
        }

        final Button[] perfHolder = new Button[1];
        final String perfLabel = Lang.get("palette.perfpreset");
        Runnable perfRefresh = () -> perfHolder[0].setMessage(Component.literal(Gfx.ellipsize(mc.font,
                perfLabel + ": " + Lang.get("palette.perfpreset." + PerfData.current(mc)), Math.max(40, perfHolder[0].getWidth() - 36))));
        perfHolder[0] = Button.builder(Component.empty(), btn -> host.openDropdown(() -> {
            List<SettingsScreen.Choice> choices = new ArrayList<>();
            String now = PerfData.current(mc);
            for (String name : caldoris.palette.core.PerfPresets.NAMES) {
                choices.add(new SettingsScreen.Choice(Lang.get("palette.perfpreset." + name), Lang.get("palette.perfpreset." + name + ".desc"), name.equals(now), () -> {
                    PerfData.apply(mc, name);
                    perfRefresh.run();
                    host.rebuild();
                }));
            }
            return choices;
        }, perfHolder[0])).bounds(0, 0, colWidth, 20).build();
        perfRefresh.run();
        Setting perf = new Setting(Cat.VIDEO, Lang.get("palette.group.performance"), 1, -1, "palette.perfpreset", perfLabel, Lang.get("palette.perfpreset.desc"), perfHolder[0], null, false, perfRefresh, null);
        perf.dropdown = true;
        perf.sortLabel = " ";
        out.add(perf);

        String paletteGroup = Lang.get("palette.group.palette");
        out.add(toggle(Cat.GENERAL, paletteGroup, 2, "palette.startupscreen", Lang.get("palette.setting.startupscreen"), Lang.get("palette.setting.startupscreen.desc"), colWidth, mc,
                () -> PaletteConfig.hideStartupScreen, v -> {
                    PaletteConfig.hideStartupScreen = v;
                    PaletteConfig.save();
                }));
        out.add(toggle(Cat.GENERAL, paletteGroup, 2, "palette.reloadscreen", Lang.get("palette.setting.reloadscreen"), Lang.get("palette.setting.reloadscreen.desc"), colWidth, mc,
                () -> PaletteConfig.hideReloadScreen, v -> {
                    PaletteConfig.hideReloadScreen = v;
                    PaletteConfig.save();
                }));

        Map<String, Integer> bridgeGroups = new LinkedHashMap<>();
        for (SodiumBridge.Captured c : SodiumBridge.options(colWidth, host)) {
            Cat cat = bridgeCategory(c.pageName);
            String pageLabel = c.groupName.isEmpty() ? c.pageName : c.pageName + ": " + c.groupName;
            String groupLabel = cat == Cat.MODS ? pageLabel : pageLabel + " (" + c.modName + ")";
            int gi = 40 + bridgeGroups.computeIfAbsent(c.modId + "/" + cat + "/" + groupLabel, k -> bridgeGroups.size());
            Setting st = new Setting(cat, groupLabel, gi, 0, c.id, c.label, c.tooltip, c.widget, null, false, c.refresh, null);
            st.dropdown = c.dropdown;
            if (cat == Cat.MODS) st.modPage = c.modName;
            out.add(st);
        }

        int pagesIdx = 1;
        String pagesLabel = Lang.get("palette.group.pages");
        if (vanilla != null) {
            String done = I18n.get("gui.done");
            for (Object child : vanilla.children()) {
                if (!(child instanceof AbstractWidget aw) || !(aw instanceof Button || aw instanceof CycleButton<?>)) continue;
                String text = aw.getMessage().getString();
                if (text.isEmpty() || text.equals(done)) continue;
                out.add(new Setting(Cat.GENERAL, pagesLabel, pagesIdx, 1, "page." + text, text, "", aw, null, false, null, null));
            }
            Button classic = Button.builder(Component.translatable("palette.link.classic"), btn -> {
                PaletteClient.bypass = true;
                ScreenOpener.open(mc, vanilla);
            }).bounds(0, 0, colWidth, 20).build();
            out.add(new Setting(Cat.GENERAL, pagesLabel, pagesIdx, 2, "page.classic", Lang.get("palette.link.classic"),
                    Lang.get("palette.link.classic.desc"), classic, null, false, null, null));
        }

        Map<String, Integer> catOrder = new LinkedHashMap<>();
        for (KeyMapping km : keyMappings(mc.options)) {
            String group = keyCategory(km);
            int gi = catOrder.computeIfAbsent(group, k -> catOrder.size());
            Button keyBtn = Button.builder(Component.empty(), b -> host.beginCapture(km)).bounds(0, 0, 100, 20).build();
            Button reset = Button.builder(Component.translatable("controls.reset"), b -> host.resetKey(km))
                    .bounds(0, 0, 50, 20).build();
            Runnable refresh = () -> {
                String name = host.isCapturing(km) ? host.captureText()
                        : km.isUnbound() ? I18n.get("key.keyboard.unknown") : BindManager.describe(km);
                name = Gfx.ellipsize(mc.font, name, Math.max(20, keyBtn.getWidth() - 8));
                if (host.isCapturing(km)) {
                    keyBtn.setMessage(Component.literal("> " + name + " <"));
                } else if (!BindManager.sharing(km).isEmpty()) {
                    keyBtn.setMessage(Component.literal(name).withStyle(ChatFormatting.RED));
                } else {
                    keyBtn.setMessage(Component.literal(name));
                }
                reset.active = !km.isDefault() || !BindManager.extras(km).isEmpty() || !BindManager.alts(km).isEmpty();
            };
            refresh.run();
            String actionName = I18n.get(km.getName());
            Setting mainRow = new Setting(Cat.KEYBINDS, group, gi, 0, km.getName(), actionName, "", keyBtn, reset, true, refresh, km);
            mainRow.sortLabel = actionName.toLowerCase(Locale.ROOT);
            mainRow.plus = Button.builder(Component.literal("+"), b -> host.beginCaptureAlt(km, BindManager.alts(km).size())).bounds(0, 0, 20, 20).build();
            out.add(mainRow);
            int altCount = BindManager.alts(km).size();
            int shownAlts = host.pendingAlt() == km ? altCount + 1 : altCount;
            for (int ai = 0; ai < shownAlts; ai++) {
                final int idx = ai;
                Button altKey = Button.builder(Component.empty(), b -> host.beginCaptureAlt(km, idx)).bounds(0, 0, 100, 20).build();
                Button altRemove = Button.builder(Component.translatable("palette.alt.remove"), b -> host.removeAlt(km, idx)).bounds(0, 0, 50, 20).build();
                Runnable altRefresh = () -> {
                    String text;
                    List<BindManager.Alt> current = BindManager.alts(km);
                    if (host.isCapturingAlt(km, idx)) text = "> " + host.captureText() + " <";
                    else text = idx < current.size() ? BindManager.describeAlt(current.get(idx)) : I18n.get("key.keyboard.unknown");
                    Component shown = Component.literal(Gfx.ellipsize(mc.font, text, Math.max(20, altKey.getWidth() - 8)));
                    if (!host.isCapturingAlt(km, idx) && idx < current.size() && !BindManager.sharingAlt(km, idx).isEmpty()) shown = ((net.minecraft.network.chat.MutableComponent) shown).withStyle(ChatFormatting.RED);
                    altKey.setMessage(shown);
                    altRemove.active = idx < current.size();
                };
                altRefresh.run();
                Setting altRow = new Setting(Cat.KEYBINDS, group, gi, 0, km.getName() + "#alt" + ai, I18n.get("palette.alt.label", actionName, ai + 1), "", altKey, altRemove, true, altRefresh, km);
                altRow.sortLabel = mainRow.sortLabel;
                altRow.altIndex = ai;
                out.add(altRow);
            }
        }

        out.sort(Comparator.<Setting>comparingInt(s -> s.cat.ordinal())
                .thenComparingInt(s -> s.groupIdx)
                .thenComparingInt(s -> s.prio)
                .thenComparing(s -> s.sortLabel.isEmpty() ? s.label.toLowerCase(Locale.ROOT) : s.sortLabel)
                .thenComparingInt(s -> s.altIndex));
        return out;
    }

    private static Cat bridgeCategory(String pageName) {
        String n = pageName.toLowerCase(Locale.ROOT);
        if (n.contains("sound") || n.contains("audio")) return Cat.AUDIO;
        if (n.contains("chat")) return Cat.CHAT;
        if (n.contains("access")) return Cat.ACCESSIBILITY;
        if (n.contains("control") || n.contains("input") || n.contains("mouse")) return Cat.CONTROLS;
        if (n.contains("video") || n.contains("graphic") || n.contains("quality") || n.contains("render") || n.contains("animation")
                || n.contains("particle") || n.contains("detail") || n.contains("performance") || n.contains("visual")
                || n.contains("sky") || n.contains("fog") || n.contains("cloud")) return Cat.VIDEO;
        return Cat.MODS;
    }

    public static List<String> modPages(List<Setting> all) {
        List<String> out = new ArrayList<>();
        for (Setting s : all) {
            if (s.cat == Cat.MODS && s.modPage != null && !out.contains(s.modPage)) out.add(s.modPage);
        }
        return out;
    }

    public static String particleGroupKey() {
        return Cat.VIDEO.name() + "/" + Lang.get("palette.group.particletypes");
    }

    private static Setting toggle(Cat cat, String groupLabel, int gi, String key, String label, String desc, int colWidth, Minecraft mc,
            BooleanSupplier get, Consumer<Boolean> set) {
        Button b = Button.builder(Component.empty(), btn -> set.accept(!get.getAsBoolean())).bounds(0, 0, colWidth, 20).build();
        Runnable refresh = () -> b.setMessage(Component.literal(Gfx.ellipsize(mc.font,
                label + ": " + (get.getAsBoolean() ? I18n.get("options.on") : I18n.get("options.off")), Math.max(40, b.getWidth() - 8))));
        refresh.run();
        return new Setting(cat, groupLabel, gi, 0, key, label, desc, b, null, false, refresh, null);
    }

    static List<SettingsScreen.Choice> choicesFor(Opt o) {
        List<SettingsScreen.Choice> out = new ArrayList<>();
        Object current = o.get();
        String settingDesc = Lang.settingDesc(o.key, o.label);
        for (Object v : o.currentValues()) {
            String ck = o.choiceKey(v);
            String text = o.text(v);
            String desc = Lang.choiceDesc(ck, o.label, text);
            if (desc.isEmpty()) {
                Lang.reportMissing("palette.opt." + ck + "   (or palette.opt.text." + Lang.slug(o.label) + "." + Lang.slug(text) + ")");
                desc = I18n.get("palette.choicefallback", o.label, text);
                if (!settingDesc.isEmpty()) desc = settingDesc + " " + desc;
            }
            final Object value = v;
            out.add(new SettingsScreen.Choice(text, desc, v.equals(current), () -> o.set(value)));
        }
        return out;
    }

    private static int priority(String key) {
        for (int i = 0; i < PRIORITY.length; i++) {
            if (key.equals(PRIORITY[i])) return i;
        }
        return 1000;
    }

    private static int groupIndex(Cat cat, String key) {
        String[][] groups = GROUPS.get(cat);
        if (groups == null) return 99;
        String k = key.toLowerCase(Locale.ROOT);
        for (int i = 0; i < groups.length; i++) {
            for (int j = 1; j < groups[i].length; j++) {
                if (k.contains(groups[i][j])) return i;
            }
        }
        for (int i = 0; i < groups.length; i++) {
            if (groups[i].length == 1 && !groups[i][0].equals("pages")) return i;
        }
        return groups.length - 1;
    }

    private static String groupId(Cat cat, int idx) {
        String[][] groups = GROUPS.get(cat);
        return groups == null || idx < 0 || idx >= groups.length ? "other" : groups[idx][0];
    }

    static Cat categorise(String key) {
        String k = key.toLowerCase(Locale.ROOT);
        if (k.startsWith("soundcategory") || k.contains("subtitle") || k.contains("directionalaudio") || k.contains("audiodevice")
                || k.contains("sound")) return Cat.AUDIO;
        if (k.contains("chat") || k.contains("autosuggest") || k.contains("hidematchednames") || k.contains("commandsuggest")) return Cat.CHAT;
        if (k.contains("accessibility") || k.contains("narrator") || k.contains("contrast") || k.contains("darkness")
                || k.contains("lightning") || k.contains("screeneffect") || k.contains("foveffect")
                || k.contains("damagetilt") || k.contains("panorama") || k.contains("blurriness")) return Cat.ACCESSIBILITY;
        if (k.contains("sensitivity") || k.contains("invertmouse") || k.contains("mousewheel") || k.contains("discrete")
                || k.contains("touchscreen") || k.contains("autojump") || k.contains("sneak") || k.contains("sprint")
                || k.contains("rawmouse") || k.contains("toggle") || k.contains("key.")) return Cat.CONTROLS;
        if (k.contains("fov") || k.contains("renderdistance") || k.contains("simulation") || k.contains("framerate")
                || k.contains("vsync") || k.contains("guiscale") || k.contains("fullscreen") || k.contains("graphics")
                || k.contains("cloud") || k.contains("particles") || k.contains(".ao") || k.contains("biomeblend")
                || k.contains("entity") || k.contains("gamma") || k.contains("bobbing") || k.contains("attackindicator")
                || k.contains("mipmap") || k.contains("anisotropy") || k.contains("glint") || k.contains("inactivity")
                || k.contains("leaves") || k.contains("transparency") || k.contains("chunk") || k.contains("shadow")) return Cat.VIDEO;
        return Cat.GENERAL;
    }

    public static List<KeyMapping> keyMappings(Options options) {
        Map<KeyMapping, Boolean> seen = new IdentityHashMap<>();
        List<KeyMapping> out = new ArrayList<>();

        List<KeyMapping[]> arrays = new ArrayList<>();
        for (Field f : Options.class.getDeclaredFields()) {
            if (f.getType() != KeyMapping[].class || Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                if (f.get(options) instanceof KeyMapping[] arr) arrays.add(arr);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        arrays.sort((a, b) -> Integer.compare(b.length, a.length));
        for (KeyMapping[] arr : arrays) {
            for (KeyMapping km : arr) {
                if (km != null && seen.put(km, Boolean.TRUE) == null) out.add(km);
            }
        }

        for (Field f : KeyMapping.class.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) || !Map.class.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                if (f.get(null) instanceof Map<?, ?> map) {
                    for (Object v : map.values()) {
                        if (v instanceof KeyMapping km && seen.put(km, Boolean.TRUE) == null) out.add(km);
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return out;
    }

    private static String keyCategory(KeyMapping km) {
        String label = Compat.categoryLabel(km);
        return label == null ? Lang.get("palette.group.other") : label;
    }

    static List<OptionInstance<?>> allOptions(Options options) {
        Map<OptionInstance<?>, Boolean> seen = new IdentityHashMap<>();
        List<OptionInstance<?>> out = new ArrayList<>();
        for (Field f : Options.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || !OptionInstance.class.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                add(out, seen, f.get(options));
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        for (Method m : Options.class.getMethods()) {
            if (Modifier.isStatic(m.getModifiers()) || !OptionInstance.class.isAssignableFrom(m.getReturnType())) continue;
            try {
                if (m.getParameterCount() == 0) {
                    add(out, seen, m.invoke(options));
                } else if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == SoundSource.class) {
                    for (SoundSource s : SoundSource.values()) add(out, seen, m.invoke(options, s));
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return out;
    }

    private static void add(List<OptionInstance<?>> out, Map<OptionInstance<?>, Boolean> seen, Object o) {
        if (o instanceof OptionInstance<?> oi && seen.put(oi, Boolean.TRUE) == null) out.add(oi);
    }
}
