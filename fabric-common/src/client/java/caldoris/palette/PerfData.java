package caldoris.palette;

import caldoris.palette.core.PerfPresets;
import com.google.gson.JsonElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;

import java.util.HashMap;
import java.util.Map;

public final class PerfData {
    private PerfData() {
    }

    private static Map<String, Opt> options(Minecraft mc) {
        Map<String, Opt> out = new HashMap<>();
        for (OptionInstance<?> inst : SettingsData.allOptions(mc.options)) {
            try {
                Opt o = Opt.of(inst);
                out.put(o.key, o);
            } catch (RuntimeException ignored) {
            }
        }
        return out;
    }

    public static String current(Minecraft mc) {
        Map<String, Opt> by = options(mc);
        for (String name : PerfPresets.NAMES) {
            int found = 0;
            boolean all = true;
            for (Map.Entry<String, JsonElement> e : PerfPresets.modern(name).entrySet()) {
                Opt o = by.get(e.getKey());
                if (o == null) continue;
                found++;
                JsonElement now = o.encode();
                if (now == null || !now.toString().equals(e.getValue().toString())) {
                    all = false;
                    break;
                }
            }
            if (all && found > 0) return name;
        }
        return "custom";
    }

    public static void apply(Minecraft mc, String name) {
        Map<String, Opt> by = options(mc);
        for (Map.Entry<String, JsonElement> e : PerfPresets.modern(name).entrySet()) {
            Opt o = by.get(e.getKey());
            if (o != null) o.decodeAndSet(e.getValue());
        }
        mc.options.save();
    }
}
