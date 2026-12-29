package caldoris.palette;

import caldoris.palette.core.Updates;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ModSettingsScreen extends Screen {
    private static final int LIST_W = 200;
    private static final int PAD = 8;
    private static final int ITEM_H = 28;
    private static final int LIST_TOP = 56;
    private static final int FOOT = 38;
    private static final int SB_W = 6;
    private static final int GREEN = 0xFF55FF55;

    private final Screen parent;
    private final List<ModConfigs.Entry> shown = new ArrayList<>();
    private String query = "";
    private int filterMode = 0;
    private int scroll = 0;
    private int selected = -1;
    private boolean dragging = false;
    private int visibleItems;
    private long lastClickTime = 0;
    private int lastClickIndex = -1;
    private EditBox search;
    private Button open;
    private Button filter;
    private Button updateAll;
    private Button update;
    private Button website;
    private Button issues;

    public ModSettingsScreen(Screen parent) {
        super(Component.translatable("palette.hub"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int rightX = LIST_W + PAD;
        int rightW = this.width - rightX - PAD;

        search = new EditBox(this.font, PAD, 28, LIST_W - PAD * 2 - SB_W, 20, Component.translatable("palette.search"));
        search.setHint(Component.translatable("palette.search"));
        search.setValue(query);
        search.setResponder(t -> {
            query = t.trim().toLowerCase(Locale.ROOT);
            scroll = 0;
            selected = -1;
            refilter();
        });
        addRenderableWidget(search);

        int allW = Math.min(150, rightW / 2);
        filter = addRenderableWidget(Button.builder(filterLabel(), b -> {
            filterMode = (filterMode + 1) % 3;
            filter.setMessage(filterLabel());
            scroll = 0;
            selected = -1;
            refilter();
        }).bounds(rightX, 28, Math.max(80, rightW - allW - 4), 20).build());
        updateAll = addRenderableWidget(Button.builder(Component.empty(), b -> {
            if (Updates.availableCount() > 0) Updates.updateAll(ModConfigs.all());
            else Updates.checkAll(ModConfigs.all());
        }).bounds(this.width - PAD - allW, 28, allW, 20).build());

        int btnW = Math.min(96, (rightW - 4) / 2);
        website = addRenderableWidget(Button.builder(Component.translatable("palette.hub.website"), b -> openLink("homepage"))
                .bounds(rightX, LIST_TOP + 56, btnW, 20).build());
        issues = addRenderableWidget(Button.builder(Component.translatable("palette.hub.issues"), b -> openLink("issues"))
                .bounds(rightX + btnW + 4, LIST_TOP + 56, btnW, 20).build());

        int bottomW = Math.min(170, (rightW - 4) / 2);
        open = addRenderableWidget(Button.builder(Component.translatable("palette.open_settings"), b -> openSelected())
                .bounds(rightX, this.height - 28, bottomW, 20).build());
        update = addRenderableWidget(Button.builder(Component.translatable("palette.hub.update"), b -> {
            ModConfigs.Entry e = current();
            if (e != null) Updates.update(e);
        }).bounds(rightX + bottomW + 4, this.height - 28, bottomW, 20).build());

        int half = (LIST_W - PAD * 2 - 4) / 2;
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(PAD, this.height - 28, half, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("palette.hub.modsfolder"), b ->
                Links.openFolder(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("mods")))
                .bounds(PAD + half + 4, this.height - 28, half, 20).build());

        refilter();
        if (!Updates.hasChecked() && !Updates.isChecking()) Updates.checkAll(ModConfigs.all());
    }

    private Component filterLabel() {
        return Component.translatable(switch (filterMode) {
            case 1 -> "palette.hub.filter.with";
            case 2 -> "palette.hub.filter.updates";
            default -> "palette.hub.filter.all";
        });
    }

    private int listH() {
        return this.height - FOOT - LIST_TOP;
    }

    private ModConfigs.Entry current() {
        return selected >= 0 && selected < shown.size() ? shown.get(selected) : null;
    }

    private void refilter() {
        shown.clear();
        for (ModConfigs.Entry e : ModConfigs.all()) {
            if (filterMode == 1 && !e.hasSettings()) continue;
            if (filterMode == 2 && Updates.info(e.id()).state != Updates.State.AVAILABLE) continue;
            if (query.isEmpty() || e.name().toLowerCase(Locale.ROOT).contains(query) || e.id().toLowerCase(Locale.ROOT).contains(query)) {
                shown.add(e);
            }
        }
        visibleItems = Math.max(1, listH() / ITEM_H);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, shown.size() - visibleItems)));
        if (selected >= shown.size()) selected = -1;
        if (selected < 0 && !shown.isEmpty()) selected = 0;
    }

    private void openLink(String key) {
        ModConfigs.Entry e = current();
        if (e != null) Links.open(this, e.contact(key));
    }

    private void openSelected() {
        ModConfigs.Entry e = current();
        if (e == null || !e.hasSettings()) return;
        Screen s = e.factory().apply(this);
        if (s != null) ScreenOpener.open(Minecraft.getInstance(), s);
    }

    private void refreshButtons() {
        ModConfigs.Entry e = current();
        open.active = e != null && e.hasSettings();
        website.active = e != null && e.contact("homepage") != null;
        issues.active = e != null && e.contact("issues") != null;

        Updates.State st = e == null ? Updates.State.UNKNOWN : Updates.info(e.id()).state;
        switch (st) {
            case AVAILABLE -> {
                update.active = true;
                update.setMessage(Component.translatable("palette.hub.update"));
            }
            case DOWNLOADING -> {
                update.active = false;
                update.setMessage(Component.translatable("palette.hub.downloading"));
            }
            case DOWNLOADED -> {
                update.active = false;
                update.setMessage(Component.translatable("palette.hub.restart"));
            }
            default -> {
                update.active = false;
                update.setMessage(Component.translatable("palette.hub.update"));
            }
        }

        if (Updates.isChecking()) {
            updateAll.active = false;
            updateAll.setMessage(Component.translatable("palette.hub.checking"));
        } else if (Updates.availableCount() > 0) {
            updateAll.active = true;
            updateAll.setMessage(Component.translatable("palette.hub.updateall", Updates.availableCount()));
        } else {
            updateAll.active = true;
            updateAll.setMessage(Component.translatable("palette.hub.check"));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        refreshButtons();
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        if (dragging) {
            if (Gfx.leftDown()) scroll = Gfx.scrollFromMouse(mouseY, LIST_TOP, listH(), visibleItems, shown.size());
            else dragging = false;
        }

        Gfx.centered(g, this.font, Component.translatable("palette.hub").getString(), this.width / 2, 10, Gfx.WHITE);

        int listX1 = LIST_W - SB_W - 2;
        Gfx.listPanel(g, PAD, LIST_TOP, listX1, LIST_TOP + listH());
        Gfx.divider(g, 0, this.width, LIST_TOP - 4, true);
        Gfx.divider(g, 0, this.width, this.height - FOOT + 4, false);

        for (int i = 0; i < visibleItems; i++) {
            int idx = scroll + i;
            if (idx >= shown.size()) break;
            ModConfigs.Entry e = shown.get(idx);
            int y = LIST_TOP + 1 + i * ITEM_H;
            Gfx.selection(g, PAD + 1, y, listX1 - 1, y + ITEM_H, idx == selected, Gfx.in(mouseX, mouseY, PAD, y, listX1 - PAD, ITEM_H));
            ModIcons.drawTile(g, this.font, e.id(), e.name(), PAD + 5, y + 3, ITEM_H - 6);
            boolean upd = Updates.info(e.id()).state == Updates.State.AVAILABLE;
            int textMax = listX1 - PAD - ITEM_H - 12 - (upd ? 14 : 0);
            boolean hasAuthors = !e.authors().isEmpty();
            Gfx.text(g, this.font, Gfx.ellipsize(this.font, e.name(), textMax), PAD + ITEM_H + 6,
                    hasAuthors ? y + 5 : y + (ITEM_H - 8) / 2, e.hasSettings() ? Gfx.WHITE : Gfx.GRAY);
            if (hasAuthors) {
                Gfx.text(g, this.font, Gfx.ellipsize(this.font, "by " + e.authors(), textMax), PAD + ITEM_H + 6, y + 16, 0xFF8A8A8A);
            }
            if (upd) Gfx.text(g, this.font, "\u2191", listX1 - 14, y + (ITEM_H - 8) / 2, GREEN);
        }
        Gfx.scrollbar(g, LIST_W - SB_W, LIST_TOP, SB_W, listH(), scroll, visibleItems, shown.size());

        int rx = LIST_W + PAD;
        ModConfigs.Entry e = current();
        if (e == null) return;
        ModIcons.drawTile(g, this.font, e.id(), e.name(), rx, LIST_TOP + 2, 48);
        Gfx.text(g, this.font, Gfx.ellipsize(this.font, e.name(), this.width - rx - 56 - PAD), rx + 56, LIST_TOP + 10, Gfx.WHITE);
        Gfx.text(g, this.font, Gfx.ellipsize(this.font, e.version() + "  -  " + e.id(), this.width - rx - 56 - PAD), rx + 56, LIST_TOP + 24, Gfx.GRAY);
        if (!e.authors().isEmpty()) {
            Gfx.text(g, this.font, Gfx.ellipsize(this.font, "by " + e.authors(), this.width - rx - 56 - PAD), rx + 56, LIST_TOP + 38, Gfx.GRAY);
        }

        String desc = e.description() == null ? "" : e.description();
        int y = LIST_TOP + 86;
        for (String line : Gfx.wrap(this.font, desc, this.width - rx - PAD)) {
            if (y > this.height - FOOT - 36) break;
            Gfx.text(g, this.font, line, rx, y, Gfx.WHITE);
            y += 11;
        }

        Updates.Info info = Updates.info(e.id());
        String status = switch (info.state) {
            case CHECKING -> Component.translatable("palette.hub.checking").getString();
            case UNKNOWN -> "";
            default -> info.message;
        };
        if (!e.hasSettings()) {
            status = Component.translatable("palette.hub.nosettings").getString() + (status.isEmpty() ? "" : "  " + status);
        }
        if (!status.isEmpty()) {
            int color = info.state == Updates.State.AVAILABLE || info.state == Updates.State.DOWNLOADED ? GREEN : Gfx.GRAY;
            int ly = this.height - FOOT - 12 - 11 * (Gfx.wrap(this.font, status, this.width - rx - PAD).size() - 1);
            for (String line : Gfx.wrap(this.font, status, this.width - rx - PAD)) {
                Gfx.text(g, this.font, line, rx, ly, color);
                ly += 11;
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (Input.isLeft(event.button())) {
            if (Gfx.in(mx, my, LIST_W - SB_W, LIST_TOP, SB_W, listH())) {
                scroll = Gfx.scrollFromMouse(my, LIST_TOP, listH(), visibleItems, shown.size());
                dragging = true;
                return true;
            }
            int listX1 = LIST_W - SB_W - 2;
            if (Gfx.in(mx, my, PAD, LIST_TOP, listX1 - PAD, visibleItems * ITEM_H)) {
                int idx = scroll + (int) ((my - LIST_TOP - 1) / ITEM_H);
                if (idx >= 0 && idx < shown.size()) {
                    long now = System.currentTimeMillis();
                    boolean twice = idx == lastClickIndex && now - lastClickTime < 400;
                    selected = idx;
                    lastClickIndex = idx;
                    lastClickTime = now;
                    if (twice) openSelected();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (mx < LIST_W) {
            scroll = Math.max(0, Math.min(Math.max(0, shown.size() - visibleItems), scroll - (int) Math.signum(vertical)));
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public void onClose() {
        ScreenOpener.open(Minecraft.getInstance(), parent);
    }
}
