package caldoris.palette;

import caldoris.palette.core.Presets;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PresetsScreen extends Screen {
    private static final int LIST_W = 200;
    private static final int PAD = 8;
    private static final int ITEM_H = 28;
    private static final int LIST_TOP = 56;
    private static final int FOOT = 38;
    private static final int SB_W = 6;
    private static final String[] SECTIONS = {"settings", "keys"};

    private final Screen parent;
    private final List<String> names = new ArrayList<>();
    private final Map<String, String> details = new HashMap<>();
    private final boolean[] on = {true, true};
    private final Button[] toggles = new Button[2];
    private int scroll;
    private int selected = -1;
    private int visibleItems;
    private boolean dragging;
    private JsonObject data;
    private EditBox nameBox;
    private Button apply;
    private Button copy;
    private Button delete;
    private String status = "";
    private long deleteArmed;

    public PresetsScreen(Screen parent) {
        super(Component.translatable("palette.presets"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int rightX = LIST_W + PAD;
        int rightW = this.width - rightX - PAD;
        int half = (rightW - 4) / 2;

        nameBox = new EditBox(this.font, rightX, 28, rightW, 20, Component.translatable("palette.presets.name"));
        nameBox.setHint(Component.translatable("palette.presets.name"));
        nameBox.setMaxLength(48);
        addRenderableWidget(nameBox);

        for (int i = 0; i < 2; i++) {
            final int index = i;
            toggles[i] = addRenderableWidget(Button.builder(toggleLabel(i), b -> {
                on[index] = !on[index];
                toggles[index].setMessage(toggleLabel(index));
            }).bounds(rightX + i * (half + 4), 54, half, 20).build());
        }

        addRenderableWidget(Button.builder(Component.translatable("palette.presets.save"), b -> saveCurrent())
                .bounds(rightX, 82, rightW, 20).build());

        delete = addRenderableWidget(Button.builder(Component.translatable("palette.presets.delete"), b -> deleteSelected())
                .bounds(rightX, this.height - 52, half, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("palette.presets.paste"), b -> pasteFromClipboard())
                .bounds(rightX + half + 4, this.height - 52, half, 20).build());
        apply = addRenderableWidget(Button.builder(Component.translatable("palette.presets.apply"), b -> applySelected())
                .bounds(rightX, this.height - 28, half, 20).build());
        copy = addRenderableWidget(Button.builder(Component.translatable("palette.presets.copy"), b -> copySelected())
                .bounds(rightX + half + 4, this.height - 28, half, 20).build());

        int leftHalf = (LIST_W - PAD * 2 - 4) / 2;
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(PAD, this.height - 28, leftHalf, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("palette.presets.folder"), b -> openFolder())
                .bounds(PAD + leftHalf + 4, this.height - 28, leftHalf, 20).build());

        refreshList(selected >= 0 && selected < names.size() ? names.get(selected) : null);
    }

    private Component toggleLabel(int i) {
        return Component.translatable("palette.presets.section." + SECTIONS[i])
                .append(": ").append(Component.translatable(on[i] ? "options.on" : "options.off"));
    }

    private int listH() {
        return this.height - FOOT - LIST_TOP;
    }

    private void refreshList(String keep) {
        names.clear();
        names.addAll(Presets.names());
        details.clear();
        for (String n : names) {
            try {
                JsonObject p = Presets.read(n);
                details.put(n, Presets.string(p, "game") + "  -  " + summary(p));
            } catch (IOException | RuntimeException e) {
                details.put(n, "?");
            }
        }
        visibleItems = Math.max(1, listH() / ITEM_H);
        selected = keep == null ? -1 : names.indexOf(keep);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, names.size() - visibleItems)));
        loadSelected();
    }

    private static String summary(JsonObject p) {
        return Component.translatable("palette.presets.summary", Presets.count(p, "options"), Presets.count(p, "keys")).getString();
    }

    private void loadSelected() {
        data = null;
        if (selected >= 0 && selected < names.size()) {
            try {
                data = Presets.read(names.get(selected));
            } catch (IOException | RuntimeException e) {
                data = null;
            }
        }
        deleteArmed = 0;
        delete.setMessage(Component.translatable("palette.presets.delete"));
    }

    private void select(int index) {
        selected = index;
        loadSelected();
        if (data != null) nameBox.setValue(names.get(index));
    }

    private void saveCurrent() {
        String name = Presets.clean(nameBox.getValue().trim().isEmpty() ? "" : nameBox.getValue());
        if (nameBox.getValue().trim().isEmpty()) {
            status = Component.translatable("palette.presets.noname").getString();
            return;
        }
        if (!(on[0] || on[1])) {
            status = Component.translatable("palette.presets.nosections").getString();
            return;
        }
        try {
            JsonObject preset = PresetData.capture(name, on[0], on[1]);
            Presets.write(name, preset);
            refreshList(name);
            status = Component.translatable("palette.presets.saved", name, summary(preset)).getString();
            if (on[0] && Presets.count(preset, "options") == 0) status += " " + Component.translatable("palette.presets.noopts").getString();
        } catch (IOException | RuntimeException e) {
            status = Component.translatable("palette.presets.failed", String.valueOf(e.getMessage())).getString();
        }
    }

    private void applySelected() {
        if (data == null) return;
        if (Presets.adapt(data, PresetData.FAMILY) == null) {
            status = Component.translatable("palette.presets.wrongfamily", Presets.string(data, "family")).getString();
            return;
        }
        PresetData.Result r = PresetData.apply(data, on[0], on[1]);
        status = Component.translatable("palette.presets.applied", names.get(selected), r.changed(), r.same(), r.skipped()).getString();
    }

    private void copySelected() {
        if (data == null) return;
        status = Component.translatable(Clip.set(Presets.toText(data)) ? "palette.presets.copied" : "palette.presets.noclipboard").getString();
    }

    private void pasteFromClipboard() {
        JsonObject pasted = Presets.parse(Clip.get());
        if (pasted == null) {
            status = Component.translatable("palette.presets.nopreset").getString();
            return;
        }
        String base = Presets.string(pasted, "name");
        String name = Presets.unique(base.isEmpty() ? "Imported" : base);
        pasted.addProperty("name", name);
        try {
            Presets.write(name, pasted);
            refreshList(name);
            status = Component.translatable("palette.presets.imported", name).getString();
        } catch (IOException | RuntimeException e) {
            status = Component.translatable("palette.presets.failed", String.valueOf(e.getMessage())).getString();
        }
    }

    private void deleteSelected() {
        if (data == null || selected < 0) return;
        long now = System.currentTimeMillis();
        if (deleteArmed == 0 || now - deleteArmed > 3000) {
            deleteArmed = now;
            delete.setMessage(Component.translatable("palette.presets.delete.confirm"));
            return;
        }
        String name = names.get(selected);
        Presets.delete(name);
        refreshList(null);
        status = Component.translatable("palette.presets.deleted", name).getString();
    }

    private void openFolder() {
        try {
            Files.createDirectories(Presets.dir());
        } catch (IOException ignored) {
        }
        Links.openFolder(Presets.dir());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        boolean has = data != null;
        apply.active = has;
        copy.active = has;
        delete.active = has;
        if (deleteArmed != 0 && System.currentTimeMillis() - deleteArmed > 3000) {
            deleteArmed = 0;
            delete.setMessage(Component.translatable("palette.presets.delete"));
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        if (dragging) {
            if (Gfx.leftDown()) scroll = Gfx.scrollFromMouse(mouseY, LIST_TOP, listH(), visibleItems, names.size());
            else dragging = false;
        }

        Gfx.centered(g, this.font, Component.translatable("palette.presets").getString(), this.width / 2, 10, Gfx.WHITE);

        int listX1 = LIST_W - SB_W - 2;
        Gfx.listPanel(g, PAD, LIST_TOP, listX1, LIST_TOP + listH());
        Gfx.divider(g, 0, this.width, LIST_TOP - 4, true);
        Gfx.divider(g, 0, this.width, this.height - FOOT + 4, false);

        if (names.isEmpty()) {
            int y = LIST_TOP + 8;
            for (String line : Gfx.wrap(this.font, Component.translatable("palette.presets.empty").getString(), listX1 - PAD - 12)) {
                Gfx.text(g, this.font, line, PAD + 6, y, Gfx.GRAY);
                y += 11;
            }
        }
        for (int i = 0; i < visibleItems; i++) {
            int idx = scroll + i;
            if (idx >= names.size()) break;
            String n = names.get(idx);
            int y = LIST_TOP + 1 + i * ITEM_H;
            Gfx.selection(g, PAD + 1, y, listX1 - 1, y + ITEM_H, idx == selected, Gfx.in(mouseX, mouseY, PAD, y, listX1 - PAD, ITEM_H));
            Gfx.text(g, this.font, Gfx.ellipsize(this.font, n, listX1 - PAD - 12), PAD + 6, y + 5, Gfx.WHITE);
            Gfx.text(g, this.font, Gfx.ellipsize(this.font, details.getOrDefault(n, ""), listX1 - PAD - 12), PAD + 6, y + 16, 0xFF8A8A8A);
        }
        Gfx.scrollbar(g, LIST_W - SB_W, LIST_TOP, SB_W, listH(), scroll, visibleItems, names.size());

        int rx = LIST_W + PAD;
        int rw = this.width - rx - PAD;
        int y = 110;
        if (data != null) {
            Gfx.text(g, this.font, Gfx.ellipsize(this.font, Presets.string(data, "name"), rw), rx, y, Gfx.WHITE);
            y += 12;
            String made = Component.translatable("palette.presets.made", Presets.string(data, "game"), Presets.string(data, "family"), Presets.string(data, "created").length() >= 10 ? Presets.string(data, "created").substring(0, 10) : "").getString();
            Gfx.text(g, this.font, Gfx.ellipsize(this.font, made, rw), rx, y, Gfx.GRAY);
            y += 12;
            Gfx.text(g, this.font, Gfx.ellipsize(this.font, summary(data), rw), rx, y, Gfx.GRAY);
            y += 16;
        }
        for (String line : Gfx.wrap(this.font, Component.translatable("palette.presets.help").getString(), rw)) {
            if (y > this.height - FOOT - 50) break;
            Gfx.text(g, this.font, line, rx, y, 0xFF8A8A8A);
            y += 11;
        }

        if (!status.isEmpty()) {
            List<String> lines = Gfx.wrap(this.font, status, rw);
            int sy = this.height - 58 - 11 * lines.size();
            for (String line : lines) {
                Gfx.text(g, this.font, line, rx, sy, 0xFF55FF55);
                sy += 11;
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (Input.isLeft(event.button())) {
            if (Gfx.in(mx, my, LIST_W - SB_W, LIST_TOP, SB_W, listH())) {
                scroll = Gfx.scrollFromMouse(my, LIST_TOP, listH(), visibleItems, names.size());
                dragging = true;
                return true;
            }
            int listX1 = LIST_W - SB_W - 2;
            if (Gfx.in(mx, my, PAD, LIST_TOP, listX1 - PAD, visibleItems * ITEM_H)) {
                int idx = scroll + (int) ((my - LIST_TOP - 1) / ITEM_H);
                if (idx >= 0 && idx < names.size()) {
                    select(idx);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (mx < LIST_W) {
            scroll = Math.max(0, Math.min(Math.max(0, names.size() - visibleItems), scroll - (int) Math.signum(vertical)));
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public void onClose() {
        ScreenOpener.open(Minecraft.getInstance(), parent);
    }
}
