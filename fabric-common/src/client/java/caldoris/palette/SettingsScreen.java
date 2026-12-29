package caldoris.palette;

import caldoris.palette.core.PaletteConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

public class SettingsScreen extends Screen {
    private static final int SIDEBAR = 170;
    private static final int PAD = 8;
    private static final int HEAD = 56;
    private static final int FOOT = 38;
    private static final int SB_W = 6;
    private static final int ROW_H = 28;
    private static final int HDR_H = 22;
    private static final int GAP = 8;
    private static final int DROP_MAX = 12;
    private static final int DROP_ROW = 16;
    private static final int SIDE_H = 24;

    private static SettingsData.Cat lastCat = SettingsData.Cat.VIDEO;
    private static final Set<String> COLLAPSED = new HashSet<>();

    public record Choice(String text, String desc, boolean selected, Runnable pick) {
    }

    private enum SideKind {CAT, MODPAGE, LINK, PRESETS, HUB}

    private record Side(SideKind kind, SettingsData.Cat cat, String label, String langKey, String mod) {
    }

    private enum KeyFilter {
        ALL("palette.filter.all"), SHARED("palette.filter.shared");

        final String lang;

        KeyFilter(String lang) {
            this.lang = lang;
        }
    }

    private record Item(List<SettingsData.Setting> settings, String header, String headerKey, boolean collapsed, int h) {
        static Item header(String text, String key, boolean collapsed) {
            return new Item(List.of(), text, key, collapsed, HDR_H);
        }

        static Item row(List<SettingsData.Setting> s) {
            return new Item(s, null, null, false, ROW_H);
        }
    }

    private final Screen parent;
    private final Screen vanilla;
    private List<SettingsData.Setting> all = new ArrayList<>();
    private final List<Item> items = new ArrayList<>();
    private final List<Side> side = new ArrayList<>();

    private static String lastMod = null;
    private SettingsData.Cat selected = lastMod != null ? SettingsData.Cat.MODS : lastCat;
    private String selectedMod = lastMod;
    private boolean draggingSide = false;
    private static final Set<String> AUTO_SEEN = new HashSet<>();
    private String query = "";
    private String keyQuery = "";
    private KeyFilter keyFilter = KeyFilter.ALL;
    private int scroll = 0;
    private int sideScroll = 0;
    private int visibleCount = 1;
    private boolean draggingScrollbar = false;
    private EditBox search;
    private EditBox keySearch;
    private Button filterBtn;

    private int listLeft;
    private int listRight;

    private static final int ALT_MAIN = -2;

    private KeyMapping capturing;
    private int captureAlt = ALT_MAIN;
    private KeyMapping pendingAlt;
    private boolean rebuildPending;
    private final List<BindManager.Chord> capOrder = new ArrayList<>();
    private final Set<BindManager.Chord> capDown = new HashSet<>();

    private List<Choice> dropChoices = List.of();
    private boolean dropOpen;
    private Supplier<List<Choice>> dropSource;
    private long dropRefreshed;
    private int dropScroll;
    private int dropX, dropY, dropW, dropH;
    private String hoverKey;
    private long hoverSince;
    private static boolean initialCollapseDone;

    private String ttTitle;
    private String ttBody;

    public SettingsScreen(Screen parent, Screen vanilla) {
        super(Component.translatable("options.title"));
        this.parent = parent;
        this.vanilla = vanilla;
    }

    public void rebuild() {
        rebuildPending = true;
    }

    public boolean isCapturing(KeyMapping m) {
        return capturing == m && captureAlt == ALT_MAIN;
    }

    public boolean isCapturingAlt(KeyMapping m, int index) {
        return capturing == m && captureAlt == index;
    }

    public KeyMapping pendingAlt() {
        return pendingAlt;
    }

    public void beginCaptureAlt(KeyMapping m, int index) {
        int count = BindManager.alts(m).size();
        int idx = Math.max(0, Math.min(index, count));
        pendingAlt = idx == count ? m : null;
        capturing = m;
        captureAlt = idx;
        capOrder.clear();
        capDown.clear();
        setFocused(null);
        rebuildPending = true;
    }

    public void removeAlt(KeyMapping m, int index) {
        List<BindManager.Alt> list = new ArrayList<>(BindManager.alts(m));
        if (index >= 0 && index < list.size()) {
            list.remove(index);
            BindManager.setAlts(m, list);
        }
        rebuildPending = true;
    }

