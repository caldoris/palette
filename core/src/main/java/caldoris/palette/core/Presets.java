package caldoris.palette.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Presets {
    private Presets() {
    }

    public static final int VERSION = 1;

    public static Path dir() {
        return Core.platform().configDir().resolve("palette-presets");
    }

    public static String clean(String name) {
        String s = name == null ? "" : name.replaceAll("[^A-Za-z0-9 _.\\-]", "").replaceAll("\\s+", " ").trim();
        if (s.length() > 48) s = s.substring(0, 48).trim();
        while (s.startsWith(".")) s = s.substring(1);
        return s.isEmpty() ? "Preset" : s;
    }

    public static List<String> names() {
        List<String> out = new ArrayList<String>();
        Path d = dir();
        if (!Files.isDirectory(d)) return out;
        try {
            DirectoryStream<Path> stream = Files.newDirectoryStream(d, "*.json");
            try {
                for (Path p : stream) {
                    String file = p.getFileName().toString();
                    out.add(file.substring(0, file.length() - 5));
                }
            } finally {
                stream.close();
            }
        } catch (IOException ignored) {
        }
        Collections.sort(out, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return a.toLowerCase(Locale.ROOT).compareTo(b.toLowerCase(Locale.ROOT));
            }
        });
        return out;
    }

    public static String unique(String base) {
        String name = clean(base);
        List<String> existing = names();
        String candidate = name;
        int n = 2;
        while (containsIgnoreCase(existing, candidate)) candidate = name + " " + n++;
        return candidate;
    }

    private static boolean containsIgnoreCase(List<String> list, String s) {
        for (String e : list) {
            if (e.equalsIgnoreCase(s)) return true;
        }
        return false;
    }

    public static JsonObject create(String name, String family) {
        JsonObject p = new JsonObject();
        p.addProperty("palette", VERSION);
        p.addProperty("name", name);
        p.addProperty("family", family);
        p.addProperty("game", Core.platform().gameVersion());
        p.addProperty("created", Instant.now().toString());
        return p;
    }

    public static JsonObject read(String name) throws IOException {
        return Json.read(dir().resolve(clean(name) + ".json"));
    }

    public static void write(String name, JsonObject preset) throws IOException {
        Json.write(dir().resolve(clean(name) + ".json"), preset);
    }

    public static boolean delete(String name) {
        try {
            return Files.deleteIfExists(dir().resolve(clean(name) + ".json"));
        } catch (IOException e) {
            return false;
        }
    }

    public static String toText(JsonObject preset) {
        return preset.toString();
    }

    public static JsonObject parse(String text) {
        if (text == null) return null;
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try {
            JsonElement el = Json.parse(text.substring(start, end + 1));
            if (!el.isJsonObject()) return null;
            JsonObject o = el.getAsJsonObject();
            if (!o.has("palette") || !o.has("family")) return null;
            return o;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static JsonObject adapt(JsonObject preset, String targetFamily) {
        return PresetBridge.convert(preset, targetFamily);
    }

    public static int dropped(JsonObject p) {
        return p.has("dropped") ? p.get("dropped").getAsInt() : 0;
    }

    public static String string(JsonObject p, String key) {
        return p.has(key) && !p.get(key).isJsonObject() ? p.get(key).getAsString() : "";
    }

    public static int count(JsonObject p, String section) {
        if (!p.has(section) || !p.get(section).isJsonObject()) return 0;
        int n = 0;
        for (Map.Entry<String, JsonElement> ignored : p.getAsJsonObject(section).entrySet()) n++;
        return n;
    }
}
