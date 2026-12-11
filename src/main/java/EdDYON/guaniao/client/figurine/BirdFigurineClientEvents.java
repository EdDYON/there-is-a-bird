package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.registry.GuaniaoBlockEntityTypes;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class BirdFigurineClientEvents {
    private BirdFigurineClientEvents() { }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GuaniaoBlockEntityTypes.BIRD_FIGURINE.get(),BirdFigurineRenderer::new);
        event.registerBlockEntityRenderer(GuaniaoBlockEntityTypes.AVIAN_HARMONY.get(),AvianHarmonyRenderer::new);
        event.registerBlockEntityRenderer(GuaniaoBlockEntityTypes.AVIAN_ALTAR.get(),AvianAltarRenderer::new);
        event.registerBlockEntityRenderer(GuaniaoBlockEntityTypes.NIGHT_HERON_SCULPTURE.get(),AvianSculptureRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener)manager -> { BirdFigurineVisuals.clear(); AvianSculptureVisuals.clear(); AvianHarmonyVisuals.clear(); });
    }
}
