package com.google.gson;

public abstract class JsonElement {
    public JsonObject getAsJsonObject() {
        if (this instanceof JsonObject) return (JsonObject) this;
        throw new IllegalStateException("Not a JSON Object");
    }

    public JsonArray getAsJsonArray() {
        if (this instanceof JsonArray) return (JsonArray) this;
        throw new IllegalStateException("Not a JSON Array");
    }

    public String getAsString() {
        throw new UnsupportedOperationException();
    }

    public boolean getAsBoolean() {
        throw new UnsupportedOperationException();
    }

    public int getAsInt() {
        throw new UnsupportedOperationException();
    }

    public boolean isJsonObject() {
        return this instanceof JsonObject;
    }

    public boolean isJsonNull() {
        return this instanceof JsonNull;
    }

    public boolean isJsonArray() {
        return this instanceof JsonArray;
    }

    abstract void write(StringBuilder out);

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        write(sb);
        return sb.toString();
    }
}
