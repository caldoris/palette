package com.google.gson;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class JsonObject extends JsonElement {
    private final Map<String, JsonElement> members = new LinkedHashMap<String, JsonElement>();

    public void add(String k, JsonElement v) {
        members.put(k, v);
    }

    public void addProperty(String k, String v) {
        members.put(k, new JsonPrimitive(v));
    }

    public void addProperty(String k, Number v) {
        members.put(k, new JsonPrimitive(v));
    }

    public void addProperty(String k, Boolean v) {
        members.put(k, new JsonPrimitive(v));
    }

    public Set<Map.Entry<String, JsonElement>> entrySet() {
        return members.entrySet();
    }

    public boolean has(String k) {
        return members.containsKey(k);
    }

    public JsonElement get(String k) {
        return members.get(k);
    }

    public JsonArray getAsJsonArray(String k) {
        return (JsonArray) members.get(k);
    }

    public JsonObject getAsJsonObject(String k) {
        return (JsonObject) members.get(k);
    }

    @Override
    void write(StringBuilder out) {
        out.append('{');
        boolean first = true;
        for (Map.Entry<String, JsonElement> e : members.entrySet()) {
            if (!first) out.append(',');
            first = false;
            new JsonPrimitive(e.getKey()).write(out);
            out.append(':');
            e.getValue().write(out);
        }
        out.append('}');
    }
}
