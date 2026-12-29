package com.google.gson;
import java.util.Map; import java.util.Set;
public final class JsonObject extends JsonElement {
    public void add(String p, JsonElement v) {}
    public JsonElement remove(String p) { return null; }
    public void addProperty(String p, String v) {} public void addProperty(String p, Number v) {}
    public void addProperty(String p, Boolean v) {} public void addProperty(String p, Character v) {}
    public Set<Map.Entry<String, JsonElement>> entrySet() { return null; }
    public boolean has(String p) { return false; }
    public JsonElement get(String p) { return null; }
    public JsonPrimitive getAsJsonPrimitive(String p) { return null; }
    public JsonArray getAsJsonArray(String p) { return null; }
    public JsonObject getAsJsonObject(String p) { return null; }
}
