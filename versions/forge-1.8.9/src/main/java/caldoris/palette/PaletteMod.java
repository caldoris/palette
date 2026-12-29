package caldoris.palette;

import caldoris.palette.core.Updates;
import caldoris.palette.core.Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod(modid = PaletteMod.MODID, name = "Palette", version = PaletteMod.VERSION, clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class PaletteMod {
    public static final String MODID = "palette";
    public static final String VERSION = "1.0";

    public static boolean bypass = false;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        Core.init(new ForgePlatform());
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(new BindHandler());
        FMLCommonHandler.instance().bus().register(this);
        Updates.resumePending();
    }

    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        if (event.gui == null || event.gui.getClass() != GuiOptions.class) return;
        if (bypass) {
            bypass = false;
            return;
        }
        event.gui = new SettingsScreen(Minecraft.getMinecraft().currentScreen);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null && mc.effectRenderer != null && mc.effectRenderer.getClass() == EffectRenderer.class) {
            mc.effectRenderer = new FilteringEffectRenderer(mc.theWorld, mc.getTextureManager());
        }
    }
}
