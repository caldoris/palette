package caldoris.palette.core;

import java.nio.file.Path;

public interface ModInfo {
    String id();

    String version();

    Path jar();

    String contact(String key);
}
