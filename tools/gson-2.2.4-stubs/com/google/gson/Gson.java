package com.google.gson;
import java.lang.reflect.Type;
public final class Gson {
    public Gson() {}
    public String toJson(Object o) { return null; } public String toJson(Object o, Type t) { return null; }
    public String toJson(JsonElement e) { return null; }
    public void toJson(Object o, Appendable w) {} public void toJson(JsonElement e, Appendable w) {} public void toJson(Object o, Type t, Appendable w) {}
    public JsonElement toJsonTree(Object o) { return null; }
    public <T> T fromJson(String s, Class<T> c) { return null; } public <T> T fromJson(String s, Type t) { return null; }
    public <T> T fromJson(java.io.Reader r, Class<T> c) { return null; } public <T> T fromJson(java.io.Reader r, Type t) { return null; }
    public <T> T fromJson(JsonElement e, Class<T> c) { return null; } public <T> T fromJson(JsonElement e, Type t) { return null; }
}
