package com.google.gson;
public final class JsonPrimitive extends JsonElement {
    public JsonPrimitive(Boolean b) {} public JsonPrimitive(Number n) {} public JsonPrimitive(String s) {} public JsonPrimitive(Character c) {}
    public boolean isBoolean() { return false; } public boolean isNumber() { return false; } public boolean isString() { return false; }
}
