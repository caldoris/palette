package caldoris.palette.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.Map;

public final class PresetBridge {
    private PresetBridge() {
    }

    public static final String MODERN = "fabric";
    public static final String LEGACY = "forge-1.8.9";

    private static final String[][] SIMPLE = {
            {"options.fov", "fov", "F"},
            {"options.gamma", "gamma", "D"},
            {"options.renderDistance", "renderDistance", "I"},
            {"options.framerateLimit", "maxFps", "I"},
            {"options.vsync", "enableVsync", "B"},
            {"options.guiScale", "guiScale", "G"},
            {"options.viewBobbing", "bobView", "B"},
            {"options.sensitivity", "mouseSensitivity", "D"},
            {"options.invertMouse", "invertYMouse", "B"},
            {"options.mipmapLevels", "mipmapLevels", "I"},
            {"options.entityShadows", "entityShadows", "B"},
            {"options.reducedDebugInfo", "reducedDebugInfo", "B"},
            {"options.chat.opacity", "chatOpacity", "D"},
            {"options.chat.scale", "chatScale", "D"},
            {"options.chat.width", "chatWidth", "D"},
            {"options.chat.height.focused", "chatHeightFocused", "D"},
            {"options.chat.height.unfocused", "chatHeightUnfocused", "D"},
            {"options.chat.color", "chatColors", "B"},
            {"options.chat.links", "chatLinks", "B"},
            {"options.chat.links.prompt", "chatLinksPrompt", "B"},
            {"options.particles", "particles", "I"},
            {"options.ao", "ao", "A"},
            {"options.graphics", "fancyGraphics", "Q"},
            {"soundCategory.master", "soundCategory_master", "D"},
            {"soundCategory.music", "soundCategory_music", "D"},
            {"soundCategory.record", "soundCategory_record", "D"},
            {"soundCategory.weather", "soundCategory_weather", "D"},
            {"soundCategory.block", "soundCategory_block", "D"},
            {"soundCategory.hostile", "soundCategory_hostile", "D"},
            {"soundCategory.neutral", "soundCategory_neutral", "D"},
            {"soundCategory.player", "soundCategory_player", "D"},
            {"soundCategory.ambient", "soundCategory_ambient", "D"}
    };

