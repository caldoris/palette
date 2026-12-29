package caldoris.palette;

import caldoris.palette.core.Updates;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ModListScreen extends GuiScreen {
    private static final int LIST_W = 200;
    private static final int PAD = 8;
    private static final int ITEM_H = 28;
    private static final int LIST_TOP = 56;
    private static final int FOOT = 38;
    private static final int SB_W = 6;
    private static final int GREEN = 0xFF55FF55;

    private static final int ID_BACK = 1;
    private static final int ID_FOLDER = 2;
    private static final int ID_FILTER = 3;
    private static final int ID_UPDATE_ALL = 4;
    private static final int ID_WEBSITE = 5;
    private static final int ID_ISSUES = 6;
    private static final int ID_OPEN = 7;
    private static final int ID_UPDATE = 8;

    private final GuiScreen parent;
    private final List<ModEntry> mods = ModEntry.all();
    private final List<ModEntry> shown = new ArrayList<ModEntry>();
    private String query = "";
    private String lastQuery = "";
    private int filterMode = 0;
    private int scroll = 0;
    private int selected = -1;
    private boolean dragging = false;
    private int visibleItems;
    private long lastClickTime = 0;
    private int lastClickIndex = -1;
    private GuiTextField search;
    private GuiButton open;
    private GuiButton filter;
    private GuiButton updateAll;
    private GuiButton update;
    private GuiButton website;
    private GuiButton issues;

    public ModListScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        int rightX = LIST_W + PAD;
        int rightW = width - rightX - PAD;

        search = new GuiTextField(9100, fontRendererObj, PAD, 28, LIST_W - PAD * 2 - SB_W, 20);
        search.setMaxStringLength(64);
        search.setText(query);

        int allW = Math.min(150, rightW / 2);
        filter = new GuiButton(ID_FILTER, rightX, 28, Math.max(80, rightW - allW - 4), 20, filterLabel());
        updateAll = new GuiButton(ID_UPDATE_ALL, width - PAD - allW, 28, allW, 20, "");
        int btnW = Math.min(96, (rightW - 4) / 2);
        website = new GuiButton(ID_WEBSITE, rightX, LIST_TOP + 56, btnW, 20, Lang.get("palette.hub.website"));
        issues = new GuiButton(ID_ISSUES, rightX + btnW + 4, LIST_TOP + 56, btnW, 20, Lang.get("palette.hub.issues"));
        int bottomW = Math.min(170, (rightW - 4) / 2);
        open = new GuiButton(ID_OPEN, rightX, height - 28, bottomW, 20, Lang.get("palette.open_settings"));
        update = new GuiButton(ID_UPDATE, rightX + bottomW + 4, height - 28, bottomW, 20, Lang.get("palette.hub.update"));
        int half = (LIST_W - PAD * 2 - 4) / 2;
        buttonList.add(filter);
        buttonList.add(updateAll);
        buttonList.add(website);
        buttonList.add(issues);
        buttonList.add(open);
        buttonList.add(update);
        buttonList.add(new GuiButton(ID_BACK, PAD, height - 28, half, 20, Lang.get("gui.back")));
        buttonList.add(new GuiButton(ID_FOLDER, PAD + half + 4, height - 28, half, 20, Lang.get("palette.hub.modsfolder")));

        refilter();
        if (!Updates.hasChecked() && !Updates.isChecking()) Updates.checkAll(mods);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    private String filterLabel() {
        return Lang.get(filterMode == 1 ? "palette.hub.filter.with" : filterMode == 2 ? "palette.hub.filter.updates" : "palette.hub.filter.all");
    }

    private int listH() {
        return height - FOOT - LIST_TOP;
    }

    private ModEntry current() {
        return selected >= 0 && selected < shown.size() ? shown.get(selected) : null;
    }

    private void refilter() {
        shown.clear();
        for (ModEntry e : mods) {
            if (filterMode == 1 && !e.hasSettings) continue;
            if (filterMode == 2 && Updates.info(e.id).state != Updates.State.AVAILABLE) continue;
            if (query.isEmpty() || e.name.toLowerCase(Locale.ROOT).contains(query) || e.id.toLowerCase(Locale.ROOT).contains(query)) shown.add(e);
        }
        visibleItems = Math.max(1, listH() / ITEM_H);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, shown.size() - visibleItems)));
        if (selected >= shown.size()) selected = -1;
        if (selected < 0 && !shown.isEmpty()) selected = 0;
    }

    private void refreshButtons() {
        ModEntry e = current();
        open.enabled = e != null && e.hasSettings;
        website.enabled = e != null && e.url != null;
        issues.enabled = e != null && e.issues != null;
        Updates.State st = e == null ? Updates.State.UNKNOWN : Updates.info(e.id).state;
        update.enabled = st == Updates.State.AVAILABLE;
        update.displayString = Lang.get(st == Updates.State.DOWNLOADING ? "palette.hub.downloading"
                : st == Updates.State.DOWNLOADED ? "palette.hub.restart" : "palette.hub.update");
        if (Updates.isChecking()) {
            updateAll.enabled = false;
            updateAll.displayString = Lang.get("palette.hub.checking");
        } else if (Updates.availableCount() > 0) {
            updateAll.enabled = true;
            updateAll.displayString = Lang.get("palette.hub.updateall", Updates.availableCount());
        } else {
            updateAll.enabled = true;
            updateAll.displayString = Lang.get("palette.hub.check");
        }
    }

    private void browse(String url) {
        if (url == null) return;
        try {
            Desktop.getDesktop().browse(new URI(url));
        } catch (Exception e) {
            setClipboardString(url);
        }
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
        if (!search.getText().equals(lastQuery)) {
            lastQuery = search.getText();
            query = lastQuery.trim().toLowerCase(Locale.ROOT);
            scroll = 0;
            selected = -1;
            refilter();
        }
    }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        switch (b.id) {
            case ID_BACK:
                mc.displayGuiScreen(parent);
                break;
            case ID_FOLDER:
                try {
                    File mods = new File(mc.mcDataDir, "mods");
                    mods.mkdirs();
                    Desktop.getDesktop().open(mods);
                } catch (Exception ignored) {
                }
                break;
            case ID_FILTER:
                filterMode = (filterMode + 1) % 3;
                filter.displayString = filterLabel();
                scroll = 0;
                selected = -1;
                refilter();
                break;
            case ID_UPDATE_ALL:
                if (Updates.availableCount() > 0) Updates.updateAll(mods);
                else Updates.checkAll(mods);
                break;
            case ID_WEBSITE:
                if (current() != null) browse(current().url);
                break;
            case ID_ISSUES:
                if (current() != null) browse(current().issues);
                break;
            case ID_OPEN:
                openSelected();
                break;
            case ID_UPDATE:
                if (current() != null) Updates.update(current());
                break;
            default:
                break;
        }
    }

    private void openSelected() {
        ModEntry e = current();
        if (e == null || !e.hasSettings) return;
        GuiScreen s = e.settingsScreen(this);
        if (s != null) mc.displayGuiScreen(s);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        refreshButtons();
        if (dragging) {
            if (Gfx.leftDown()) scroll = Gfx.scrollFromMouse(mouseY, LIST_TOP, listH(), visibleItems, shown.size());
            else dragging = false;
        }

        Gfx.centered(fontRendererObj, Lang.get("palette.hub"), width / 2, 10, Gfx.WHITE);
        int listX1 = LIST_W - SB_W - 2;
        Gfx.listPanel(PAD, LIST_TOP, listX1, LIST_TOP + listH());
        Gfx.divider(0, width, LIST_TOP - 4, true);
        Gfx.divider(0, width, height - FOOT + 4, false);

        for (int i = 0; i < visibleItems; i++) {
            int idx = scroll + i;
            if (idx >= shown.size()) break;
            ModEntry e = shown.get(idx);
            int y = LIST_TOP + 1 + i * ITEM_H;
            Gfx.selection(PAD + 1, y, listX1 - 1, y + ITEM_H, idx == selected, Gfx.in(mouseX, mouseY, PAD, y, listX1 - PAD, ITEM_H));
            ModIcons.drawTile(mc, fontRendererObj, e, PAD + 5, y + 3, ITEM_H - 6);
            boolean upd = Updates.info(e.id).state == Updates.State.AVAILABLE;
            int textMax = listX1 - PAD - ITEM_H - 12 - (upd ? 14 : 0);
            boolean hasAuthors = !e.authors.isEmpty();
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, e.name, textMax), PAD + ITEM_H + 6,
                    hasAuthors ? y + 5 : y + (ITEM_H - 8) / 2, e.hasSettings ? Gfx.WHITE : Gfx.GRAY);
            if (hasAuthors) {
                Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, "by " + e.authors, textMax), PAD + ITEM_H + 6, y + 16, 0xFF8A8A8A);
            }
            if (upd) Gfx.text(fontRendererObj, "^", listX1 - 12, y + (ITEM_H - 8) / 2, GREEN);
        }
        Gfx.scrollbar(LIST_W - SB_W, LIST_TOP, SB_W, listH(), scroll, visibleItems, shown.size());

        int rx = LIST_W + PAD;
        ModEntry e = current();
        if (e != null) {
            ModIcons.drawTile(mc, fontRendererObj, e, rx, LIST_TOP + 2, 48);
            int textW = width - rx - 56 - PAD;
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, e.name, textW), rx + 56, LIST_TOP + 10, Gfx.WHITE);
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, e.version + "  -  " + e.id, textW), rx + 56, LIST_TOP + 24, Gfx.GRAY);
            if (!e.authors.isEmpty()) Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, "by " + e.authors, textW), rx + 56, LIST_TOP + 38, Gfx.GRAY);

            int y = LIST_TOP + 86;
            for (Object line : fontRendererObj.listFormattedStringToWidth(e.description, width - rx - PAD)) {
                if (y > height - FOOT - 36) break;
                Gfx.text(fontRendererObj, (String) line, rx, y, Gfx.WHITE);
                y += 11;
            }

            Updates.Info info = Updates.info(e.id);
            String status = info.state == Updates.State.CHECKING ? Lang.get("palette.hub.checking") : info.state == Updates.State.UNKNOWN ? "" : info.message;
            if (!e.hasSettings) status = Lang.get("palette.hub.nosettings") + (status.isEmpty() ? "" : "  " + status);
            if (!status.isEmpty()) {
                int color = info.state == Updates.State.AVAILABLE || info.state == Updates.State.DOWNLOADED ? GREEN : Gfx.GRAY;
                List lines = fontRendererObj.listFormattedStringToWidth(status, width - rx - PAD);
                int ly = height - FOOT - 12 - 11 * (lines.size() - 1);
                for (Object line : lines) {
                    Gfx.text(fontRendererObj, (String) line, rx, ly, color);
                    ly += 11;
                }
            }
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
        search.drawTextBox();
        if (search.getText().isEmpty() && !search.isFocused()) Gfx.text(fontRendererObj, Lang.get("palette.search"), PAD + 4, 34, 0xFF707070);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn == 0) {
            if (Gfx.in(mx, my, LIST_W - SB_W, LIST_TOP, SB_W, listH())) {
                scroll = Gfx.scrollFromMouse(my, LIST_TOP, listH(), visibleItems, shown.size());
                dragging = true;
                return;
            }
            int listX1 = LIST_W - SB_W - 2;
            if (Gfx.in(mx, my, PAD, LIST_TOP, listX1 - PAD, visibleItems * ITEM_H)) {
                int idx = scroll + (my - LIST_TOP - 1) / ITEM_H;
                if (idx >= 0 && idx < shown.size()) {
                    long now = System.currentTimeMillis();
                    boolean twice = idx == lastClickIndex && now - lastClickTime < 400;
                    selected = idx;
                    lastClickIndex = idx;
                    lastClickTime = now;
                    if (twice) openSelected();
                    return;
                }
            }
        }
        search.mouseClicked(mx, my, btn);
        super.mouseClicked(mx, my, btn);
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (search.isFocused() && key != Keyboard.KEY_ESCAPE) {
            search.textboxKeyTyped(c, key);
            return;
        }
        if (key == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }
        super.keyTyped(c, key);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) return;
        int mx = Mouse.getEventX() * width / mc.displayWidth;
        if (mx < LIST_W) scroll = Math.max(0, Math.min(Math.max(0, shown.size() - visibleItems), scroll + (wheel > 0 ? -1 : 1)));
    }
}
