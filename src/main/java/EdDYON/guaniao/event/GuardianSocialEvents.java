package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.village.GuardianSocialScene;
import EdDYON.guaniao.content.village.GuardianBirdLeading;
import net.minecraft.server.level.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID)
public final class GuardianSocialEvents {
    private GuardianSocialEvents() { }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) GuardianSocialScene.tick(level);
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer) GuardianSocialScene.snapshot(event.getTarget(), viewer);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide) { GuardianSocialScene.removed(event.getEntity()); GuardianBirdLeading.removed(event.getEntity()); }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof net.minecraft.world.level.Level level) { GuardianSocialScene.unload(level); GuardianBirdLeading.unload(level); }
    }
}
