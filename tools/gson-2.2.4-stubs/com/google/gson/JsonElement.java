package com.google.gson;
public abstract class JsonElement {
    public boolean isJsonArray() { return false; }
    public boolean isJsonObject() { return false; }
    public boolean isJsonPrimitive() { return false; }
    public boolean isJsonNull() { return false; }
    public JsonObject getAsJsonObject() { return null; }
    public JsonArray getAsJsonArray() { return null; }
    public JsonPrimitive getAsJsonPrimitive() { return null; }
    public JsonNull getAsJsonNull() { return null; }
    public boolean getAsBoolean() { return false; }
    public Number getAsNumber() { return null; }
    public String getAsString() { return null; }
    public double getAsDouble() { return 0; }
    public float getAsFloat() { return 0; }
    public long getAsLong() { return 0; }
    public int getAsInt() { return 0; }
    public byte getAsByte() { return 0; }
    public char getAsCharacter() { return 0; }
    public java.math.BigDecimal getAsBigDecimal() { return null; }
    public java.math.BigInteger getAsBigInteger() { return null; }
    public short getAsShort() { return 0; }
}
