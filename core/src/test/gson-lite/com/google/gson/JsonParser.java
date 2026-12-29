package com.google.gson;

public final class JsonParser {
    private String s;
    private int i;

    public JsonElement parse(String text) {
        s = text;
        i = 0;
        JsonElement e = value();
        ws();
        if (i != s.length()) throw new IllegalStateException("trailing data at " + i);
        return e;
    }

    private void ws() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    private JsonElement value() {
        ws();
        char c = s.charAt(i);
        if (c == '{') return object();
        if (c == '[') return array();
        if (c == '"') return new JsonPrimitive(string());
        if (s.startsWith("null", i)) {
            i += 4;
            return JsonNull.INSTANCE;
        }
        if (s.startsWith("true", i)) {
            i += 4;
            return new JsonPrimitive(Boolean.TRUE);
        }
        if (s.startsWith("false", i)) {
            i += 5;
            return new JsonPrimitive(Boolean.FALSE);
        }
        int start = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (start == i) throw new IllegalStateException("unexpected '" + c + "' at " + i);
        String num = s.substring(start, i);
        return new JsonPrimitive(num.contains(".") ? (Number) Double.valueOf(num) : (Number) Long.valueOf(num));
    }

    private JsonObject object() {
        JsonObject o = new JsonObject();
        i++;
        ws();
        if (s.charAt(i) == '}') {
            i++;
            return o;
        }
        while (true) {
            ws();
            String k = string();
            ws();
            if (s.charAt(i++) != ':') throw new IllegalStateException("expected ':' at " + i);
            o.add(k, value());
            ws();
            char c = s.charAt(i++);
            if (c == '}') return o;
            if (c != ',') throw new IllegalStateException("expected ',' at " + i);
        }
    }

    private JsonArray array() {
        JsonArray a = new JsonArray();
        i++;
        ws();
        if (s.charAt(i) == ']') {
            i++;
            return a;
        }
        while (true) {
            a.add(value());
            ws();
            char c = s.charAt(i++);
            if (c == ']') return a;
            if (c != ',') throw new IllegalStateException("expected ',' at " + i);
        }
    }

    private String string() {
        if (s.charAt(i) != '"') throw new IllegalStateException("expected string at " + i);
        i++;
        StringBuilder sb = new StringBuilder();
        while (true) {
            char c = s.charAt(i++);
            if (c == '"') return sb.toString();
            if (c == '\\') {
                char n = s.charAt(i++);
                if (n == 'n') sb.append('\n');
                else if (n == 't') sb.append('\t');
                else if (n == 'r') sb.append('\r');
                else if (n == 'u') {
                    sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                } else sb.append(n);
            } else {
                sb.append(c);
            }
        }
    }
}