    public String captureText() {
        if (capOrder.isEmpty()) return "...";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < capOrder.size(); i++) {
            if (i > 0) sb.append(" + ");
            sb.append(BindManager.name(capOrder.get(i)));
        }
        return sb.toString();
    }

    public void beginCapture(KeyMapping m) {
        capturing = m;
        captureAlt = ALT_MAIN;
        capOrder.clear();
        capDown.clear();
        setFocused(null);
    }

    public void bindKey(KeyMapping m, InputConstants.Key key) {
        m.setKey(key);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    public void resetKey(KeyMapping m) {
        if (!BindManager.alts(m).isEmpty()) {
            BindManager.setAlts(m, List.of());
            rebuildPending = true;
        }
        BindManager.setExtras(m, List.of());
        bindKey(m, m.getDefaultKey());
        if (selected == SettingsData.Cat.KEYBINDS) rebuildItems();
    }

    private void finishCapture() {
        KeyMapping m = capturing;
        int alt = captureAlt;
        capturing = null;
        captureAlt = ALT_MAIN;
        if (m == null || capOrder.isEmpty()) return;
        if (alt != ALT_MAIN) {
            List<BindManager.Alt> list = new ArrayList<>(BindManager.alts(m));
            BindManager.Alt made = new BindManager.Alt(List.copyOf(capOrder));
            if (alt >= list.size()) list.add(made);
            else list.set(alt, made);
            BindManager.setAlts(m, list);
            pendingAlt = null;
            capOrder.clear();
            capDown.clear();
            rebuildPending = true;
            return;
        }
        BindManager.Chord trigger = capOrder.get(capOrder.size() - 1);
        List<BindManager.Chord> extras = new ArrayList<>(capOrder.subList(0, capOrder.size() - 1));
        bindKey(m, BindManager.keyOf(trigger));
        BindManager.setExtras(m, extras);
        capOrder.clear();
        capDown.clear();
        if (selected == SettingsData.Cat.KEYBINDS) rebuildItems();
    }

    private void cancelCapture() {
        capturing = null;
        captureAlt = ALT_MAIN;
        if (pendingAlt != null) {
            pendingAlt = null;
            rebuildPending = true;
        }
        capOrder.clear();
        capDown.clear();
    }

    private void unbindAll(KeyMapping m) {
        BindManager.setExtras(m, List.of());
        bindKey(m, InputConstants.UNKNOWN);
        if (selected == SettingsData.Cat.KEYBINDS) rebuildItems();
    }

    public void openDropdown(List<Choice> choices, AbstractWidget anchor) {
        openDropdown(() -> choices, anchor);
    }

    public void openDropdown(Supplier<List<Choice>> source, AbstractWidget anchor) {
        closeDropdown();
        dropSource = source;
        dropRefreshed = System.currentTimeMillis();
        List<Choice> choices = source.get();
        dropChoices = choices;
        dropOpen = true;
        int selectedIdx = 0;
        for (int i = 0; i < choices.size(); i++) {
            if (choices.get(i).selected()) selectedIdx = i;
        }
        dropScroll = Math.max(0, Math.min(selectedIdx - 3, Math.max(0, choices.size() - DROP_MAX)));
        dropX = anchor.getX();
        dropY = anchor.getY();
        dropW = anchor.getWidth();
        dropH = anchor.getHeight();
    }

    private void closeDropdown() {
        dropOpen = false;
        dropChoices = List.of();
        dropSource = null;
    }

    private void refreshDropdown() {
        if (!dropOpen || dropSource == null) return;
        long now = System.currentTimeMillis();
        if (now - dropRefreshed < 1000) return;
        dropRefreshed = now;
        try {
            List<Choice> fresh = dropSource.get();
            if (fresh == null || fresh.isEmpty()) return;
            dropChoices = fresh;
            dropScroll = Math.max(0, Math.min(dropScroll, Math.max(0, fresh.size() - DROP_MAX)));
        } catch (RuntimeException ignored) {
        }
    }

    private int perRow() {
        return listRight - listLeft >= 2 * 150 + GAP ? 2 : 1;
    }

    private int colWidth() {
        int content = listRight - listLeft;
        if (perRow() == 1) return Math.min(content, 280);
        return Math.min(210, (content - GAP) / 2);
    }

    @Override
    protected void init() {
        listLeft = SIDEBAR + PAD;
        listRight = this.width - PAD - SB_W - 2;

        PaletteConfig.load();
        if (!initialCollapseDone) {
            initialCollapseDone = true;
            COLLAPSED.add(SettingsData.particleGroupKey());
        }
        all = SettingsData.collect(Minecraft.getInstance(), this, vanilla, colWidth());
        java.util.Map<String, Integer> groupSizes = new java.util.HashMap<>();
        for (SettingsData.Setting st : all) groupSizes.merge(st.cat.name() + "/" + st.groupLabel, 1, Integer::sum);
        for (var en : groupSizes.entrySet()) {
            if (en.getValue() > 30 && AUTO_SEEN.add(en.getKey())) COLLAPSED.add(en.getKey());
        }
        for (SettingsData.Setting s : all) {
            addRenderableWidget(s.widget);
            if (s.extra != null) addRenderableWidget(s.extra);
            if (s.plus != null) addRenderableWidget(s.plus);
        }

        buildSide();

        search = new EditBox(this.font, PAD, 28, SIDEBAR - PAD * 2, 20, Component.translatable("palette.search"));
        search.setHint(Component.translatable("palette.search"));
        search.setValue(query);
        search.setResponder(text -> {
            query = text.trim().toLowerCase(Locale.ROOT);
            scroll = 0;
            closeDropdown();
            rebuildItems();
        });
        addRenderableWidget(search);

        int filterW = 130;
        keySearch = new EditBox(this.font, listLeft, 28, listRight - listLeft - filterW - 4, 20, Component.translatable("palette.keysearch"));
        keySearch.setHint(Component.translatable("palette.keysearch"));
        keySearch.setValue(keyQuery);
        keySearch.setResponder(text -> {
            keyQuery = text.trim().toLowerCase(Locale.ROOT);
            scroll = 0;
            rebuildItems();
        });
        addRenderableWidget(keySearch);

        filterBtn = addRenderableWidget(Button.builder(Component.translatable(keyFilter.lang), b -> {
            keyFilter = KeyFilter.values()[(keyFilter.ordinal() + 1) % KeyFilter.values().length];
            filterBtn.setMessage(Component.translatable(keyFilter.lang));
            scroll = 0;
            rebuildItems();
        }).bounds(listRight - filterW, 28, filterW, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), btn -> onClose())
                .bounds(PAD, this.height - 28, SIDEBAR - PAD * 2, 20).build());

        rebuildItems();
    }

    private void buildSide() {
        side.clear();
        for (SettingsData.Cat c : SettingsData.Cat.values()) {
            if (c == SettingsData.Cat.MODS) continue;
            side.add(new Side(SideKind.CAT, c, Component.translatable(c.langKey()).getString(), null, null));
        }
        for (String mod : SettingsData.modPages(all)) {
            side.add(new Side(SideKind.MODPAGE, SettingsData.Cat.MODS, mod, null, mod));
        }
        for (String key : new String[]{"options.resourcepack", "options.language"}) {
            if (findVanilla(key) != null) side.add(new Side(SideKind.LINK, null, cleanLabel(I18n.get(key)), key, null));
        }
        side.add(new Side(SideKind.PRESETS, null, Component.translatable("palette.presets").getString(), null, null));
        side.add(new Side(SideKind.HUB, null, Component.translatable("palette.hub").getString(), null, null));
        if (selected == SettingsData.Cat.MODS && !SettingsData.modPages(all).contains(selectedMod)) {
            selected = SettingsData.Cat.VIDEO;
            selectedMod = null;
        }
    }

    private static String cleanLabel(String s) {
        return s.replace("...", "").replace("…", "").trim();
    }

    private AbstractWidget findVanilla(String langKey) {
        if (vanilla == null) return null;
        String want = I18n.get(langKey);
        for (Object child : vanilla.children()) {
            if (child instanceof AbstractWidget aw && aw.getMessage().getString().equals(want)) return aw;
        }
        return null;
    }

    private void clickVanilla(AbstractWidget w, MouseButtonEvent event) {
        int ox = w.getX();
        int oy = w.getY();
        boolean vis = w.visible;
        w.visible = true;
        w.setX((int) event.x() - 1);
        w.setY((int) event.y() - 1);
        try {
            w.mouseClicked(event, false);
        } finally {
            w.setX(ox);
            w.setY(oy);
            w.visible = vis;
        }
    }

    private void select(SettingsData.Cat c, String mod) {
        selected = c;
        selectedMod = mod;
        lastCat = c == SettingsData.Cat.MODS ? SettingsData.Cat.VIDEO : c;
        lastMod = mod;
        query = "";
        if (search != null) search.setValue("");
        scroll = 0;
        closeDropdown();
        rebuildItems();
    }

    private int listTop() {
        return viewTop() + 1;
    }

    private int viewTop() {
        return HEAD;
    }

    private int viewH() {
        return this.height - FOOT - HEAD;
    }

    private boolean searching() {
        return !query.isEmpty();
    }

    private boolean matches(SettingsData.Setting s) {
        if (searching()) {
            return s.label.toLowerCase(Locale.ROOT).contains(query)
                    || s.desc.toLowerCase(Locale.ROOT).contains(query)
                    || s.groupLabel.toLowerCase(Locale.ROOT).contains(query);
        }
        if (s.cat != selected) return false;
        if (selected == SettingsData.Cat.MODS) return s.modPage != null && s.modPage.equals(selectedMod);
        return s.cat != SettingsData.Cat.KEYBINDS || keyMatches(s);
    }

    private boolean keyMatches(SettingsData.Setting s) {
        KeyMapping m = s.mapping;
        if (m == null) return true;
        if (keyFilter == KeyFilter.SHARED && (s.altIndex >= 0 ? BindManager.sharingAlt(m, s.altIndex) : BindManager.sharing(m)).isEmpty()) return false;
        if (keyQuery.isEmpty()) return true;
        for (String name : s.altIndex >= 0 ? BindManager.altNames(m, s.altIndex) : BindManager.keyNames(m)) {
            String n = name.toLowerCase(Locale.ROOT);
            if (keyQuery.length() <= 2 ? n.equals(keyQuery) : n.contains(keyQuery)) return true;
        }
        if (keyQuery.length() <= 1) return false;
        return s.label.toLowerCase(Locale.ROOT).contains(keyQuery) || s.groupLabel.toLowerCase(Locale.ROOT).contains(keyQuery);
    }

    private void rebuildItems() {
        items.clear();
        SettingsData.Cat lastCategory = null;
        String lastGroup = null;
        String currentKey = null;
        boolean currentCollapsed = false;
        List<SettingsData.Setting> pending = new ArrayList<>();
        for (SettingsData.Setting s : all) {
            if (!matches(s)) continue;
            boolean newGroup = s.cat != lastCategory || !s.groupLabel.equals(lastGroup);
            if (newGroup) {
                flush(pending);
                currentKey = s.cat.name() + "/" + s.groupLabel;
                currentCollapsed = !searching() && PaletteConfig.collapsibleGroups && COLLAPSED.contains(currentKey);
                String head = searching()
                        ? (s.cat == SettingsData.Cat.MODS ? s.modPage : Component.translatable(s.cat.langKey()).getString()) + "  >  " + s.groupLabel
                        : s.groupLabel;
                items.add(Item.header(head, currentKey, currentCollapsed));
                lastCategory = s.cat;
                lastGroup = s.groupLabel;
            }
            if (currentCollapsed) continue;
            if (s.keyRow || perRow() == 1) {
                flush(pending);
                items.add(Item.row(List.of(s)));
            } else {
                pending.add(s);
                if (pending.size() == 2) flush(pending);
            }
        }
        flush(pending);

        boolean keysPage = !searching() && selected == SettingsData.Cat.KEYBINDS;
        keySearch.visible = keysPage;
        filterBtn.visible = keysPage;
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        relayout();
    }

    private void flush(List<SettingsData.Setting> pending) {
        if (pending.isEmpty()) return;
        items.add(Item.row(new ArrayList<>(pending)));
        pending.clear();
    }

    private int maxScroll() {
        int used = 0;
        int i = items.size() - 1;
        while (i >= 0 && used + items.get(i).h() <= viewH() - 1) {
            used += items.get(i).h();
            i--;
        }
        return Math.max(0, i + 1);
    }

    private void setScroll(int v) {
        scroll = Math.max(0, Math.min(v, maxScroll()));
        relayout();
    }

    private void relayout() {
        for (SettingsData.Setting s : all) {
            s.widget.visible = false;
            if (s.extra != null) s.extra.visible = false;
            if (s.plus != null) s.plus.visible = false;
        }
        int cw = colWidth();
        int cols = perRow();
        int total = cw * cols + GAP * (cols - 1);
        int x0 = listLeft + (listRight - listLeft - total) / 2;
        int y = listTop();
        int shown = 0;
        for (int i = scroll; i < items.size(); i++) {
            Item it = items.get(i);
            if (y + it.h() > viewTop() + viewH()) break;
            shown++;
            if (it.header() == null) {
                List<SettingsData.Setting> row = it.settings();
                if (row.size() == 1 && row.get(0).keyRow) {
                    SettingsData.Setting s = row.get(0);
                    int resetW = 50;
                    int plusW = 20;
                    int keyW = Math.min(150, Math.max(90, total / 2 - 20));
                    if (s.plus != null) place(s.plus, x0 + total - plusW, y + 5, plusW);
                    int resetX = x0 + total - plusW - 4 - resetW;
                    int keyX = resetX - 4 - keyW;
                    place(s.widget, keyX, y + 5, keyW);
                    place(s.extra, resetX, y + 5, resetW);
                } else {
                    for (int c = 0; c < row.size(); c++) place(row.get(c).widget, x0 + c * (cw + GAP), y + 5, cw);
                }
            }
            y += it.h();
        }
        visibleCount = Math.max(1, shown);
    }

    private static void place(AbstractWidget w, int x, int y, int width) {
        w.setX(x);
        w.setY(y);
        w.setWidth(width);
        w.visible = true;
    }

    private int sideTop() {
        return HEAD;
    }

    private int sideViewH() {
        return this.height - FOOT - HEAD - 2;
    }

    private boolean sideBar() {
        return side.size() > sideVisible();
    }

    private int sideVisible() {
        return Math.max(1, (this.height - FOOT - HEAD - 4) / SIDE_H);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        ttTitle = null;
        ttBody = null;

        if (draggingScrollbar) {
            if (Gfx.leftDown()) setScroll(Gfx.scrollFromMouse(mouseY, viewTop(), viewH(), visibleCount, items.size()));
            else draggingScrollbar = false;
        }

        Gfx.centered(g, this.font, Component.translatable("options.title").getString(), this.width / 2, 10, Gfx.WHITE);

        Gfx.listPanel(g, PAD, sideTop(), SIDEBAR - 2, this.height - FOOT);
        boolean bar = sideBar();
        int entryW = SIDEBAR - PAD - 6 - (bar ? SB_W + 2 : 0);
        if (draggingSide) {
            if (Gfx.leftDown()) sideScroll = Gfx.scrollFromMouse(mouseY, sideTop() + 1, sideViewH(), sideVisible(), side.size());
            else draggingSide = false;
        }
        int shownSide = Math.min(sideVisible(), side.size() - sideScroll);
        for (int i = 0; i < shownSide; i++) {
            Side e = side.get(sideScroll + i);
            int y = sideTop() + 2 + i * SIDE_H;
            boolean on = !searching() && ((e.kind() == SideKind.CAT && e.cat() == selected && selected != SettingsData.Cat.MODS)
                    || (e.kind() == SideKind.MODPAGE && selected == SettingsData.Cat.MODS && e.mod().equals(selectedMod)));
            boolean hover = !dropOpen && Gfx.in(mouseX, mouseY, PAD + 2, y, entryW, SIDE_H - 2);
            Gfx.selection(g, PAD + 2, y, PAD + 2 + entryW, y + SIDE_H - 2, on, hover);
            Gfx.text(g, this.font, Gfx.ellipsize(this.font, e.label(), entryW - 22), PAD + 8, y + (SIDE_H - 10) / 2, Gfx.WHITE);
            if (e.kind() == SideKind.LINK || e.kind() == SideKind.HUB || e.kind() == SideKind.PRESETS) {
                Gfx.text(g, this.font, ">", PAD + entryW - 8, y + (SIDE_H - 10) / 2, Gfx.GRAY);
            }
        }
        if (bar) Gfx.scrollbar(g, SIDEBAR - 2 - SB_W - 1, sideTop() + 1, SB_W, sideViewH(), sideScroll, sideVisible(), side.size());

        String title = searching() ? Component.translatable("palette.results").getString()
                : selected == SettingsData.Cat.MODS ? String.valueOf(selectedMod) : Component.translatable(selected.langKey()).getString();
        if (searching() || selected != SettingsData.Cat.KEYBINDS) {
            Gfx.text(g, this.font, title, listLeft, 34, Gfx.WHITE);
        }

        Gfx.listPanel(g, listLeft - 4, viewTop(), listRight + SB_W + 4, this.height - FOOT);
        Gfx.divider(g, 0, this.width, viewTop() - 4, true);
        Gfx.divider(g, 0, this.width, this.height - FOOT + 4, false);

        int cw = colWidth();
        int cols = perRow();
        int total = cw * cols + GAP * (cols - 1);
        int x0 = listLeft + (listRight - listLeft - total) / 2;
        int y = listTop();
        for (int i = scroll; i < items.size(); i++) {
            Item it = items.get(i);
            if (y + it.h() > viewTop() + viewH()) break;
            if (it.header() != null) {
                boolean hover = !dropOpen && Gfx.in(mouseX, mouseY, listLeft, y, listRight - listLeft, it.h());
                g.fill(listLeft, y + 1, listRight, y + it.h() - 1, hover ? 0x55FFFFFF : 0x44000000);
                int cy = y + it.h() / 2;
                int textX = listLeft + 8;
                if (PaletteConfig.collapsibleGroups) {
                    textX = listLeft + 20;
                    if (it.collapsed()) {
                        for (int k = 0; k < 5; k++) g.fill(listLeft + 6 + k, cy - (4 - k), listLeft + 7 + k, cy + (4 - k) + 1, Gfx.WHITE);
                    } else {
                        Gfx.dropArrow(g, listLeft + 10, cy - 1);
                    }
                }
                Gfx.text(g, this.font, it.header(), textX, y + (it.h() - 8) / 2 + 1, Gfx.WHITE);
            } else {
                boolean rowHover = !dropOpen && Gfx.in(mouseX, mouseY, listLeft, y, listRight - listLeft, it.h());
                if (i % 2 == 0) g.fill(listLeft, y + 1, listRight, y + it.h(), 0x22000000);
                if (rowHover) g.fill(listLeft, y + 1, listRight, y + it.h(), 0x22FFFFFF);
                if (it.settings().size() == 1 && it.settings().get(0).keyRow) {
                    SettingsData.Setting s = it.settings().get(0);
                    int labelMax = s.widget.getX() - x0 - 8;
                    if (s.altIndex >= 0) {
                        Gfx.altArrow(g, x0 + 4, y, it.h(), viewTop() + 1);
                    } else {
                        Gfx.text(g, this.font, Gfx.ellipsize(this.font, s.label, labelMax), x0 + 4, y + (it.h() - 8) / 2 + 1, Gfx.WHITE);
                    }
                }
            }
            y += it.h();
        }
        if (items.isEmpty()) {
            Gfx.centered(g, this.font, Component.translatable("palette.empty").getString(), (listLeft + listRight) / 2, viewTop() + 16, Gfx.GRAY);
        }
        Gfx.scrollbar(g, listRight + 2, viewTop(), SB_W, viewH(), scroll, visibleCount, items.size());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        if (rebuildPending) {
            rebuildPending = false;
            clearWidgets();
            init();
        }
        refreshDropdown();

        int y = listTop();
        for (int i = scroll; i < items.size(); i++) {
            Item it = items.get(i);
            if (y + it.h() > viewTop() + viewH()) break;
            for (SettingsData.Setting s : it.settings()) {
                if (s.refresh != null) s.refresh.run();
            }
            y += it.h();
        }

        super.extractRenderState(g, dropOpen ? -10000 : mouseX, dropOpen ? -10000 : mouseY, a);

        for (SettingsData.Setting s : all) {
            if (s.widget.visible && s.dropdown) {
                Gfx.dropArrow(g, s.widget.getX() + s.widget.getWidth() - 13, s.widget.getY() + s.widget.getHeight() / 2 - 1);
            }
        }

        if (!dropOpen) {
            for (Item it : items) {
                for (SettingsData.Setting s : it.settings()) {
                    if (!s.widget.visible) continue;
                    if (s.keyRow) {
                        int left = s.widget.getX() - 220;
                        boolean overKey = Gfx.in(mouseX, mouseY, left, s.widget.getY(), s.widget.getWidth() + 220, s.widget.getHeight());
                        boolean overReset = s.extra != null && Gfx.in(mouseX, mouseY, s.extra.getX(), s.extra.getY(), s.extra.getWidth(), s.extra.getHeight());
                        boolean overPlus = s.plus != null && Gfx.in(mouseX, mouseY, s.plus.getX(), s.plus.getY(), s.plus.getWidth(), s.plus.getHeight());
                        if (overPlus) {
                            ttTitle = Lang.get("palette.alt.add");
                            ttBody = Lang.get("palette.alt.add.tip");
                        } else if (overReset) {
                            ttTitle = s.altIndex >= 0 ? Lang.get("palette.alt.remove.title") : Component.translatable("controls.reset").getString();
                            ttBody = s.altIndex >= 0 ? Lang.get("palette.alt.remove.tip") : Lang.get("palette.keybind.resettip");
                        } else if (overKey) {
                            ttTitle = s.label;
                            ttBody = s.altIndex >= 0 ? altTooltip(s.mapping, s.altIndex) : keyTooltip(s.mapping);
                        }
                    } else if (Gfx.in(mouseX, mouseY, s.widget.getX(), s.widget.getY(), s.widget.getWidth(), s.widget.getHeight())
                            && !s.desc.isEmpty()) {
                        ttTitle = s.label;
                        ttBody = s.desc + (PaletteConfig.showOptionIds ? "  [" + s.key + "]" : "");
                    }
                }
            }
        } else {
            drawDropdown(g, mouseX, mouseY);
        }

        if (capturing != null) {
            ttTitle = Lang.get("palette.keybind.capture.title");
            ttBody = Lang.get("palette.keybind.capture");
        }
        String hk = ttTitle == null ? null : ttTitle + "|" + ttBody;
        long now = System.currentTimeMillis();
        if (hk == null || !hk.equals(hoverKey)) {
            hoverKey = hk;
            hoverSince = now;
        }
        if (hk != null && (capturing != null || now - hoverSince >= PaletteConfig.tooltipDelayMs)) {
            Gfx.tooltip(g, this.font, ttTitle, ttBody, mouseX, mouseY, this.width, this.height);
        }
    }

    private String altTooltip(KeyMapping m, int index) {
        StringBuilder sb = new StringBuilder(Lang.get("palette.alt.tip")).append(" ");
        List<KeyMapping> others = BindManager.sharingAlt(m, index);
        if (others.isEmpty()) {
            sb.append(Lang.get("palette.alt.noshare"));
        } else {
            List<String> names = new ArrayList<>();
            for (KeyMapping o : others) names.add(I18n.get(o.getName()));
            sb.append(Lang.get("palette.keybind.sharedwith")).append(" ").append(String.join(", ", names)).append(". ")
                    .append(Lang.get("palette.keybind.sharedfires"));
        }
        return sb.toString();
    }

    private String keyTooltip(KeyMapping m) {
        StringBuilder sb = new StringBuilder();
        List<KeyMapping> others = BindManager.sharing(m);
        if (m.isUnbound()) {
            sb.append(Lang.get("palette.keybind.unbound.tip"));
        } else if (others.isEmpty()) {
            sb.append(Lang.get("palette.keybind.noshare"));
        } else {
            List<String> names = new ArrayList<>();
            for (KeyMapping o : others) names.add(I18n.get(o.getName()));
            sb.append(Lang.get("palette.keybind.sharedwith")).append(" ").append(String.join(", ", names)).append(". ")
                    .append(Lang.get("palette.keybind.sharedfires"));
        }
        if (!BindManager.extras(m).isEmpty()) {
            sb.append(" ").append(Lang.get("palette.keybind.combo")).append(" ").append(BindManager.describe(m)).append(".");
        }
        return sb.toString();
    }

    private int dropWidth() {
        int w = dropW;
        for (Choice c : dropChoices) w = Math.max(w, this.font.width(c.text()) + 26);
        return Math.min(w, this.width - 8);
    }

    private int[] dropRect() {
        int n = Math.min(DROP_MAX, dropChoices.size());
        int h = n * DROP_ROW + 4;
        int w = dropWidth();
        int x = Math.min(dropX, this.width - w - 4);
        int y = dropY + dropH;
        if (y + h > this.height - 4) y = Math.max(4, dropY - h);
        return new int[]{x, y, w, h};
    }

    private void drawDropdown(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int[] r = dropRect();
        int n = Math.min(DROP_MAX, dropChoices.size());
        g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], 0xC0141414);
        for (int i = 0; i < n; i++) {
            int idx = dropScroll + i;
            if (idx >= dropChoices.size()) break;
            Choice c = dropChoices.get(idx);
            int ry = r[1] + 2 + i * DROP_ROW;
            boolean hover = Gfx.in(mouseX, mouseY, r[0] + 1, ry, r[2] - 2, DROP_ROW);
            if (hover) g.fill(r[0] + 2, ry, r[0] + r[2] - 2, ry + DROP_ROW, 0x55FFFFFF);
            if (c.selected()) g.fill(r[0] + 2, ry + 2, r[0] + 4, ry + DROP_ROW - 2, Gfx.WHITE);
            Gfx.text(g, this.font, Gfx.ellipsize(this.font, c.text(), r[2] - 20), r[0] + 10, ry + (DROP_ROW - 8) / 2 + 1,
                    c.selected() || hover ? Gfx.WHITE : 0xFFD0D0D0);
            if (hover) {
                ttTitle = c.text();
                ttBody = c.desc();
            }
        }
        if (dropChoices.size() > n) {
            Gfx.scrollbar(g, r[0] + r[2] + 2, r[1], SB_W, r[3], dropScroll, n, dropChoices.size());
        }
    }

    private void capturePress(BindManager.Chord c) {
        if (!capOrder.contains(c)) capOrder.add(c);
        capDown.add(c);
    }

    private void captureRelease(BindManager.Chord c) {
        capDown.remove(c);
        if (capDown.isEmpty() && !capOrder.isEmpty()) finishCapture();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();

        if (capturing != null) {
            capturePress(new BindManager.Chord(1, event.button()));
            return true;
        }

        if (dropOpen) {
            int[] r = dropRect();
            if (Input.isLeft(event.button()) && Gfx.in(mx, my, r[0], r[1] + 2, r[2], r[3] - 4)) {
                int idx = dropScroll + (int) ((my - r[1] - 2) / DROP_ROW);
                if (idx >= 0 && idx < dropChoices.size()) {
                    Runnable pick = dropChoices.get(idx).pick();
                    closeDropdown();
                    pick.run();
                    return true;
                }
            }
            closeDropdown();
            return true;
        }

        if (Input.isLeft(event.button())) {
            boolean bar = sideBar();
            int entryW = SIDEBAR - PAD - 6 - (bar ? SB_W + 2 : 0);
            if (bar && Gfx.in(mx, my, SIDEBAR - 2 - SB_W - 1, sideTop() + 1, SB_W, sideViewH())) {
                sideScroll = Gfx.scrollFromMouse(my, sideTop() + 1, sideViewH(), sideVisible(), side.size());
                draggingSide = true;
                return true;
            }
            int shownSide = Math.min(sideVisible(), side.size() - sideScroll);
            for (int i = 0; i < shownSide; i++) {
                int y = sideTop() + 2 + i * SIDE_H;
                if (!Gfx.in(mx, my, PAD + 2, y, entryW, SIDE_H - 2)) continue;
                Side e = side.get(sideScroll + i);
                switch (e.kind()) {
                    case CAT -> select(e.cat(), null);
                    case MODPAGE -> select(SettingsData.Cat.MODS, e.mod());
                    case HUB -> ScreenOpener.open(Minecraft.getInstance(), new ModSettingsScreen(this));
                    case PRESETS -> ScreenOpener.open(Minecraft.getInstance(), new PresetsScreen(this));
                    case LINK -> {
                        AbstractWidget w = findVanilla(e.langKey());
                        if (w != null) clickVanilla(w, event);
                    }
                }
                return true;
            }

            if (Gfx.in(mx, my, listRight + 2, viewTop(), SB_W, viewH())) {
                setScroll(Gfx.scrollFromMouse(my, viewTop(), viewH(), visibleCount, items.size()));
                draggingScrollbar = true;
                return true;
            }

            int y = listTop();
            for (int i = scroll; i < items.size(); i++) {
                Item it = items.get(i);
                if (y + it.h() > viewTop() + viewH()) break;
                if (it.header() != null && !searching() && PaletteConfig.collapsibleGroups && Gfx.in(mx, my, listLeft, y, listRight - listLeft, it.h())) {
                    if (!COLLAPSED.remove(it.headerKey())) COLLAPSED.add(it.headerKey());
                    rebuildItems();
                    return true;
                }
                y += it.h();
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (capturing != null) {
            captureRelease(new BindManager.Chord(1, event.button()));
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (dropOpen) {
            int maxDrop = Math.max(0, dropChoices.size() - DROP_MAX);
            dropScroll = Math.max(0, Math.min(maxDrop, dropScroll - (int) Math.signum(vertical)));
            return true;
        }
        if (mx < SIDEBAR) {
            int max = Math.max(0, side.size() - sideVisible());
            sideScroll = Math.max(0, Math.min(max, sideScroll - (int) Math.signum(vertical)));
            return true;
        }
        setScroll(scroll - (int) Math.signum(vertical) * 2);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (capturing != null) {
            if (capOrder.isEmpty() && key == Input.ESCAPE) {
                cancelCapture();
            } else if (capOrder.isEmpty() && key == Input.DELETE) {
                KeyMapping m = capturing;
                int alt = captureAlt;
                cancelCapture();
                if (alt == ALT_MAIN) unbindAll(m);
                else removeAlt(m, alt);
            } else {
                capturePress(new BindManager.Chord(0, key));
            }
            return true;
        }
        if (dropOpen && key == Input.ESCAPE) {
            closeDropdown();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (capturing != null) {
            captureRelease(new BindManager.Chord(0, event.key()));
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public void removed() {
        Minecraft.getInstance().options.save();
    }

    @Override
    public void onClose() {
        ScreenOpener.open(Minecraft.getInstance(), parent);
        SodiumBridge.applyPendingReloads();
    }
}
