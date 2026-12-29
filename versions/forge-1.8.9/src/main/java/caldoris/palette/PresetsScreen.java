package caldoris.palette;

import caldoris.palette.core.Presets;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PresetsScreen extends GuiScreen {
    private static final int LIST_W = 200;
    private static final int PAD = 8;
    private static final int ITEM_H = 28;
    private static final int LIST_TOP = 56;
    private static final int FOOT = 38;
    private static final int SB_W = 6;
    private static final String[] SECTIONS = {"settings", "keys"};
    private static final int MAX_BUTTON = 300;

    private static final int ID_BACK = 1;
    private static final int ID_FOLDER = 2;
    private static final int ID_TOGGLE = 10;
    private static final int ID_SAVE = 14;
    private static final int ID_DELETE = 15;
    private static final int ID_PASTE = 16;
    private static final int ID_APPLY = 17;
    private static final int ID_COPY = 18;

    private final GuiScreen parent;
    private final List<String> names = new ArrayList<String>();
    private final Map<String, String> details = new HashMap<String, String>();
    private final boolean[] on = {true, true};
    private final GuiButton[] toggles = new GuiButton[2];
    private int scroll;
    private int selected = -1;
    private int visibleItems;
    private boolean dragging;
    private JsonObject data;
    private GuiTextField nameBox;
    private String nameText = "";
    private GuiButton apply;
    private GuiButton copy;
    private GuiButton delete;
    private String status = "";
    private long deleteArmed;

    public PresetsScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        int rightX = LIST_W + PAD;
        int rightW = width - rightX - PAD;
        int half = Math.min(MAX_BUTTON, (rightW - 4) / 2);

        nameBox = new GuiTextField(9200, fontRendererObj, rightX, 28, rightW, 20);
        nameBox.setMaxStringLength(48);
        nameBox.setText(nameText);

        for (int i = 0; i < 2; i++) {
            toggles[i] = new GuiButton(ID_TOGGLE + i, rightX + i * (half + 4), 54, half, 20, toggleLabel(i));
            buttonList.add(toggles[i]);
        }
        buttonList.add(new GuiButton(ID_SAVE, rightX, 82, Math.min(rightW, MAX_BUTTON), 20, Lang.get("palette.presets.save")));
        delete = new GuiButton(ID_DELETE, rightX, height - 52, half, 20, Lang.get("palette.presets.delete"));
        buttonList.add(delete);
        buttonList.add(new GuiButton(ID_PASTE, rightX + half + 4, height - 52, half, 20, Lang.get("palette.presets.paste")));
        apply = new GuiButton(ID_APPLY, rightX, height - 28, half, 20, Lang.get("palette.presets.apply"));
        copy = new GuiButton(ID_COPY, rightX + half + 4, height - 28, half, 20, Lang.get("palette.presets.copy"));
        buttonList.add(apply);
        buttonList.add(copy);
        int leftHalf = (LIST_W - PAD * 2 - 4) / 2;
        buttonList.add(new GuiButton(ID_BACK, PAD, height - 28, leftHalf, 20, Lang.get("gui.back")));
        buttonList.add(new GuiButton(ID_FOLDER, PAD + leftHalf + 4, height - 28, leftHalf, 20, Lang.get("palette.presets.folder")));

        refreshList(selected >= 0 && selected < names.size() ? names.get(selected) : null);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    private String toggleLabel(int i) {
        return Lang.get("palette.presets.section." + SECTIONS[i]) + ": " + Lang.get(on[i] ? "options.on" : "options.off");
    }

    private int listH() {
        return height - FOOT - LIST_TOP;
    }

    private static String summary(JsonObject p) {
        return Lang.get("palette.presets.summary", Presets.count(p, "options"), Presets.count(p, "keys"));
    }

    private void refreshList(String keep) {
        names.clear();
        names.addAll(Presets.names());
        details.clear();
        for (String n : names) {
            try {
                JsonObject p = Presets.read(n);
                details.put(n, Presets.string(p, "game") + "  -  " + summary(p));
            } catch (IOException e) {
                details.put(n, "?");
            } catch (RuntimeException e) {
                details.put(n, "?");
            }
        }
        visibleItems = Math.max(1, listH() / ITEM_H);
        selected = keep == null ? -1 : names.indexOf(keep);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, names.size() - visibleItems)));
        loadSelected();
    }

    private void loadSelected() {
        data = null;
        if (selected >= 0 && selected < names.size()) {
            try {
                data = Presets.read(names.get(selected));
            } catch (IOException e) {
                data = null;
            } catch (RuntimeException e) {
                data = null;
            }
        }
        deleteArmed = 0;
        if (delete != null) delete.displayString = Lang.get("palette.presets.delete");
    }

    private void select(int index) {
        selected = index;
        loadSelected();
        if (data != null) nameBox.setText(names.get(index));
    }

    private void saveCurrent() {
        if (nameBox.getText().trim().isEmpty()) {
            status = Lang.get("palette.presets.noname");
            return;
        }
        if (!(on[0] || on[1])) {
            status = Lang.get("palette.presets.nosections");
            return;
        }
        String name = Presets.clean(nameBox.getText());
        try {
            JsonObject preset = PresetData.capture(name, on[0], on[1]);
            Presets.write(name, preset);
            refreshList(name);
            status = Lang.get("palette.presets.saved", name, summary(preset));
        } catch (IOException e) {
            status = Lang.get("palette.presets.failed", String.valueOf(e.getMessage()));
        } catch (RuntimeException e) {
            status = Lang.get("palette.presets.failed", String.valueOf(e.getMessage()));
        }
    }

    private void applySelected() {
        if (data == null) return;
        if (Presets.adapt(data, PresetData.FAMILY) == null) {
            status = Lang.get("palette.presets.wrongfamily", Presets.string(data, "family"));
            return;
        }
        try {
            PresetData.Result r = PresetData.apply(data, on[0], on[1]);
            status = Lang.get("palette.presets.applied", names.get(selected), r.changed, r.same, r.skipped);
        } catch (IOException e) {
            status = Lang.get("palette.presets.failed", String.valueOf(e.getMessage()));
        } catch (RuntimeException e) {
            status = Lang.get("palette.presets.failed", String.valueOf(e.getMessage()));
        }
    }

    private void copySelected() {
        if (data == null) return;
        try {
            setClipboardString(Presets.toText(data));
            status = Lang.get("palette.presets.copied");
        } catch (RuntimeException e) {
            status = Lang.get("palette.presets.noclipboard");
        }
    }

    private void pasteFromClipboard() {
        JsonObject pasted = Presets.parse(getClipboardString());
        if (pasted == null) {
            status = Lang.get("palette.presets.nopreset");
            return;
        }
        String base = Presets.string(pasted, "name");
        String name = Presets.unique(base.isEmpty() ? "Imported" : base);
        pasted.addProperty("name", name);
        try {
            Presets.write(name, pasted);
            refreshList(name);
            status = Lang.get("palette.presets.imported", name);
        } catch (IOException e) {
            status = Lang.get("palette.presets.failed", String.valueOf(e.getMessage()));
        } catch (RuntimeException e) {
            status = Lang.get("palette.presets.failed", String.valueOf(e.getMessage()));
        }
    }

    private void deleteSelected() {
        if (data == null || selected < 0) return;
        long now = System.currentTimeMillis();
        if (deleteArmed == 0 || now - deleteArmed > 3000) {
            deleteArmed = now;
            delete.displayString = Lang.get("palette.presets.delete.confirm");
            return;
        }
        String name = names.get(selected);
        Presets.delete(name);
        refreshList(null);
        status = Lang.get("palette.presets.deleted", name);
    }

    private void openFolder() {
        try {
            Files.createDirectories(Presets.dir());
            Desktop.getDesktop().open(Presets.dir().toFile());
        } catch (IOException e) {
        } catch (RuntimeException e) {
        }
    }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        if (b.id >= ID_TOGGLE && b.id < ID_TOGGLE + 2) {
            int i = b.id - ID_TOGGLE;
            on[i] = !on[i];
            toggles[i].displayString = toggleLabel(i);
            return;
        }
        switch (b.id) {
            case ID_BACK:
                mc.displayGuiScreen(parent);
                break;
            case ID_FOLDER:
                openFolder();
                break;
            case ID_SAVE:
                saveCurrent();
                break;
            case ID_DELETE:
                deleteSelected();
                break;
            case ID_PASTE:
                pasteFromClipboard();
                break;
            case ID_APPLY:
                applySelected();
                break;
            case ID_COPY:
                copySelected();
                break;
            default:
                break;
        }
    }

    @Override
    public void updateScreen() {
        nameBox.updateCursorCounter();
        nameText = nameBox.getText();
        if (deleteArmed != 0 && System.currentTimeMillis() - deleteArmed > 3000) {
            deleteArmed = 0;
            delete.displayString = Lang.get("palette.presets.delete");
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        ScaledResolution scaled = new ScaledResolution(mc);
        if (scaled.getScaledWidth() != width || scaled.getScaledHeight() != height) {
            setWorldAndResolution(mc, scaled.getScaledWidth(), scaled.getScaledHeight());
        }
        drawDefaultBackground();
        boolean has = data != null;
        apply.enabled = has;
        copy.enabled = has;
        delete.enabled = has;
        if (dragging) {
            if (Gfx.leftDown()) scroll = Gfx.scrollFromMouse(mouseY, LIST_TOP, listH(), visibleItems, names.size());
            else dragging = false;
        }

        Gfx.centered(fontRendererObj, Lang.get("palette.presets"), width / 2, 10, Gfx.WHITE);
        int listX1 = LIST_W - SB_W - 2;
        Gfx.listPanel(PAD, LIST_TOP, listX1, LIST_TOP + listH());
        Gfx.divider(0, width, LIST_TOP - 4, true);
        Gfx.divider(0, width, height - FOOT + 4, false);

        if (names.isEmpty()) {
            int y = LIST_TOP + 8;
            for (Object line : fontRendererObj.listFormattedStringToWidth(Lang.get("palette.presets.empty"), listX1 - PAD - 12)) {
                Gfx.text(fontRendererObj, String.valueOf(line), PAD + 6, y, Gfx.GRAY);
                y += 11;
            }
        }
        for (int i = 0; i < visibleItems; i++) {
            int idx = scroll + i;
            if (idx >= names.size()) break;
            String n = names.get(idx);
            int y = LIST_TOP + 1 + i * ITEM_H;
            Gfx.selection(PAD + 1, y, listX1 - 1, y + ITEM_H, idx == selected, Gfx.in(mouseX, mouseY, PAD, y, listX1 - PAD, ITEM_H));
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, n, listX1 - PAD - 12), PAD + 6, y + 5, Gfx.WHITE);
            String d = details.containsKey(n) ? details.get(n) : "";
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, d, listX1 - PAD - 12), PAD + 6, y + 16, 0xFF8A8A8A);
        }
        Gfx.scrollbar(LIST_W - SB_W, LIST_TOP, SB_W, listH(), scroll, visibleItems, names.size());

        int rx = LIST_W + PAD;
        int rw = width - rx - PAD;
        int y = 110;
        if (data != null) {
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, Presets.string(data, "name"), rw), rx, y, Gfx.WHITE);
            y += 12;
            String created = Presets.string(data, "created");
            String made = Lang.get("palette.presets.made", Presets.string(data, "game"), Presets.string(data, "family"), created.length() >= 10 ? created.substring(0, 10) : "");
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, made, rw), rx, y, Gfx.GRAY);
            y += 12;
            Gfx.text(fontRendererObj, Gfx.ellipsize(fontRendererObj, summary(data), rw), rx, y, Gfx.GRAY);
            y += 16;
        }
        for (Object line : fontRendererObj.listFormattedStringToWidth(Lang.get("palette.presets.help"), rw)) {
            if (y > height - FOOT - 50) break;
            Gfx.text(fontRendererObj, String.valueOf(line), rx, y, 0xFF8A8A8A);
            y += 11;
        }
        if (!status.isEmpty()) {
            List<?> lines = fontRendererObj.listFormattedStringToWidth(status, rw);
            int sy = height - 58 - 11 * lines.size();
            for (Object line : lines) {
                Gfx.text(fontRendererObj, String.valueOf(line), rx, sy, 0xFF55FF55);
                sy += 11;
            }
        }

        nameBox.drawTextBox();
        if (nameBox.getText().isEmpty() && !nameBox.isFocused()) {
            Gfx.text(fontRendererObj, Lang.get("palette.presets.name"), nameBox.xPosition + 4, nameBox.yPosition + 6, 0xFF707070);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn == 0) {
            if (Gfx.in(mx, my, LIST_W - SB_W, LIST_TOP, SB_W, listH())) {
                scroll = Gfx.scrollFromMouse(my, LIST_TOP, listH(), visibleItems, names.size());
                dragging = true;
                return;
            }
            int listX1 = LIST_W - SB_W - 2;
            if (Gfx.in(mx, my, PAD, LIST_TOP, listX1 - PAD, visibleItems * ITEM_H)) {
                int idx = scroll + (my - LIST_TOP - 1) / ITEM_H;
                if (idx >= 0 && idx < names.size()) {
                    select(idx);
                    return;
                }
            }
        }
        nameBox.mouseClicked(mx, my, btn);
        super.mouseClicked(mx, my, btn);
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (nameBox.isFocused() && key != Keyboard.KEY_ESCAPE) {
            nameBox.textboxKeyTyped(c, key);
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
        if (mx < LIST_W) scroll = Math.max(0, Math.min(Math.max(0, names.size() - visibleItems), scroll + (wheel > 0 ? -1 : 1)));
    }
}
