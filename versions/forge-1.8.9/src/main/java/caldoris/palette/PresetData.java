package caldoris.palette;

import caldoris.palette.core.PaletteConfig;
import caldoris.palette.core.PresetBridge;
import caldoris.palette.core.Presets;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PresetData {
    private PresetData() {
    }

    public static final String FAMILY = PresetBridge.LEGACY;

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final Set<String> EXCLUDED = new HashSet<String>(Arrays.asList(
            "version", "resourcePacks", "incompatibleResourcePacks", "fullscreen", "lastServer", "lang", "overrideWidth", "overrideHeight"));

    public static final class Result {
        public final int changed;
        public final int same;
        public final int skipped;

        Result(int changed, int same, int skipped) {
            this.changed = changed;
            this.same = same;
            this.skipped = skipped;
        }
    }

    private static File optionsFile() {
        return new File(Minecraft.getMinecraft().mcDataDir, "options.txt");
    }

    static Map<String, String> currentOptions() throws IOException {
        Minecraft.getMinecraft().gameSettings.saveOptions();
        Map<String, String> out = new HashMap<String, String>();
        for (String line : readLines()) {
            int i = line.indexOf(':');
            if (i > 0) out.put(line.substring(0, i), line.substring(i + 1));
        }
        return out;
    }

    private static boolean skip(String key) {
        return EXCLUDED.contains(key) || key.startsWith("key_");
    }

    private static List<String> readLines() throws IOException {
        return Files.readAllLines(optionsFile().toPath(), UTF8);
    }

    public static JsonObject capture(String name, boolean settings, boolean keys) throws IOException {
        Minecraft mc = Minecraft.getMinecraft();
        JsonObject preset = Presets.create(name, FAMILY);
        if (settings) {
            mc.gameSettings.saveOptions();
            JsonObject out = new JsonObject();
            for (String line : readLines()) {
                int i = line.indexOf(':');
                if (i <= 0) continue;
                String key = line.substring(0, i);
                if (!skip(key) && !key.equals("resourcePacks")) out.addProperty(key, line.substring(i + 1));
            }
            preset.add("options", out);
            JsonObject particles = new JsonObject();
            for (String id : Particles.names()) particles.addProperty(id, Particles.isDisabled(id));
            preset.add("particles", particles);
            JsonObject own = new JsonObject();
            own.addProperty("collapsibleGroups", PaletteConfig.collapsibleGroups);
            own.addProperty("tooltipDelayMs", PaletteConfig.tooltipDelayMs);
            own.addProperty("showOptionIds", PaletteConfig.showOptionIds);
            preset.add("settings", own);
        }
        if (keys) {
            JsonObject out = new JsonObject();
            for (KeyBinding kb : mc.gameSettings.keyBindings) {
                JsonObject e = new JsonObject();
                e.addProperty("key", kb.getKeyCode());
                JsonArray extras = new JsonArray();
                for (Integer code : BindManager.extras(kb)) extras.add(new JsonPrimitive(code));
                e.add("extras", extras);
                JsonArray alts = new JsonArray();
                for (List<Integer> alt : BindManager.alts(kb)) {
                    JsonArray one = new JsonArray();
                    for (Integer code : alt) one.add(new JsonPrimitive(code));
                    alts.add(one);
                }
                e.add("alts", alts);
                out.add(kb.getKeyDescription(), e);
            }
            preset.add("keys", out);
        }
        return preset;
    }

    public static Result apply(JsonObject source, boolean settings, boolean keys) throws IOException {
        Minecraft mc = Minecraft.getMinecraft();
        GameSettings gs = mc.gameSettings;
        JsonObject preset = Presets.adapt(source, FAMILY);
        if (preset == null) return new Result(0, 0, 0);
        int changed = 0;
        int same = 0;
        int skipped = Presets.dropped(preset);

        if (settings && preset.has("options") && preset.get("options").isJsonObject()) {
            gs.saveOptions();
            List<String> lines = readLines();
            Map<String, Integer> index = new HashMap<String, Integer>();
            for (int i = 0; i < lines.size(); i++) {
                int c = lines.get(i).indexOf(':');
                if (c > 0) index.put(lines.get(i).substring(0, c), i);
            }
            boolean dirty = false;
            for (Map.Entry<String, JsonElement> e : preset.getAsJsonObject("options").entrySet()) {
                Integer at = index.get(e.getKey());
                if (at == null || skip(e.getKey())) {
                    skipped++;
                    continue;
                }
                String value = e.getValue().getAsString();
                String line = e.getKey() + ":" + value;
                if (lines.get(at).equals(line)) {
                    same++;
                } else {
                    lines.set(at, line);
                    changed++;
                    dirty = true;
                }
            }
            if (dirty) {
                Files.write(optionsFile().toPath(), lines, UTF8);
                gs.loadOptions();
                if (mc.theWorld != null && mc.renderGlobal != null) mc.renderGlobal.loadRenderers();
            }
        }

        if (keys && preset.has("keys") && preset.get("keys").isJsonObject()) {
            Map<String, KeyBinding> byName = new HashMap<String, KeyBinding>();
            for (KeyBinding kb : gs.keyBindings) byName.put(kb.getKeyDescription(), kb);
            for (Map.Entry<String, JsonElement> e : preset.getAsJsonObject("keys").entrySet()) {
                KeyBinding kb = byName.get(e.getKey());
                if (kb == null || !e.getValue().isJsonObject()) {
                    skipped++;
                    continue;
                }
                try {
                    JsonObject entry = e.getValue().getAsJsonObject();
                    int code = entry.get("key").getAsInt();
                    boolean differs = kb.getKeyCode() != code;
                    kb.setKeyCode(code);
                    List<Integer> extras = new ArrayList<Integer>();
                    if (entry.has("extras")) {
                        for (JsonElement x : entry.getAsJsonArray("extras")) extras.add(x.getAsInt());
                    }
                    BindManager.setExtras(kb, extras);
                    List<List<Integer>> alts = new ArrayList<List<Integer>>();
                    if (entry.has("alts")) {
                        for (JsonElement a : entry.getAsJsonArray("alts")) {
                            List<Integer> one = new ArrayList<Integer>();
                            for (JsonElement x : a.getAsJsonArray()) one.add(x.getAsInt());
                            if (!one.isEmpty()) alts.add(one);
                        }
                    }
                    BindManager.setAlts(kb, alts);
                    if (differs) changed++;
                    else same++;
                } catch (RuntimeException ex) {
                    skipped++;
                }
            }
            KeyBinding.resetKeyBindingArrayAndHash();
            gs.saveOptions();
        }

        if (settings && preset.has("particles") && preset.get("particles").isJsonObject()) {
            List<String> off = new ArrayList<String>();
            List<String> on = new ArrayList<String>();
            Set<String> known = new HashSet<String>(Particles.names());
            for (Map.Entry<String, JsonElement> e : preset.getAsJsonObject("particles").entrySet()) {
                if (!known.contains(e.getKey())) {
                    skipped++;
                    continue;
                }
                if (e.getValue().getAsBoolean()) off.add(e.getKey());
                else on.add(e.getKey());
            }
            PaletteConfig.setParticlesDisabled(off, true);
            PaletteConfig.setParticlesDisabled(on, false);
            changed += off.size() + on.size();
        }

        if (settings && preset.has("settings") && preset.get("settings").isJsonObject()) {
            JsonObject s = preset.getAsJsonObject("settings");
            if (s.has("collapsibleGroups")) PaletteConfig.collapsibleGroups = s.get("collapsibleGroups").getAsBoolean();
            if (s.has("tooltipDelayMs")) PaletteConfig.tooltipDelayMs = s.get("tooltipDelayMs").getAsInt();
            if (s.has("showOptionIds")) PaletteConfig.showOptionIds = s.get("showOptionIds").getAsBoolean();
            PaletteConfig.save();
            changed++;
        }

        return new Result(changed, same, skipped);
    }
}
