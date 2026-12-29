package caldoris.palette;

import caldoris.palette.core.Platform;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

public final class FabricPlatform implements Platform {
    @Override
    public Path gameDir() {
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public String gameVersion() {
        try {
            return FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
        } catch (RuntimeException e) {
            return "";
        }
    }

    @Override
    public String loaderId() {
        return "fabric";
    }
}
