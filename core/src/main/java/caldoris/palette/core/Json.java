package caldoris.palette.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

final class Json {
    private Json() {
    }

    static final Charset UTF8 = StandardCharsets.UTF_8;
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().create();

    static JsonElement parse(String text) {
        return new JsonParser().parse(text);
    }

    static JsonObject read(Path file) throws IOException {
        return parse(new String(Files.readAllBytes(file), UTF8)).getAsJsonObject();
    }

    static void write(Path file, JsonElement root) throws IOException {
        Path parent = file.getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.write(file, PRETTY.toJson(root).getBytes(UTF8));
    }
}
