package caldoris.palette;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public class SettingsScreen extends GuiScreen {
    private static final int SIDEBAR = 150;
    private static final int PAD = 8;
    private static final int HEAD = 56;
    private static final int FOOT = 38;
    private static final int SB_W = 6;
    private static final int ROW_H = 28;
    private static final int HDR_H = 22;
    private static final int GAP = 8;
    private static final int SIDE_H = 24;
    private static final int DROP_MAX = 12;
    private static final int DROP_ROW = 16;

    private static SettingsData.Cat lastCat = SettingsData.Cat.VIDEO;
    private static final Set<String> COLLAPSED = new HashSet<String>();

    private static final class Item {
        final List<SettingsData.Entry> entries;
        final String header;
        final String headerKey;
        final boolean collapsed;
        final int h;

        Item(List<SettingsData.Entry> entries, String header, String headerKey, boolean collapsed, int h) {
            this.entries = entries;
            this.header = header;
            this.headerKey = headerKey;
            this.collapsed = collapsed;
            this.h = h;
        }
    }

    private static final class Side {
        final int kind;
        final SettingsData.Cat cat;
        final String label;
        final String page;

        Side(int kind, SettingsData.Cat cat, String label, String page) {
            this.kind = kind;
            this.cat = cat;
            this.label = label;
            this.page = page;
        }
    }

    private static final int CAT = 0;
    private static final int LINK = 1;
    private static final int HUB = 2;
    private static final int PRESETS = 3;

    private final GuiScreen parent;
    private List<SettingsData.Entry> all = new ArrayList<SettingsData.Entry>();
    private final List<Item> items = new ArrayList<Item>();
    private final List<Side> side = new ArrayList<Side>();
    private final Map<GuiButton, SettingsData.Entry> byButton = new HashMap<GuiButton, SettingsData.Entry>();
    private final Map<GuiButton, SettingsData.Entry> byReset = new HashMap<GuiButton, SettingsData.Entry>();
    private final Map<GuiButton, SettingsData.Entry> byPlus = new HashMap<GuiButton, SettingsData.Entry>();

    private SettingsData.Cat selected = lastCat;
    private String query = "";
    private String keyQuery = "";
    private int keyFilter = 0;
    private final List<Integer> capOrder = new ArrayList<Integer>();
    private final Set<Integer> capDown = new HashSet<Integer>();
    private static boolean initialCollapseDone;
    private int scroll = 0;
    private int sideScroll = 0;
    private int visibleCount = 1;
    private boolean draggingScrollbar = false;
    private boolean draggingSide = false;
    private GuiTextField search;
    private GuiTextField keySearch;
    private GuiButton filterBtn;
    private String lastSearch = "";
    private String lastKeySearch = "";

    private int listLeft;
    private int listRight;

    private static final int ALT_MAIN = -2;

    private KeyBinding capturing;
    private int captureAlt = ALT_MAIN;
    private KeyBinding pendingAlt;
    private boolean rebuildPending;
    private Supplier<List<SettingsData.Choice>> dropSource;
    private long dropRefreshed;

    private List<SettingsData.Choice> dropChoices = new ArrayList<SettingsData.Choice>();
    private boolean dropOpen;
    private int dropScroll;
    private int dropX;
    private int dropY;
    private int dropW;
    private int dropH;

    private String ttTitle;
    private String ttBody;

    public SettingsScreen(GuiScreen parent) {
        this.parent = parent;
    }

    public void rebuild() {
        rebuildPending = true;
    }

    public boolean isCapturing(KeyBinding kb) {
        return capturing == kb && captureAlt == ALT_MAIN;
    }

    public boolean isCapturingAlt(KeyBinding kb, int index) {
        return capturing == kb && captureAlt == index;
    }

    public KeyBinding pendingAlt() {
        return pendingAlt;
    }

    public void beginCaptureAlt(KeyBinding kb, int index) {
        int count = BindManager.alts(kb).size();
        int idx = Math.max(0, Math.min(index, count));
        pendingAlt = idx == count ? kb : null;
        capturing = kb;
        captureAlt = idx;
        capOrder.clear();
        capDown.clear();
        search.setFocused(false);
        keySearch.setFocused(false);
        rebuildPending = true;
    }

    public void removeAlt(KeyBinding kb, int index) {
        List<List<Integer>> list = BindManager.alts(kb);
        if (index >= 0 && index < list.size()) {
            list.remove(index);
            BindManager.setAlts(kb, list);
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

    public void beginCapture(KeyBinding kb) {
        capturing = kb;
        captureAlt = ALT_MAIN;
        capOrder.clear();
        capDown.clear();
        search.setFocused(false);
        keySearch.setFocused(false);
    }

    private void bind(KeyBinding kb, int code) {
        mc.gameSettings.setOptionKeyBinding(kb, code);
        KeyBinding.resetKeyBindingArrayAndHash();
        if (selected == SettingsData.Cat.KEYBINDS) rebuildItems();
    }

    private void capturePress(int code) {
        if (!capOrder.contains(code)) capOrder.add(code);
        capDown.add(code);
    }

    private void captureRelease(int code) {
        capDown.remove(code);
        if (capDown.isEmpty() && !capOrder.isEmpty()) finishCapture();
    }

    private void finishCapture() {
        KeyBinding kb = capturing;
        int alt = captureAlt;
        capturing = null;
        captureAlt = ALT_MAIN;
        if (kb == null || capOrder.isEmpty()) return;
        if (alt != ALT_MAIN) {
            List<List<Integer>> list = BindManager.alts(kb);
            List<Integer> made = new ArrayList<Integer>(capOrder);
            if (alt >= list.size()) list.add(made);
            else list.set(alt, made);
            BindManager.setAlts(kb, list);
            pendingAlt = null;
            capOrder.clear();
            capDown.clear();
            rebuildPending = true;
            return;
        }
        int trigger = capOrder.get(capOrder.size() - 1);
        List<Integer> extras = new ArrayList<Integer>(capOrder.subList(0, capOrder.size() - 1));
        BindManager.setExtras(kb, extras);
        capOrder.clear();
        capDown.clear();
        bind(kb, trigger);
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

    private void resetKey(KeyBinding kb) {
        if (!BindManager.alts(kb).isEmpty()) {
            BindManager.setAlts(kb, new ArrayList<List<Integer>>());
            rebuildPending = true;
        }
        BindManager.setExtras(kb, new ArrayList<Integer>());
        bind(kb, kb.getKeyCodeDefault());
    }

    private void openDropdown(Supplier<List<SettingsData.Choice>> source, GuiButton anchor) {
        dropSource = source;
        dropRefreshed = System.currentTimeMillis();
        List<SettingsData.Choice> choices = source.get();
        dropChoices = choices;
        dropOpen = true;
        int sel = 0;
        for (int i = 0; i < choices.size(); i++) {
            if (choices.get(i).selected) sel = i;
        }
        dropScroll = Math.max(0, Math.min(sel - 3, Math.max(0, choices.size() - DROP_MAX)));
        dropX = anchor.xPosition;
        dropY = anchor.yPosition;
        dropW = anchor.width;
        dropH = anchor.height;
    }

    private void closeDropdown() {
        dropOpen = false;
        dropSource = null;
        dropChoices = new ArrayList<SettingsData.Choice>();
    }

    private void refreshDropdown() {
        if (!dropOpen || dropSource == null) return;
        long now = System.currentTimeMillis();
        if (now - dropRefreshed < 1000) return;
        dropRefreshed = now;
        try {
            List<SettingsData.Choice> fresh = dropSource.get();
            if (fresh == null || fresh.isEmpty()) return;
            dropChoices = fresh;
            dropScroll = Math.max(0, Math.min(dropScroll, Math.max(0, fresh.size() - DROP_MAX)));
        } catch (RuntimeException ignored) {
        }
    }

    private void fixResolution() {
        ScaledResolution sr = new ScaledResolution(mc);
        if (sr.getScaledWidth() != width || sr.getScaledHeight() != height) {
            setWorldAndResolution(mc, sr.getScaledWidth(), sr.getScaledHeight());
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
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        listLeft = SIDEBAR + PAD;
        listRight = width - PAD - SB_W - 2;

        buttonList.clear();
        byButton.clear();
        byReset.clear();
        byPlus.clear();
        if (!initialCollapseDone) {
            initialCollapseDone = true;
            COLLAPSED.add(SettingsData.particleGroupKey());
        }
        all = SettingsData.build(mc, colWidth(), this);
        for (SettingsData.Entry e : all) {
            buttonList.add(e.btn);
            byButton.put(e.btn, e);
            if (e.extra != null) {
                buttonList.add(e.extra);
                byReset.put(e.extra, e);
            }
            if (e.plus != null) {
                buttonList.add(e.plus);
                byPlus.put(e.plus, e);
            }
        }

        buildSide();

        search = new GuiTextField(9002, fontRendererObj, PAD, 28, SIDEBAR - PAD * 2, 20);
        search.setMaxStringLength(64);
        search.setText(query);
        keySearch = new GuiTextField(9003, fontRendererObj, listLeft, 28, listRight - listLeft - 134, 20);
        keySearch.setMaxStringLength(64);
        keySearch.setText(keyQuery);

        filterBtn = new GuiButton(9001, listRight - 130, 28, 130, 20, filterLabel());
        buttonList.add(filterBtn);
        buttonList.add(new GuiButton(9000, PAD, height - 28, SIDEBAR - PAD * 2, 20, Lang.get("gui.done")));

        rebuildItems();
    }

    private String filterLabel() {
        return Lang.get(keyFilter == 0 ? "palette.filter.all" : "palette.filter.shared");
    }

    private void buildSide() {
        side.clear();
        for (SettingsData.Cat c : SettingsData.Cat.values()) {
            side.add(new Side(CAT, c, Lang.get(c.langKey()), null));
        }
        side.add(new Side(LINK, null, Lang.get("palette.link.resourcepack"), "resourcepack"));
        side.add(new Side(LINK, null, Lang.get("palette.link.language"), "language"));
        side.add(new Side(PRESETS, null, Lang.get("palette.presets"), null));
        side.add(new Side(HUB, null, Lang.get("palette.hub"), null));
    }

    private int viewTop() {
        return HEAD;
    }

    private int listTop() {
        return viewTop() + 1;
    }

    private int viewH() {
        return height - FOOT - HEAD;
    }

    private boolean searching() {
        return !query.isEmpty();
    }

    private boolean matches(SettingsData.Entry e) {
        if (searching()) {
            return e.label.toLowerCase(Locale.ROOT).contains(query)
                    || e.desc.toLowerCase(Locale.ROOT).contains(query)
                    || e.group.toLowerCase(Locale.ROOT).contains(query);
        }
        if (e.cat != selected) return false;
        return e.cat != SettingsData.Cat.KEYBINDS || keyMatches(e);
    }

    private boolean keyMatches(SettingsData.Entry e) {
        KeyBinding kb = e.key;
        if (kb == null) return true;
        if (keyFilter == 1 && (e.altIndex >= 0 ? BindManager.sharingAlt(kb, e.altIndex) : BindManager.sharing(kb)).isEmpty()) return false;
        if (keyQuery.isEmpty()) return true;
        for (String name : e.altIndex >= 0 ? BindManager.altNames(kb, e.altIndex) : BindManager.keyNames(kb)) {
            String n = name.toLowerCase(Locale.ROOT);
            if (keyQuery.length() <= 2 ? n.equals(keyQuery) : n.contains(keyQuery)) return true;
        }
        if (keyQuery.length() <= 1) return false;
        return e.label.toLowerCase(Locale.ROOT).contains(keyQuery) || e.group.toLowerCase(Locale.ROOT).contains(keyQuery);
    }

    private void rebuildItems() {
        items.clear();
        SettingsData.Cat lastCategory = null;
        String lastGroup = null;
        boolean currentCollapsed = false;
        List<SettingsData.Entry> pending = new ArrayList<SettingsData.Entry>();
        for (SettingsData.Entry e : all) {
            if (!matches(e)) continue;
            boolean newGroup = e.cat != lastCategory || !e.group.equals(lastGroup);
            if (newGroup) {
                flush(pending);
                String key = e.cat.name() + "/" + e.group;
                currentCollapsed = !searching() && COLLAPSED.contains(key);
                String head = searching() ? Lang.get(e.cat.langKey()) + "  >  " + e.group : e.group;
                items.add(new Item(new ArrayList<SettingsData.Entry>(), head, key, currentCollapsed, HDR_H));
                lastCategory = e.cat;
                lastGroup = e.group;
            }
            if (currentCollapsed) continue;
            if (e.keyRow || perRow() == 1) {
                flush(pending);
                List<SettingsData.Entry> single = new ArrayList<SettingsData.Entry>();
                single.add(e);
                items.add(new Item(single, null, null, false, ROW_H));
            } else {
                pending.add(e);
                if (pending.size() == 2) flush(pending);
            }
        }
        flush(pending);

        boolean keysPage = !searching() && selected == SettingsData.Cat.KEYBINDS;
        filterBtn.visible = keysPage;
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        relayout();
    }

    private void flush(List<SettingsData.Entry> pending) {
        if (pending.isEmpty()) return;
        items.add(new Item(new ArrayList<SettingsData.Entry>(pending), null, null, false, ROW_H));
        pending.clear();
    }

    private int maxScroll() {
        int used = 0;
        int i = items.size() - 1;
        while (i >= 0 && used + items.get(i).h <= viewH() - 1) {
            used += items.get(i).h;
            i--;
        }
        return Math.max(0, i + 1);
    }

    private void setScroll(int v) {
        scroll = Math.max(0, Math.min(v, maxScroll()));
        relayout();
    }

    private void relayout() {
        for (SettingsData.Entry e : all) {
            e.btn.visible = false;
            if (e.extra != null) e.extra.visible = false;
            if (e.plus != null) e.plus.visible = false;
        }
        int cw = colWidth();
        int cols = perRow();
        int total = cw * cols + GAP * (cols - 1);
        int x0 = listLeft + (listRight - listLeft - total) / 2;
        int y = listTop();
        int shown = 0;
        for (int i = scroll; i < items.size(); i++) {
            Item it = items.get(i);
            if (y + it.h > viewTop() + viewH()) break;
            shown++;
            if (it.header == null) {
                List<SettingsData.Entry> row = it.entries;
                if (row.size() == 1 && row.get(0).keyRow) {
                    SettingsData.Entry e = row.get(0);
                    int resetW = 50;
                    int plusW = 20;
                    int keyW = Math.min(150, Math.max(90, total / 2 - 20));
                    if (e.plus != null) place(e.plus, x0 + total - plusW, y + 5, plusW);
                    int resetX = x0 + total - plusW - 4 - resetW;
                    int keyX = resetX - 4 - keyW;
                    place(e.btn, keyX, y + 5, keyW);
                    place(e.extra, resetX, y + 5, resetW);
                } else {
                    for (int c = 0; c < row.size(); c++) place(row.get(c).btn, x0 + c * (cw + GAP), y + 5, cw);
                }
            }
            y += it.h;
        }
        visibleCount = Math.max(1, shown);
    }

    private static void place(GuiButton b, int x, int y, int w) {
        b.xPosition = x;
        b.yPosition = y;
        b.width = w;
        b.visible = true;
    }

    private int sideTop() {
        return HEAD;
    }

    private int sideViewH() {
        return height - FOOT - HEAD - 2;
    }

    private int sideVisible() {
        return Math.max(1, (height - FOOT - HEAD - 4) / SIDE_H);
    }

    private boolean sideBar() {
        return side.size() > sideVisible();
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
        keySearch.updateCursorCounter();
        if (!search.getText().equals(lastSearch)) {
            lastSearch = search.getText();
            query = lastSearch.trim().toLowerCase(Locale.ROOT);
            scroll = 0;
            closeDropdown();
            rebuildItems();
        }
        if (!keySearch.getText().equals(lastKeySearch)) {
            lastKeySearch = keySearch.getText();
            keyQuery = lastKeySearch.trim().toLowerCase(Locale.ROOT);
            scroll = 0;
            rebuildItems();
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        mc.gameSettings.saveOptions();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        fixResolution();
        if (rebuildPending) {
            rebuildPending = false;
            initGui();
        }
        refreshDropdown();
        drawDefaultBackground();
        ttTitle = null;
        ttBody = null;

        if (draggingScrollbar) {
            if (Gfx.leftDown()) setScroll(Gfx.scrollFromMouse(mouseY, viewTop(), viewH(), visibleCount, items.size()));
            else draggingScrollbar = false;
        }
        if (draggingSide) {
            if (Gfx.leftDown()) sideScroll = Gfx.scrollFromMouse(mouseY, sideTop() + 1, sideViewH(), sideVisible(), side.size());
            else draggingSide = false;
        }

        Gfx.centered(fontRendererObj, Lang.get("options.title"), width / 2, 10, Gfx.WHITE);

        Gfx.listPanel(PAD, sideTop(), SIDEBAR - 2, height - FOOT);
        boolean bar = sideBar();
        int entryW = SIDEBAR - PAD - 6 - (bar ? SB_W + 2 : 0);
        int shownSide = Math.min(sideVisible(), side.size() - sideScroll);
        for (int i = 0; i < shownSide; i++) {
            Side e = side.get(sideScroll + i);
            int y = sideTop() + 2 + i * SIDE_H;
            boolean on = !searching() && e.kind == CAT && e.cat == selected;
            boolean hover = !dropOpen && Gfx.in(mouseX, mouseY, PAD + 2, y, entryW, SIDE_H - 2);
            Gfx.selection(PAD + 2, y, PAD + 2 + entryW, y + SIDE_H - 2, on, hover);
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, e.label, entryW - 22), PAD + 8, y + (SIDE_H - 8) / 2, Gfx.WHITE);
            if (e.kind != CAT) Gfx.text(fontRendererObj, ">", PAD + entryW - 8, y + (SIDE_H - 8) / 2, Gfx.GRAY);
        }
        if (bar) Gfx.scrollbar(SIDEBAR - 2 - SB_W - 1, sideTop() + 1, SB_W, sideViewH(), sideScroll, sideVisible(), side.size());

        String title = searching() ? Lang.get("palette.results") : Lang.get(selected.langKey());
        if (searching() || selected != SettingsData.Cat.KEYBINDS) Gfx.text(fontRendererObj, title, listLeft, 34, Gfx.WHITE);

        Gfx.listPanel(listLeft - 4, viewTop(), listRight + SB_W + 4, height - FOOT);
        Gfx.divider(0, width, viewTop() - 4, true);
        Gfx.divider(0, width, height - FOOT + 4, false);

        int cw = colWidth();
        int cols = perRow();
        int total = cw * cols + GAP * (cols - 1);
        int x0 = listLeft + (listRight - listLeft - total) / 2;
        int y = listTop();
        for (int i = scroll; i < items.size(); i++) {
            Item it = items.get(i);
            if (y + it.h > viewTop() + viewH()) break;
            if (it.header != null) {
                boolean hover = !dropOpen && Gfx.in(mouseX, mouseY, listLeft, y, listRight - listLeft, it.h);
                drawRect(listLeft, y + 1, listRight, y + it.h - 1, hover ? 0x55FFFFFF : 0x44000000);
                int cy = y + it.h / 2;
                if (it.collapsed) {
                    for (int k = 0; k < 5; k++) drawRect(listLeft + 6 + k, cy - (4 - k), listLeft + 7 + k, cy + (4 - k) + 1, Gfx.WHITE);
                } else {
                    Gfx.dropArrow(listLeft + 10, cy - 1);
                }
                Gfx.text(fontRendererObj, it.header, listLeft + 20, y + (it.h - 8) / 2 + 1, Gfx.WHITE);
            } else {
                boolean rowHover = !dropOpen && Gfx.in(mouseX, mouseY, listLeft, y, listRight - listLeft, it.h);
                if (i % 2 == 0) drawRect(listLeft, y + 1, listRight, y + it.h, 0x22000000);
                if (rowHover) drawRect(listLeft, y + 1, listRight, y + it.h, 0x22FFFFFF);
                if (it.entries.size() == 1 && it.entries.get(0).keyRow) {
                    SettingsData.Entry e = it.entries.get(0);
                    int labelMax = e.btn.xPosition - x0 - 8;
                    if (e.altIndex >= 0) Gfx.altArrow(x0 + 4, y, it.h, viewTop() + 1);
                    else Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, e.label, labelMax), x0 + 4, y + (it.h - 8) / 2 + 1, Gfx.WHITE);
                }
            }
            y += it.h;
        }
        if (items.isEmpty()) {
            Gfx.centered(fontRendererObj, Lang.get("palette.empty"), (listLeft + listRight) / 2, viewTop() + 16, Gfx.GRAY);
        }
        Gfx.scrollbar(listRight + 2, viewTop(), SB_W, viewH(), scroll, visibleCount, items.size());

        y = listTop();
        for (int i = scroll; i < items.size(); i++) {
            Item it = items.get(i);
            if (y + it.h > viewTop() + viewH()) break;
            for (SettingsData.Entry e : it.entries) {
                if (e.refresh != null) e.refresh.run();
            }
            y += it.h;
        }

        int mx = dropOpen ? -10000 : mouseX;
        int my = dropOpen ? -10000 : mouseY;
        super.drawScreen(mx, my, partialTicks);
        if (keySearch != null && filterBtn.visible) keySearch.drawTextBox();
        if (!(filterBtn.visible)) {
            search.drawTextBox();
            if (search.getText().isEmpty() && !search.isFocused()) {
                Gfx.text(fontRendererObj, Lang.get("palette.search"), PAD + 4, 34, 0xFF707070);
            }
        } else {
            search.drawTextBox();
            if (search.getText().isEmpty() && !search.isFocused()) {
                Gfx.text(fontRendererObj, Lang.get("palette.search"), PAD + 4, 34, 0xFF707070);
            }
            if (keySearch.getText().isEmpty() && !keySearch.isFocused()) {
                Gfx.text(fontRendererObj, Lang.get("palette.keysearch"), listLeft + 4, 34, 0xFF707070);
            }
        }

        for (SettingsData.Entry e : all) {
            if (e.btn.visible && e.choices != null) Gfx.dropArrow(e.btn.xPosition + e.btn.width - 13, e.btn.yPosition + e.btn.height / 2 - 1);
        }

        if (!dropOpen) {
            for (Item it : items) {
                for (SettingsData.Entry e : it.entries) {
                    if (!e.btn.visible) continue;
                    if (e.keyRow) {
                        int left = e.btn.xPosition - 220;
                        boolean overKey = Gfx.in(mouseX, mouseY, left, e.btn.yPosition, e.btn.width + 220, e.btn.height);
                        boolean overReset = Gfx.in(mouseX, mouseY, e.extra.xPosition, e.extra.yPosition, e.extra.width, e.extra.height);
                        boolean overPlus = e.plus != null && Gfx.in(mouseX, mouseY, e.plus.xPosition, e.plus.yPosition, e.plus.width, e.plus.height);
                        if (overPlus) {
                            ttTitle = Lang.get("palette.alt.add");
                            ttBody = Lang.get("palette.alt.add.tip");
                        } else if (overReset) {
                            ttTitle = e.altIndex >= 0 ? Lang.get("palette.alt.remove.title") : Lang.get("palette.reset");
                            ttBody = e.altIndex >= 0 ? Lang.get("palette.alt.remove.tip") : Lang.get("palette.keybind.resettip");
                        } else if (overKey) {
                            ttTitle = e.label;
                            ttBody = e.altIndex >= 0 ? altTooltip(e.key, e.altIndex) : keyTooltip(e.key);
                        }
                    } else if (Gfx.in(mouseX, mouseY, e.btn.xPosition, e.btn.yPosition, e.btn.width, e.btn.height) && !e.desc.isEmpty()) {
                        ttTitle = e.label;
                        ttBody = e.desc;
                    }
                }
            }
        } else {
            drawDropdown(mouseX, mouseY);
        }

        if (capturing != null) {
            ttTitle = Lang.get("palette.keybind.capture.title");
            ttBody = Lang.get("palette.keybind.capture");
        }
        if (ttTitle != null) {
            List<String> lines = new ArrayList<String>();
            lines.add("\u00a7f" + ttTitle);
            if (ttBody != null && !ttBody.isEmpty()) {
                for (Object l : fontRendererObj.listFormattedStringToWidth(ttBody, 200)) lines.add("\u00a77" + l);
            }
            drawHoveringText(lines, mouseX, mouseY);
        }
    }

    private String altTooltip(KeyBinding kb, int index) {
        StringBuilder sb = new StringBuilder(Lang.get("palette.alt.tip")).append(' ');
        List<KeyBinding> others = BindManager.sharingAlt(kb, index);
        if (others.isEmpty()) return sb.append(Lang.get("palette.alt.noshare")).toString();
        sb.append(Lang.get("palette.keybind.sharedwith")).append(' ');
        for (int i = 0; i < others.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(Lang.get(others.get(i).getKeyDescription()));
        }
        return sb.append('.').toString();
    }

    private String keyTooltip(KeyBinding kb) {
        if (kb.getKeyCode() == 0) return Lang.get("palette.keybind.unbound.tip");
        List<KeyBinding> others = BindManager.sharing(kb);
        String combo = BindManager.extras(kb).isEmpty() ? "" : " " + Lang.get("palette.keybind.combo") + " " + BindManager.describe(kb) + ".";
        if (others.isEmpty()) return Lang.get("palette.keybind.noshare") + combo;
        List<String> names = new ArrayList<String>();
        for (KeyBinding o : others) names.add(Lang.get(o.getKeyDescription()));
        StringBuilder sb = new StringBuilder(Lang.get("palette.keybind.sharedwith")).append(' ');
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(names.get(i));
        }
        return sb.append('.').append(combo).toString();
    }

    private int dropWidth() {
        int w = dropW;
        for (SettingsData.Choice c : dropChoices) w = Math.max(w, fontRendererObj.getStringWidth(c.text) + 26);
        return Math.min(w, width - 8);
    }

    private int[] dropRect() {
        int n = Math.min(DROP_MAX, dropChoices.size());
        int h = n * DROP_ROW + 4;
        int w = dropWidth();
        int x = Math.min(dropX, width - w - 4);
        int y = dropY + dropH;
        if (y + h > height - 4) y = Math.max(4, dropY - h);
        return new int[]{x, y, w, h};
    }

    private void drawDropdown(int mouseX, int mouseY) {
        int[] r = dropRect();
        int n = Math.min(DROP_MAX, dropChoices.size());
        drawRect(r[0], r[1], r[0] + r[2], r[1] + r[3], 0xC0141414);
        for (int i = 0; i < n; i++) {
            int idx = dropScroll + i;
            if (idx >= dropChoices.size()) break;
            SettingsData.Choice c = dropChoices.get(idx);
            int ry = r[1] + 2 + i * DROP_ROW;
            boolean hover = Gfx.in(mouseX, mouseY, r[0] + 1, ry, r[2] - 2, DROP_ROW);
            if (hover) drawRect(r[0] + 2, ry, r[0] + r[2] - 2, ry + DROP_ROW, 0x55FFFFFF);
            if (c.selected) drawRect(r[0] + 2, ry + 2, r[0] + 4, ry + DROP_ROW - 2, Gfx.WHITE);
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, c.text, r[2] - 20), r[0] + 10, ry + (DROP_ROW - 8) / 2,
                    c.selected || hover ? Gfx.WHITE : 0xFFD0D0D0);
            if (hover) {
                ttTitle = c.text;
                ttBody = c.desc;
            }
        }
        if (dropChoices.size() > n) Gfx.scrollbar(r[0] + r[2] + 2, r[1], SB_W, r[3], dropScroll, n, dropChoices.size());
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 9000) {
            mc.displayGuiScreen(parent);
            return;
        }
        if (button == filterBtn) {
            keyFilter = (keyFilter + 1) % 2;
            filterBtn.displayString = filterLabel();
            scroll = 0;
            rebuildItems();
            return;
        }
        SettingsData.Entry plus = byPlus.get(button);
        if (plus != null) {
            beginCaptureAlt(plus.key, BindManager.alts(plus.key).size());
            return;
        }
        SettingsData.Entry reset = byReset.get(button);
        if (reset != null) {
            if (reset.altIndex >= 0) removeAlt(reset.key, reset.altIndex);
            else resetKey(reset.key);
            return;
        }
        SettingsData.Entry e = byButton.get(button);
        if (e == null) return;
        if (e.choices != null) openDropdown(e.choices, button);
        else if (e.onClick != null) e.onClick.run();
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (capturing != null) {
            capturePress(-100 + btn);
            return;
        }
        if (dropOpen) {
            int[] r = dropRect();
            if (btn == 0 && Gfx.in(mx, my, r[0], r[1] + 2, r[2], r[3] - 4)) {
                int idx = dropScroll + (my - r[1] - 2) / DROP_ROW;
                if (idx >= 0 && idx < dropChoices.size()) {
                    Runnable pick = dropChoices.get(idx).pick;
                    closeDropdown();
                    pick.run();
                    return;
                }
            }
            closeDropdown();
            return;
        }

        if (btn == 0) {
            boolean bar = sideBar();
            int entryW = SIDEBAR - PAD - 6 - (bar ? SB_W + 2 : 0);
            if (bar && Gfx.in(mx, my, SIDEBAR - 2 - SB_W - 1, sideTop() + 1, SB_W, sideViewH())) {
                sideScroll = Gfx.scrollFromMouse(my, sideTop() + 1, sideViewH(), sideVisible(), side.size());
                draggingSide = true;
                return;
            }
            int shownSide = Math.min(sideVisible(), side.size() - sideScroll);
            for (int i = 0; i < shownSide; i++) {
                int y = sideTop() + 2 + i * SIDE_H;
                if (!Gfx.in(mx, my, PAD + 2, y, entryW, SIDE_H - 2)) continue;
                Side e = side.get(sideScroll + i);
                if (e.kind == CAT) {
                    selected = e.cat;
                    lastCat = e.cat;
                    query = "";
                    search.setText("");
                    lastSearch = "";
                    scroll = 0;
                    closeDropdown();
                    rebuildItems();
                } else if (e.kind == LINK) {
                    SettingsData.openPage(e.page, mc, this);
                } else if (e.kind == PRESETS) {
                    mc.displayGuiScreen(new PresetsScreen(this));
                } else {
                    mc.displayGuiScreen(new ModListScreen(this));
                }
                return;
            }

            if (Gfx.in(mx, my, listRight + 2, viewTop(), SB_W, viewH())) {
                setScroll(Gfx.scrollFromMouse(my, viewTop(), viewH(), visibleCount, items.size()));
                draggingScrollbar = true;
                return;
            }

            int y = listTop();
            for (int i = scroll; i < items.size(); i++) {
                Item it = items.get(i);
                if (y + it.h > viewTop() + viewH()) break;
                if (it.header != null && !searching() && Gfx.in(mx, my, listLeft, y, listRight - listLeft, it.h)) {
                    if (!COLLAPSED.remove(it.headerKey)) COLLAPSED.add(it.headerKey);
                    rebuildItems();
                    return;
                }
                y += it.h;
            }
        }
        search.mouseClicked(mx, my, btn);
        if (filterBtn.visible) keySearch.mouseClicked(mx, my, btn);
        super.mouseClicked(mx, my, btn);
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (capturing != null) return;
        if (dropOpen && key == Keyboard.KEY_ESCAPE) {
            closeDropdown();
            return;
        }
        if (search.isFocused()) {
            search.textboxKeyTyped(c, key);
            if (key != Keyboard.KEY_ESCAPE) return;
        }
        if (filterBtn.visible && keySearch.isFocused()) {
            keySearch.textboxKeyTyped(c, key);
            if (key != Keyboard.KEY_ESCAPE) return;
        }
        if (key == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }
        super.keyTyped(c, key);
    }

    @Override
    public void handleKeyboardInput() throws IOException {
        if (capturing != null) {
            int key = Keyboard.getEventKey();
            if (key == 0) return;
            if (Keyboard.getEventKeyState()) {
                if (capOrder.isEmpty() && key == Keyboard.KEY_ESCAPE) {
                    cancelCapture();
                } else if (capOrder.isEmpty() && key == Keyboard.KEY_DELETE) {
                    KeyBinding kb = capturing;
                    int alt = captureAlt;
                    cancelCapture();
                    if (alt == ALT_MAIN) {
                        BindManager.setExtras(kb, new ArrayList<Integer>());
                        bind(kb, 0);
                    } else {
                        removeAlt(kb, alt);
                    }
                } else {
                    capturePress(key);
                }
            } else {
                captureRelease(key);
            }
            return;
        }
        super.handleKeyboardInput();
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) {
        if (capturing != null && state >= 0) {
            captureRelease(-100 + state);
            return;
        }
        super.mouseReleased(mx, my, state);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) return;
        int dir = wheel > 0 ? -1 : 1;
        int mx = Mouse.getEventX() * width / mc.displayWidth;
        if (dropOpen) {
            int maxDrop = Math.max(0, dropChoices.size() - DROP_MAX);
            dropScroll = Math.max(0, Math.min(maxDrop, dropScroll + dir));
            return;
        }
        if (mx < SIDEBAR) {
            int max = Math.max(0, side.size() - sideVisible());
            sideScroll = Math.max(0, Math.min(max, sideScroll + dir));
            return;
        }
        setScroll(scroll + dir * 2);
    }
}
