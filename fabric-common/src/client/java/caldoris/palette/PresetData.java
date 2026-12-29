package caldoris.palette;

import caldoris.palette.core.PaletteConfig;
import caldoris.palette.core.PresetBridge;
import caldoris.palette.core.Presets;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PresetData {
    private PresetData() {
    }

    public static final String FAMILY = PresetBridge.MODERN;

    private static final Set<String> EXCLUDED = new HashSet<>(List.of(
            "options.fullscreen", "options.fullscreen.resolution", "options.audioDevice", "options.telemetry.button"));

    public record Result(int changed, int same, int skipped) {
    }

    public static JsonObject capture(String name, boolean settings, boolean keys) {
        Minecraft mc = Minecraft.getInstance();
        JsonObject preset = Presets.create(name, FAMILY);
        StringBuilder report = new StringBuilder("Saving preset ").append(name).append('\n');
        if (settings) {
            JsonObject out = new JsonObject();
            int total = 0;
            for (OptionInstance<?> inst : SettingsData.allOptions(mc.options)) {
                total++;
                try {
                    Opt o = Opt.of(inst);
                    if (EXCLUDED.contains(o.key)) continue;
                    JsonElement value = o.encode();
                    if (value != null) out.add(o.key, value);
                    else report.append("not saved (the game gave no readable value): ").append(o.key).append('\n');
                } catch (RuntimeException ex) {
                    report.append("not saved (error ").append(ex).append(")\n");
                }
            }
            report.append("options found: ").append(total).append(", saved: ").append(Presets.count(wrapOptions(out), "options")).append('\n');
            preset.add("options", out);

            JsonObject particles = new JsonObject();
            for (String id : Particles.all()) particles.addProperty(id, PaletteConfig.isParticleDisabled(id));
            preset.add("particles", particles);

            JsonObject own = new JsonObject();
            own.addProperty("collapsibleGroups", PaletteConfig.collapsibleGroups);
            own.addProperty("tooltipDelayMs", PaletteConfig.tooltipDelayMs);
            own.addProperty("showOptionIds", PaletteConfig.showOptionIds);
            preset.add("settings", own);
        }
        if (keys) {
            JsonObject out = new JsonObject();
            for (KeyMapping m : SettingsData.keyMappings(mc.options)) {
                JsonObject e = new JsonObject();
                e.addProperty("key", BindManager.currentKey(m).getName());
                JsonArray extras = new JsonArray();
                for (BindManager.Chord c : BindManager.extras(m)) extras.add(new JsonPrimitive(BindManager.keyOf(c).getName()));
                e.add("extras", extras);
                JsonArray alts = new JsonArray();
                for (BindManager.Alt a : BindManager.alts(m)) {
                    JsonArray one = new JsonArray();
                    for (BindManager.Chord c : a.keys()) one.add(new JsonPrimitive(BindManager.keyOf(c).getName()));
                    alts.add(one);
                }
                e.add("alts", alts);
                out.add(m.getName(), e);
            }
            preset.add("keys", out);
        }
        writeReport(report.toString());
        return preset;
    }

    private static JsonObject wrapOptions(JsonObject options) {
        JsonObject o = new JsonObject();
        o.add("options", options);
        return o;
    }

    private static void writeReport(String text) {
        try {
            Files.write(FabricLoader.getInstance().getGameDir().resolve("palette-preset-report.txt"), text.getBytes(StandardCharsets.UTF_8));
        } catch (java.io.IOException ignored) {
        }
    }

    public static Result apply(JsonObject source, boolean settings, boolean keys) {
        Minecraft mc = Minecraft.getInstance();
        JsonObject preset = Presets.adapt(source, FAMILY);
        StringBuilder report = new StringBuilder();
        report.append("Preset ").append(Presets.string(source, "name")).append(" from ").append(Presets.string(source, "game")).append(" (").append(Presets.string(source, "family")).append(")\n");
        int changed = 0;
        int same = 0;
        int skipped = preset == null ? 0 : Presets.dropped(preset);
        if (preset == null) return new Result(0, 0, 0);

        if (settings && preset.has("options") && preset.get("options").isJsonObject()) {
            Map<String, Opt> byKey = new HashMap<>();
            for (OptionInstance<?> inst : SettingsData.allOptions(mc.options)) {
                try {
                    Opt o = Opt.of(inst);
                    byKey.put(o.key, o);
                } catch (RuntimeException ignored) {
                }
            }
            report.append("\n# game settings\n");
            for (Map.Entry<String, JsonElement> e : preset.getAsJsonObject("options").entrySet()) {
                Opt o = byKey.get(e.getKey());
                if (o == null || EXCLUDED.contains(e.getKey())) {
                    skipped++;
                    report.append("skipped (not in this version): ").append(e.getKey()).append('\n');
                    continue;
                }
                int r = o.decodeAndSet(e.getValue());
                if (r > 0) {
                    changed++;
                    report.append("changed: ").append(e.getKey()).append(" = ").append(e.getValue()).append('\n');
                } else if (r == 0) {
                    same++;
                    report.append("already the same: ").append(e.getKey()).append(" = ").append(e.getValue()).append('\n');
                } else {
                    skipped++;
                    report.append("skipped (value not accepted): ").append(e.getKey()).append(" = ").append(e.getValue()).append('\n');
                }
            }
        }

        if (keys && preset.has("keys") && preset.get("keys").isJsonObject()) {
            Map<String, KeyMapping> byName = new HashMap<>();
            for (KeyMapping m : SettingsData.keyMappings(mc.options)) byName.put(m.getName(), m);
            report.append("\n# key binds\n");
            for (Map.Entry<String, JsonElement> e : preset.getAsJsonObject("keys").entrySet()) {
                KeyMapping m = byName.get(e.getKey());
                if (m == null || !e.getValue().isJsonObject()) {
                    skipped++;
                    report.append("skipped (not in this version): ").append(e.getKey()).append('\n');
                    continue;
                }
                try {
                    JsonObject entry = e.getValue().getAsJsonObject();
                    InputConstants.Key key = InputConstants.getKey(entry.get("key").getAsString());
                    boolean differs = !key.equals(BindManager.currentKey(m));
                    m.setKey(key);
                    List<BindManager.Chord> extras = new ArrayList<>();
                    if (entry.has("extras")) {
                        for (JsonElement x : entry.getAsJsonArray("extras")) extras.add(BindManager.chordOf(InputConstants.getKey(x.getAsString())));
                    }
                    BindManager.setExtras(m, extras);
                    List<BindManager.Alt> alts = new ArrayList<>();
                    if (entry.has("alts")) {
                        for (JsonElement a : entry.getAsJsonArray("alts")) {
                            List<BindManager.Chord> chords = new ArrayList<>();
                            for (JsonElement x : a.getAsJsonArray()) chords.add(BindManager.chordOf(InputConstants.getKey(x.getAsString())));
                            if (!chords.isEmpty()) alts.add(new BindManager.Alt(List.copyOf(chords)));
                        }
                    }
                    BindManager.setAlts(m, alts);
                    if (differs) {
                        changed++;
                        report.append("changed: ").append(e.getKey()).append(" = ").append(entry.get("key").getAsString()).append('\n');
                    } else {
                        same++;
                    }
                } catch (RuntimeException ex) {
                    skipped++;
                    report.append("skipped (key not accepted): ").append(e.getKey()).append('\n');
                }
            }
            KeyMapping.resetMapping();
        }

        if (settings && preset.has("particles") && preset.get("particles").isJsonObject()) {
            Set<String> known = new HashSet<>(Particles.all());
            List<String> off = new ArrayList<>();
            List<String> on = new ArrayList<>();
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

        mc.options.save();
        try {
            Files.write(FabricLoader.getInstance().getGameDir().resolve("palette-preset-report.txt"), report.toString().getBytes(StandardCharsets.UTF_8));
        } catch (java.io.IOException ignored) {
        }
        return new Result(changed, same, skipped);
    }
}
