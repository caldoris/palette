package caldoris.palette.core;

public final class Core {
    private Core() {
    }

    private static volatile Platform platform;

    public static void init(Platform p) {
        platform = p;
    }

    public static boolean initialised() {
        return platform != null;
    }

    public static Platform platform() {
        Platform p = platform;
        if (p == null) throw new IllegalStateException("Palette core was not initialised");
        return p;
    }
}