    private static JsonPrimitive number(String type, String text) {
        try {
            if ("D".equals(type)) return new JsonPrimitive(Double.valueOf(Double.parseDouble(text)));
            return new JsonPrimitive(Integer.valueOf((int) Math.round(Double.parseDouble(text))));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static JsonObject optionsToLegacy(JsonObject modern) {
        JsonObject out = new JsonObject();
        for (String[] row : SIMPLE) {
            if (!modern.has(row[0])) continue;
            String raw;
            try {
                raw = modern.get(row[0]).getAsString();
            } catch (RuntimeException e) {
                continue;
            }
            String type = row[2];
            if ("F".equals(type)) {
                try {
                    out.addProperty(row[1], String.valueOf((float) Double.parseDouble(raw)));
                } catch (NumberFormatException e) {
                }
            } else if ("B".equals(type)) {
                out.addProperty(row[1], String.valueOf(Boolean.parseBoolean(raw)));
            } else if ("G".equals(type)) {
                try {
                    out.addProperty(row[1], String.valueOf(Math.max(0, Math.min(3, (int) Math.round(Double.parseDouble(raw))))));
                } catch (NumberFormatException e) {
                }
            } else if ("A".equals(type)) {
                out.addProperty(row[1], Boolean.parseBoolean(raw) || "1".equals(raw) || "2".equals(raw) ? "2" : "0");
            } else if ("Q".equals(type)) {
                boolean fancy;
                try {
                    fancy = Math.round(Double.parseDouble(raw)) != 0;
                } catch (NumberFormatException e) {
                    fancy = !"fast".equalsIgnoreCase(raw);
                }
                out.addProperty(row[1], String.valueOf(fancy));
            } else {
                try {
                    double v = Double.parseDouble(raw);
                    out.addProperty(row[1], "I".equals(type) ? String.valueOf((int) Math.round(v)) : String.valueOf(v));
                } catch (NumberFormatException e) {
                }
            }
        }
        return out;
    }

    public static JsonObject optionsToModern(JsonObject legacy) {
        JsonObject out = new JsonObject();
        for (String[] row : SIMPLE) {
            if (!legacy.has(row[1])) continue;
            String raw;
            try {
                raw = legacy.get(row[1]).getAsString();
            } catch (RuntimeException e) {
                continue;
            }
            String type = row[2];
            if ("B".equals(type)) {
                out.add(row[0], new JsonPrimitive(Boolean.valueOf(Boolean.parseBoolean(raw))));
            } else if ("A".equals(type)) {
                out.add(row[0], new JsonPrimitive(Boolean.valueOf(!"0".equals(raw))));
            } else if ("Q".equals(type)) {
                out.add(row[0], new JsonPrimitive(Integer.valueOf(Boolean.parseBoolean(raw) ? 1 : 0)));
            } else {
                JsonPrimitive p = number("D".equals(type) ? "D" : "I", raw);
                if (p != null) out.add(row[0], p);
            }
        }
        return out;
    }

    private static String keyToLegacyCode(String modernName) {
        Integer code = KeyNames.legacy(modernName);
        return code == null ? null : String.valueOf(code);
    }

    public static JsonObject keysToLegacy(JsonObject modern) {
        JsonObject out = new JsonObject();
        for (Map.Entry<String, JsonElement> e : modern.entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            JsonObject src = e.getValue().getAsJsonObject();
            Integer main = src.has("key") ? KeyNames.legacy(src.get("key").getAsString()) : null;
            if (main == null) continue;
            JsonObject dst = new JsonObject();
            dst.addProperty("key", main);
            JsonArray extras = new JsonArray();
            if (src.has("extras")) {
                for (JsonElement x : src.getAsJsonArray("extras")) {
                    Integer c = KeyNames.legacy(x.getAsString());
                    if (c != null) extras.add(new JsonPrimitive(c));
                }
            }
            dst.add("extras", extras);
            JsonArray alts = new JsonArray();
            if (src.has("alts")) {
                for (JsonElement a : src.getAsJsonArray("alts")) {
                    JsonArray one = new JsonArray();
                    boolean ok = true;
                    for (JsonElement x : a.getAsJsonArray()) {
                        Integer c = KeyNames.legacy(x.getAsString());
                        if (c == null) ok = false;
                        else one.add(new JsonPrimitive(c));
                    }
                    if (ok) alts.add(one);
                }
            }
            dst.add("alts", alts);
            out.add(e.getKey(), dst);
        }
        return out;
    }

    public static JsonObject keysToModern(JsonObject legacy) {
        JsonObject out = new JsonObject();
        for (Map.Entry<String, JsonElement> e : legacy.entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            JsonObject src = e.getValue().getAsJsonObject();
            String main = src.has("key") ? KeyNames.modern(src.get("key").getAsInt()) : null;
            if (main == null) continue;
            JsonObject dst = new JsonObject();
            dst.addProperty("key", main);
            JsonArray extras = new JsonArray();
            if (src.has("extras")) {
                for (JsonElement x : src.getAsJsonArray("extras")) {
                    String n = KeyNames.modern(x.getAsInt());
                    if (n != null) extras.add(new JsonPrimitive(n));
                }
            }
            dst.add("extras", extras);
            JsonArray alts = new JsonArray();
            if (src.has("alts")) {
                for (JsonElement a : src.getAsJsonArray("alts")) {
                    JsonArray one = new JsonArray();
                    boolean ok = true;
                    for (JsonElement x : a.getAsJsonArray()) {
                        String n = KeyNames.modern(x.getAsInt());
                        if (n == null) ok = false;
                        else one.add(new JsonPrimitive(n));
                    }
                    if (ok) alts.add(one);
                }
            }
            dst.add("alts", alts);
            out.add(e.getKey(), dst);
        }
        return out;
    }

    public static JsonObject convert(JsonObject preset, String targetFamily) {
        String from = Presets.string(preset, "family");
        if (from.equals(targetFamily)) return preset;
        boolean toLegacy = LEGACY.equals(targetFamily) && MODERN.equals(from);
        boolean toModern = MODERN.equals(targetFamily) && LEGACY.equals(from);
        if (!toLegacy && !toModern) return null;
        JsonObject out = new JsonObject();
        for (Map.Entry<String, JsonElement> e : preset.entrySet()) out.add(e.getKey(), e.getValue());
        out.addProperty("family", targetFamily);
        int dropped = 0;
        if (preset.has("options") && preset.get("options").isJsonObject()) {
            JsonObject src = preset.getAsJsonObject("options");
            JsonObject converted = toLegacy ? optionsToLegacy(src) : optionsToModern(src);
            dropped += Presets.count(preset, "options") - Presets.count(wrap("options", converted), "options");
            out.add("options", converted);
        }
        if (preset.has("keys") && preset.get("keys").isJsonObject()) {
            JsonObject src = preset.getAsJsonObject("keys");
            JsonObject converted = toLegacy ? keysToLegacy(src) : keysToModern(src);
            dropped += Presets.count(preset, "keys") - Presets.count(wrap("keys", converted), "keys");
            out.add("keys", converted);
        }
        out.addProperty("convertedFrom", from);
        out.addProperty("dropped", dropped);
        return out;
    }

    private static JsonObject wrap(String key, JsonObject value) {
        JsonObject o = new JsonObject();
        o.add(key, value);
        return o;
    }
}
