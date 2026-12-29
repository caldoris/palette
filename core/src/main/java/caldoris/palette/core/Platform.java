package caldoris.palette.core;

import java.nio.file.Path;

public interface Platform {
    Path gameDir();

    Path configDir();

    String gameVersion();

    String loaderId();
}
