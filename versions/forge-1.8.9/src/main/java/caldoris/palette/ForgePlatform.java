package caldoris.palette;

import caldoris.palette.core.Platform;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.nio.file.Path;

public final class ForgePlatform implements Platform {
    @Override
    public Path gameDir() {
        return Minecraft.getMinecraft().mcDataDir.toPath();
    }

    @Override
    public Path configDir() {
        return new File(Minecraft.getMinecraft().mcDataDir, "config").toPath();
    }

    @Override
    public String gameVersion() {
        return "1.8.9";
    }

    @Override
    public String loaderId() {
        return "forge";
    }
}
