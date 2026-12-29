package com.google.gson;

public final class JsonNull extends JsonElement {
    public static final JsonNull INSTANCE = new JsonNull();

    @Override
    void write(StringBuilder out) {
        out.append("null");
    }
}
