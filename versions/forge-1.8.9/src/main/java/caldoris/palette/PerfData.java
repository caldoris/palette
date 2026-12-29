package caldoris.palette;

import caldoris.palette.core.PerfPresets;
import caldoris.palette.core.Presets;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.Map;

public final class PerfData {
    private PerfData() {
    }

    public static String current() {
        try {
            Map<String, String> now = PresetData.currentOptions();
            for (String name : PerfPresets.NAMES) {
                int found = 0;
                boolean all = true;
                for (Map.Entry<String, JsonElement> e : PerfPresets.legacy(name).entrySet()) {
                    String have = now.get(e.getKey());
                    if (have == null) continue;
                    found++;
                    if (!have.equals(e.getValue().getAsString())) {
                        all = false;
                        break;
                    }
                }
                if (all && found > 0) return name;
            }
        } catch (IOException e) {
        } catch (RuntimeException e) {
        }
        return "custom";
    }

    public static void apply(String name) {
        try {
            JsonObject preset = Presets.create(name, PresetData.FAMILY);
            preset.add("options", PerfPresets.legacy(name));
            PresetData.apply(preset, true, false);
        } catch (IOException e) {
        } catch (RuntimeException e) {
        }
    }
}
