package caldoris.palette.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class KeyCombos {
    private KeyCombos() {
    }

    private static final Map<String, List<String>> EXTRAS = new LinkedHashMap<String, List<String>>();
    private static boolean loaded;

    private static Path file() {
        return Core.platform().configDir().resolve("palette-binds.json");
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            Path p = file();
            if (!Files.exists(p)) return;
            for (Map.Entry<String, JsonElement> e : Json.read(p).entrySet()) {
                List<String> list = new ArrayList<String>();
                for (JsonElement el : e.getValue().getAsJsonArray()) list.add(el.getAsString());
                if (!list.isEmpty()) EXTRAS.put(e.getKey(), list);
            }
        } catch (Exception ignored) {
        }
    }

    private static void save() {
        try {
            JsonObject root = new JsonObject();
            for (Map.Entry<String, List<String>> e : EXTRAS.entrySet()) {
                JsonArray arr = new JsonArray();
                for (String id : e.getValue()) arr.add(new JsonPrimitive(id));
                root.add(e.getKey(), arr);
            }
            Json.write(file(), root);
        } catch (Exception ignored) {
        }
    }

    public static synchronized List<String> get(String bind) {
        load();
        List<String> l = EXTRAS.get(bind);
        return l == null ? new ArrayList<String>() : new ArrayList<String>(l);
    }

    public static synchronized void set(String bind, List<String> ids) {
        load();
        if (ids == null || ids.isEmpty()) EXTRAS.remove(bind);
        else EXTRAS.put(bind, new ArrayList<String>(ids));
        save();
    }
}
