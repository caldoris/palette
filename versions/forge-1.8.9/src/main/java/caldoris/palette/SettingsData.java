package caldoris.palette;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiCustomizeSkin;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiOptionButton;
import net.minecraft.client.gui.GuiOptionSlider;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenOptionsSounds;
import net.minecraft.client.gui.GuiSnooper;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.gui.ScreenChatOptions;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.audio.SoundCategory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public final class SettingsData {
    private SettingsData() {
    }

    public enum Cat {
        VIDEO, AUDIO, CONTROLS, KEYBINDS, CHAT, GENERAL;

        public String langKey() {
            return "palette.cat." + name().toLowerCase(Locale.ROOT);
        }
    }

    public static final class Choice {
        public final String text;
        public final String desc;
        public final boolean selected;
        public final Runnable pick;

        Choice(String text, String desc, boolean selected, Runnable pick) {
            this.text = text;
            this.desc = desc;
            this.selected = selected;
            this.pick = pick;
        }
    }

    public static final class Entry {
        public Cat cat;
        public String group;
        public int groupIdx;
        public int prio;
        public String label;
        public String desc = "";
        public GuiButton btn;
        public GuiButton extra;
        public Runnable refresh;
        public Runnable onClick;
        public Supplier<List<Choice>> choices;
        public KeyBinding key;
        public boolean keyRow;
        public GuiButton plus;
        public int altIndex = -1;
        public String sortLabel = "";
    }

    private interface PageFactory {
        GuiScreen create(GuiScreen parent, Minecraft mc);
    }

    private static final class Drop {
        final String[] names;
        final IntSupplier current;

        Drop(String[] names, IntSupplier current) {
            this.names = names;
            this.current = current;
        }
    }

    private static final String[][] LAYOUT = {
            {"VIDEO", "display", "FRAMERATE_LIMIT", "ENABLE_VSYNC", "USE_FULLSCREEN", "GUI_SCALE", "GAMMA", "FBO_ENABLE"},
            {"VIDEO", "performance", "RENDER_DISTANCE", "USE_VBO", "MIPMAP_LEVELS"},
            {"VIDEO", "quality", "GRAPHICS", "RENDER_CLOUDS", "AMBIENT_OCCLUSION", "PARTICLES", "ENTITY_SHADOWS", "ANAGLYPH", "BLOCK_ALTERNATIVES"},
            {"VIDEO", "view", "FOV", "VIEW_BOBBING"},
            {"CONTROLS", "mouse", "SENSITIVITY", "INVERT_MOUSE", "TOUCHSCREEN"},
            {"CHAT", "appearance", "CHAT_COLOR", "CHAT_OPACITY", "CHAT_SCALE", "CHAT_WIDTH", "CHAT_HEIGHT_FOCUSED", "CHAT_HEIGHT_UNFOCUSED"},
            {"CHAT", "behaviour", "CHAT_VISIBILITY", "CHAT_LINKS", "CHAT_LINKS_PROMPT"},
            {"GENERAL", "other", "REDUCED_DEBUG_INFO", "FORCE_UNICODE_FONT", "SNOOPER_ENABLED"},
    };

    private static final Map<String, Integer> GROUP_ORDER = new HashMap<String, Integer>();
    private static final Map<String, PageFactory> PAGES = new HashMap<String, PageFactory>();
    private static final String[] PAGE_ORDER = {"video", "controls", "language", "resourcepack", "sounds", "skin", "chat", "snooper"};
    private static final String[] PAGE_KEYS = {"options.video", "options.controls", "options.language", "options.resourcepack",
            "options.sounds", "options.skinCustomisation", "options.chat.title", "options.snooper.view"};

    static {
        String[] order = {"display", "performance", "quality", "view", "mouse", "appearance", "behaviour", "other", "volume", "pages"};
        int[] idx = {0, 1, 2, 3, 0, 0, 1, 0, 0, 1};
        for (int i = 0; i < order.length; i++) GROUP_ORDER.put(order[i], idx[i]);

        PAGES.put("video", (parent, mc) -> new GuiVideoSettings(parent, mc.gameSettings));
        PAGES.put("controls", (parent, mc) -> new GuiControls(parent, mc.gameSettings));
        PAGES.put("language", (parent, mc) -> new GuiLanguage(parent, mc.gameSettings, mc.getLanguageManager()));
        PAGES.put("resourcepack", (parent, mc) -> new GuiScreenResourcePacks(parent));
        PAGES.put("sounds", (parent, mc) -> new GuiScreenOptionsSounds(parent, mc.gameSettings));
        PAGES.put("skin", (parent, mc) -> new GuiCustomizeSkin(parent));
        PAGES.put("chat", (parent, mc) -> new ScreenChatOptions(parent, mc.gameSettings));
        PAGES.put("snooper", (parent, mc) -> new GuiSnooper(parent, mc.gameSettings));
    }

    public static String particleGroupKey() {
        return Cat.VIDEO.name() + "/" + Lang.get("palette.group.particletypes");
    }

    private static int nextId = 2000;

    private static int id() {
        return nextId++;
    }

    public static void openPage(String page, Minecraft mc, GuiScreen parent) {
        PageFactory f = PAGES.get(page);
        if (f != null) mc.displayGuiScreen(f.create(parent, mc));
    }

    public static void openClassic(Minecraft mc, GuiScreen parent) {
        PaletteMod.bypass = true;
        mc.displayGuiScreen(new GuiOptions(parent, mc.gameSettings));
    }

    private static Map<String, Drop> drops(final GameSettings gs) {
        Map<String, Drop> map = new HashMap<String, Drop>();
        map.put("GRAPHICS", new Drop(new String[]{"Fast", "Fancy"}, () -> gs.fancyGraphics ? 1 : 0));
        map.put("RENDER_CLOUDS", new Drop(new String[]{"Off", "Fast", "Fancy"}, () -> gs.clouds));
        map.put("AMBIENT_OCCLUSION", new Drop(new String[]{"Off", "Minimum", "Maximum"}, () -> gs.ambientOcclusion));
        map.put("PARTICLES", new Drop(new String[]{"All", "Decreased", "Minimal"}, () -> gs.particleSetting));
        map.put("GUI_SCALE", new Drop(new String[]{"Auto", "Small", "Normal", "Large"}, () -> gs.guiScale));
        map.put("CHAT_VISIBILITY", new Drop(new String[]{"Shown", "Commands Only", "Hidden"}, () -> gs.chatVisibility.getChatVisibility()));
        return map;
    }

    public static List<Entry> build(final Minecraft mc, final int colWidth, final SettingsScreen host) {
        final GameSettings gs = mc.gameSettings;
        List<Entry> out = new ArrayList<Entry>();
        Map<String, Drop> drops = drops(gs);

        for (String[] row : LAYOUT) {
            Cat cat = Cat.valueOf(row[0]);
            String group = row[1];
            for (int i = 2; i < row.length; i++) {
                GameSettings.Options option;
                try {
                    option = GameSettings.Options.valueOf(row[i]);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                Entry e = optionEntry(mc, gs, option, drops.get(row[i]), colWidth, host);
                e.cat = cat;
                e.group = Lang.get("palette.group." + group);
                e.groupIdx = GROUP_ORDER.get(group);
                out.add(e);
            }
        }

        Set<String> known = new HashSet<String>();
        for (String[] row : LAYOUT) {
            for (int i = 2; i < row.length; i++) known.add(row[i]);
        }
        for (GameSettings.Options extra : GameSettings.Options.values()) {
            String n = extra.name();
            if (known.contains(n) || n.startsWith("STREAM_") || n.equals("SATURATION")) continue;
            Entry e = optionEntry(mc, gs, extra, drops.get(n), colWidth, host);
            e.cat = Cat.VIDEO;
            e.group = Lang.get("palette.group.other");
            e.groupIdx = 4;
            out.add(e);
        }

        final GuiButton enableAll = new GuiButton(id(), 0, 0, colWidth, 20, Lang.get("palette.particle.enableall"));
        final GuiButton disableAll = new GuiButton(id(), 0, 0, colWidth, 20, Lang.get("palette.particle.disableall"));
        Entry enableEntry = new Entry();
        enableEntry.cat = Cat.VIDEO;
        enableEntry.group = Lang.get("palette.group.particletypes");
        enableEntry.groupIdx = 50;
        enableEntry.prio = -2;
        enableEntry.label = Lang.get("palette.particle.enableall");
        enableEntry.desc = Lang.get("palette.particle.bulk.desc");
        enableEntry.btn = enableAll;
        enableEntry.onClick = () -> Particles.setAllDisabled(false);
        out.add(enableEntry);
        Entry disableEntry = new Entry();
        disableEntry.cat = Cat.VIDEO;
        disableEntry.group = Lang.get("palette.group.particletypes");
        disableEntry.groupIdx = 50;
        disableEntry.prio = -1;
        disableEntry.label = Lang.get("palette.particle.disableall");
        disableEntry.desc = Lang.get("palette.particle.bulk.desc");
        disableEntry.btn = disableAll;
        disableEntry.onClick = () -> Particles.setAllDisabled(true);
        out.add(disableEntry);

        for (final String particle : Particles.names()) {
            final String particleLabel = Particles.label(particle);
            final GuiButton pb = new GuiButton(id(), 0, 0, colWidth, 20, "");
            Entry e = new Entry();
            e.cat = Cat.VIDEO;
            e.group = Lang.get("palette.group.particletypes");
            e.groupIdx = 50;
            e.label = particleLabel;
            e.desc = Lang.get("palette.particle.desc", particleLabel);
            e.btn = pb;
            e.onClick = () -> Particles.setDisabled(particle, !Particles.isDisabled(particle));
            e.refresh = () -> pb.displayString = Gfx.ellipsize(mc.fontRendererObj, particleLabel + ": "
                    + I18n.format(Particles.isDisabled(particle) ? "options.off" : "options.on"), Math.max(40, pb.width - 8));
            e.refresh.run();
            out.add(e);
        }

        for (final SoundCategory category : SoundCategory.values()) {
            final String name = category.getCategoryName();
            String label = I18n.format("soundCategory." + name);
            Entry e = new Entry();
            e.cat = Cat.AUDIO;
            e.group = Lang.get("palette.group.volume");
            e.groupIdx = GROUP_ORDER.get("volume");
            e.prio = category == SoundCategory.MASTER ? 0 : 1;
            e.label = label;
            e.desc = Lang.opt("palette.desc.sound." + name);
            e.btn = new FloatSlider(id(), colWidth, label, () -> gs.getSoundLevel(category), v -> gs.setSoundLevel(category, v));
            out.add(e);
        }

        final GuiButton perfButton = new GuiButton(id(), 0, 0, colWidth, 20, "");
        final Entry perf = new Entry();
        perf.cat = Cat.VIDEO;
        perf.group = Lang.get("palette.group.performance");
        perf.groupIdx = GROUP_ORDER.get("performance");
        perf.sortLabel = " ";
        perf.label = Lang.get("palette.perfpreset");
        perf.desc = Lang.get("palette.perfpreset.desc");
        perf.btn = perfButton;
        perf.refresh = () -> perfButton.displayString = Gfx.ellipsize(mc.fontRendererObj, perf.label + ": " + Lang.get("palette.perfpreset." + PerfData.current()), Math.max(40, perfButton.width - 36));
        perf.refresh.run();
        perf.choices = () -> {
            List<Choice> list = new ArrayList<Choice>();
            String now = PerfData.current();
            for (final String name : caldoris.palette.core.PerfPresets.NAMES) {
                list.add(new Choice(Lang.get("palette.perfpreset." + name), Lang.get("palette.perfpreset." + name + ".desc"), name.equals(now), () -> {
                    PerfData.apply(name);
                    host.rebuild();
                }));
            }
            return list;
        };
        out.add(perf);

        final GuiButton deviceButton = new GuiButton(id(), 0, 0, colWidth, 20, "");
        final Entry device = new Entry();
        device.cat = Cat.AUDIO;
        device.group = Lang.get("palette.group.output");
        device.groupIdx = 1;
        device.label = Lang.get("palette.audio.device");
        device.desc = Lang.get("palette.audio.device.desc");
        device.btn = deviceButton;
        device.refresh = () -> deviceButton.displayString = Gfx.ellipsize(mc.fontRendererObj, device.label + ": " + AudioDevices.label(AudioDevices.chosenName()), Math.max(40, deviceButton.width - 36));
        device.refresh.run();
        device.choices = () -> {
            List<Choice> list = new ArrayList<Choice>();
            String current = AudioDevices.chosenName();
            list.add(new Choice(Lang.get("palette.audio.default"), Lang.get("palette.audio.default.desc"), current.isEmpty(), () -> AudioDevices.select("")));
            for (final String name : AudioDevices.list()) {
                list.add(new Choice(AudioDevices.label(name), Lang.get("palette.audio.pick", AudioDevices.label(name)), name.equals(current), () -> AudioDevices.select(name)));
            }
            return list;
        };
        out.add(device);

        for (int i = 0; i < PAGE_ORDER.length; i++) {
            final String page = PAGE_ORDER[i];
            String label = I18n.format(PAGE_KEYS[i]).replace("...", "");
            Entry e = new Entry();
            e.cat = Cat.GENERAL;
            e.group = Lang.get("palette.group.pages");
            e.groupIdx = GROUP_ORDER.get("pages");
            e.prio = i;
            e.label = label;
            e.desc = Lang.opt("palette.desc.page." + page);
            e.btn = new GuiButton(id(), 0, 0, colWidth, 20, label + "...");
            e.onClick = () -> openPage(page, mc, host);
            out.add(e);
        }
        Entry classic = new Entry();
        classic.cat = Cat.GENERAL;
        classic.group = Lang.get("palette.group.pages");
        classic.groupIdx = GROUP_ORDER.get("pages");
        classic.prio = 100;
        classic.label = Lang.get("palette.link.classic");
        classic.desc = Lang.get("palette.link.classic.desc");
        classic.btn = new GuiButton(id(), 0, 0, colWidth, 20, classic.label + "...");
        classic.onClick = () -> openClassic(mc, host);
        out.add(classic);

        Map<String, Integer> catOrder = new HashMap<String, Integer>();
        for (final KeyBinding kb : gs.keyBindings) {
            String group = I18n.format(kb.getKeyCategory());
            Integer gi = catOrder.get(group);
            if (gi == null) {
                gi = catOrder.size();
                catOrder.put(group, gi);
            }
            final GuiButton keyBtn = new GuiButton(id(), 0, 0, 100, 20, "");
            final GuiButton reset = new GuiButton(id(), 0, 0, 50, 20, Lang.get("palette.reset"));
            Entry e = new Entry();
            e.cat = Cat.KEYBINDS;
            e.group = group;
            e.groupIdx = gi;
            e.label = I18n.format(kb.getKeyDescription());
            e.btn = keyBtn;
            e.extra = reset;
            e.key = kb;
            e.keyRow = true;
            e.onClick = () -> host.beginCapture(kb);
            e.refresh = () -> {
                String name = host.isCapturing(kb) ? "> " + host.captureText() + " <"
                        : kb.getKeyCode() == 0 ? Lang.get("palette.keybind.unbound") : BindManager.describe(kb);
                name = Gfx.ellipsize(mc.fontRendererObj, name, Math.max(20, keyBtn.width - 8));
                keyBtn.displayString = BindManager.sharing(kb).isEmpty() || host.isCapturing(kb) ? name : "\u00a7c" + name;
                reset.enabled = kb.getKeyCode() != kb.getKeyCodeDefault() || !BindManager.extras(kb).isEmpty() || !BindManager.alts(kb).isEmpty();
            };
            e.refresh.run();
            e.sortLabel = e.label.toLowerCase(Locale.ROOT);
            e.plus = new GuiButton(id(), 0, 0, 20, 20, "+");
            out.add(e);
            final List<List<Integer>> alts = BindManager.alts(kb);
            int altShown = host.pendingAlt() == kb ? alts.size() + 1 : alts.size();
            for (int ai = 0; ai < altShown; ai++) {
                final int idx = ai;
                final GuiButton altKey = new GuiButton(id(), 0, 0, 100, 20, "");
                final GuiButton altRemove = new GuiButton(id(), 0, 0, 50, 20, Lang.get("palette.alt.remove"));
                Entry a = new Entry();
                a.cat = Cat.KEYBINDS;
                a.group = group;
                a.groupIdx = gi;
                a.label = Lang.get("palette.alt.label", e.label, ai + 1);
                a.sortLabel = e.sortLabel;
                a.altIndex = ai;
                a.btn = altKey;
                a.extra = altRemove;
                a.key = kb;
                a.keyRow = true;
                a.onClick = () -> host.beginCaptureAlt(kb, idx);
                a.refresh = () -> {
                    String text;
                    if (host.isCapturingAlt(kb, idx)) text = "> " + host.captureText() + " <";
                    else text = idx < alts.size() ? BindManager.describeAlt(alts.get(idx)) : Lang.get("palette.keybind.unbound");
                    String shown = Gfx.ellipsize(mc.fontRendererObj, text, Math.max(20, altKey.width - 8));
                    if (!host.isCapturingAlt(kb, idx) && idx < alts.size() && !BindManager.sharingAlt(kb, idx).isEmpty()) shown = "\u00a7c" + shown;
                    altKey.displayString = shown;
                    altRemove.enabled = idx < alts.size();
                };
                a.refresh.run();
                out.add(a);
            }
        }

        Collections.sort(out, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                int c = Integer.compare(a.cat.ordinal(), b.cat.ordinal());
                if (c != 0) return c;
                c = Integer.compare(a.groupIdx, b.groupIdx);
                if (c != 0) return c;
                c = Integer.compare(a.prio, b.prio);
                if (c != 0) return c;
                c = (a.sortLabel.isEmpty() ? a.label.toLowerCase(Locale.ROOT) : a.sortLabel).compareTo(b.sortLabel.isEmpty() ? b.label.toLowerCase(Locale.ROOT) : b.sortLabel);
                if (c != 0) return c;
                return Integer.compare(a.altIndex, b.altIndex);
            }
        });
        return out;
    }

    private static Entry optionEntry(final Minecraft mc, final GameSettings gs, final GameSettings.Options option, final Drop drop, int colWidth,
            final SettingsScreen host) {
        final Entry e = new Entry();
        final String label = I18n.format(option.getEnumString());
        e.label = label;
        e.desc = Lang.opt("palette.desc." + option.name().toLowerCase(Locale.ROOT));

        if (drop != null) {
            final GuiButton b = new GuiButton(id(), 0, 0, colWidth, 20, "");
            e.btn = b;
            e.refresh = () -> b.displayString = Gfx.ellipsize(mc.fontRendererObj, label + ": " + drop.names[drop.current.getAsInt()], Math.max(40, b.width - 36));
            e.refresh.run();
            e.choices = () -> {
                List<Choice> list = new ArrayList<Choice>();
                int current = drop.current.getAsInt();
                for (int k = 0; k < drop.names.length; k++) {
                    final int index = k;
                    String key = "palette.opt." + option.name().toLowerCase(Locale.ROOT) + "." + k;
                    String desc = Lang.opt(key);
                    if (desc.isEmpty()) desc = Lang.get("palette.choicefallback", label, drop.names[k]);
                    list.add(new Choice(drop.names[k], desc, k == current, () -> {
                        int n = drop.names.length;
                        int clicks = (index - drop.current.getAsInt() + n) % n;
                        for (int c = 0; c < clicks; c++) gs.setOptionValue(option, 1);
                    }));
                }
                return list;
            };
            return e;
        }

        if (option.getEnumFloat()) {
            GuiOptionSlider slider = new GuiOptionSlider(id(), 0, 0, option);
            slider.width = colWidth;
            e.btn = slider;
            return e;
        }

        final GuiOptionButton button = new GuiOptionButton(id(), 0, 0, option, gs.getKeyBinding(option));
        button.width = colWidth;
        e.btn = button;
        e.onClick = () -> {
            gs.setOptionValue(option, 1);
            button.displayString = gs.getKeyBinding(option);
        };
        e.refresh = () -> button.displayString = gs.getKeyBinding(option);
        return e;
    }

    public interface FloatGetter {
        float get();
    }

    public interface FloatSetter {
        void set(float value);
    }

    public static final class FloatSlider extends GuiButton {
        private final String label;
        private final FloatGetter getter;
        private final FloatSetter setter;
        private float value;
        private boolean dragging;

        FloatSlider(int id, int width, String label, FloatGetter getter, FloatSetter setter) {
            super(id, 0, 0, width, 20, "");
            this.label = label;
            this.getter = getter;
            this.setter = setter;
            this.value = getter.get();
            this.displayString = text();
        }

        private String text() {
            int percent = (int) (value * 100f);
            return label + ": " + (percent == 0 && label.length() > 0 ? I18n.format("options.off") : percent + "%");
        }

        @Override
        protected int getHoverState(boolean mouseOver) {
            return 0;
        }

        @Override
        protected void mouseDragged(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            if (dragging) {
                value = Math.max(0f, Math.min(1f, (float) (mouseX - (xPosition + 4)) / (float) (width - 8)));
                setter.set(value);
                displayString = text();
            }
            mc.getTextureManager().bindTexture(buttonTextures);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            drawTexturedModalRect(xPosition + (int) (value * (float) (width - 8)), yPosition, 0, 66, 4, 20);
            drawTexturedModalRect(xPosition + (int) (value * (float) (width - 8)) + 4, yPosition, 196, 66, 4, 20);
        }

        @Override
        public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
            if (!super.mousePressed(mc, mouseX, mouseY)) return false;
            value = Math.max(0f, Math.min(1f, (float) (mouseX - (xPosition + 4)) / (float) (width - 8)));
            setter.set(value);
            displayString = text();
            dragging = true;
            return true;
        }

        @Override
        public void mouseReleased(int mouseX, int mouseY) {
            dragging = false;
        }
    }
}
