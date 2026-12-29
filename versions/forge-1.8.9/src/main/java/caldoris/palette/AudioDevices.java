package caldoris.palette;

import caldoris.palette.core.Core;
import caldoris.palette.core.PaletteConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundHandler;
import org.lwjgl.LWJGLException;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC10;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

public final class AudioDevices {
    private AudioDevices() {
    }

    private static final int ALL_DEVICES = 0x1013;
    private static final int DEVICES = 0x1005;
    private static final String PREFIX = "OpenAL Soft on ";
    private static final long CACHE_MS = 1500L;

    private static List<String> cache = new ArrayList<String>();
    private static long cacheTime;

    private static void ensureCore() {
        if (!Core.initialised()) Core.init(new ForgePlatform());
        PaletteConfig.load();
    }

    public static String chosenName() {
        try {
            ensureCore();
            return PaletteConfig.audioDevice == null ? "" : PaletteConfig.audioDevice;
        } catch (RuntimeException e) {
            return "";
        }
    }

    public static String label(String name) {
        if (name == null || name.isEmpty()) return Lang.get("palette.audio.default");
        return name.startsWith(PREFIX) ? name.substring(PREFIX.length()) : name;
    }

    public static synchronized List<String> list() {
        long now = System.currentTimeMillis();
        if (now - cacheTime < CACHE_MS && !cache.isEmpty()) return new ArrayList<String>(cache);
        List<String> found = enumerate();
        cacheTime = now;
        cache = found;
        return new ArrayList<String>(found);
    }

    private static List<String> enumerate() {
        List<String> out = new ArrayList<String>();
        try {
            parse(ALC10.alcGetString(null, ALL_DEVICES), out);
            if (out.isEmpty()) parse(ALC10.alcGetString(null, DEVICES), out);
        } catch (Throwable ignored) {
        }
        if (out.size() <= 1) {
            try {
                List<String> viaNative = enumerateNative();
                if (viaNative.size() > out.size()) out = viaNative;
            } catch (Throwable ignored) {
            }
        }
        String chosen = chosenName();
        if (!chosen.isEmpty() && !out.contains(chosen)) out.add(chosen);
        return out;
    }

    private static void parse(String raw, List<String> out) {
        if (raw == null) return;
        for (String part : raw.split("\u0000")) {
            String name = part.trim();
            if (!name.isEmpty() && !out.contains(name)) out.add(name);
        }
    }

    private static File libraryFile() {
        String[] names = {"OpenAL64.dll", "OpenAL32.dll", "soft_oal.dll", "libopenal64.so", "libopenal.so", "libopenal.dylib", "openal.dylib"};
        List<String> dirs = new ArrayList<String>();
        String lwjgl = System.getProperty("org.lwjgl.librarypath");
        if (lwjgl != null) dirs.add(lwjgl);
        String path = System.getProperty("java.library.path");
        if (path != null) {
            for (String d : path.split(File.pathSeparator)) dirs.add(d);
        }
        for (String d : dirs) {
            for (String n : names) {
                File f = new File(d, n);
                if (f.isFile()) return f;
            }
        }
        return null;
    }

    private static List<String> enumerateNative() throws Exception {
        List<String> out = new ArrayList<String>();
        File file = libraryFile();
        if (file == null) return out;
        Class<?> libraryClass = Class.forName("com.sun.jna.NativeLibrary");
        Object library = libraryClass.getMethod("getInstance", String.class).invoke(null, file.getAbsolutePath());
        Class<?> functionClass = Class.forName("com.sun.jna.Function");
        Object function = libraryClass.getMethod("getFunction", String.class).invoke(library, "alcGetString");
        Class<?> pointerClass = Class.forName("com.sun.jna.Pointer");
        Method invoke = functionClass.getMethod("invokePointer", Object[].class);
        Object pointer = invoke.invoke(function, new Object[]{new Object[]{null, Integer.valueOf(ALL_DEVICES)}});
        if (pointer == null) return out;
        Method getByte = pointerClass.getMethod("getByte", long.class);
        java.io.ByteArrayOutputStream current = new java.io.ByteArrayOutputStream();
        long offset = 0;
        int guard = 0;
        while (guard++ < 65536) {
            byte b = ((Byte) getByte.invoke(pointer, Long.valueOf(offset++))).byteValue();
            if (b == 0) {
                if (current.size() == 0) break;
                String name = new String(current.toByteArray(), Charset.forName("UTF-8")).trim();
                if (!name.isEmpty() && !out.contains(name)) out.add(name);
                current.reset();
            } else {
                current.write(b);
            }
        }
        return out;
    }

    public static void select(String name) {
        try {
            ensureCore();
            PaletteConfig.audioDevice = name == null ? "" : name;
            PaletteConfig.save();
        } catch (RuntimeException ignored) {
        }
        final Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(new Runnable() {
            @Override
            public void run() {
                SoundHandler handler = mc.getSoundHandler();
                handler.onResourceManagerReload(mc.getResourceManager());
            }
        });
    }

    public static void create() throws LWJGLException {
        create(null, 44100, 60, false, true);
    }

    public static void create(String args, int frequency, int refresh, boolean sync) throws LWJGLException {
        create(args, frequency, refresh, sync, true);
    }

    public static void create(String args, int frequency, int refresh, boolean sync, boolean open) throws LWJGLException {
        String chosen = chosenName();
        if (!chosen.isEmpty()) {
            try {
                AL.create(chosen, frequency, refresh, sync, open);
                return;
            } catch (LWJGLException ignored) {
            } catch (IllegalStateException ignored) {
            }
        }
        AL.create(args, frequency, refresh, sync, open);
    }
}
