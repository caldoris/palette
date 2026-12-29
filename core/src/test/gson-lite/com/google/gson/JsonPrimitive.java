package com.google.gson;

public final class JsonPrimitive extends JsonElement {
    private final Object value;

    public JsonPrimitive(String s) {
        value = s;
    }

    public JsonPrimitive(Number n) {
        value = n;
    }

    public JsonPrimitive(Boolean b) {
        value = b;
    }

    @Override
    public String getAsString() {
        return value.toString();
    }

    @Override
    public boolean getAsBoolean() {
        return value instanceof Boolean ? (Boolean) value : Boolean.parseBoolean(value.toString());
    }

    @Override
    public int getAsInt() {
        return value instanceof Number ? ((Number) value).intValue() : Integer.parseInt(value.toString());
    }

    @Override
    void write(StringBuilder out) {
        if (value instanceof String) {
            out.append('"');
            String s = (String) value;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '"' || c == '\\') out.append('\\').append(c);
                else if (c == '\n') out.append("\\n");
                else if (c == '\t') out.append("\\t");
                else if (c == '\r') out.append("\\r");
                else if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                else out.append(c);
            }
            out.append('"');
        } else {
            out.append(value);
        }
    }
}
