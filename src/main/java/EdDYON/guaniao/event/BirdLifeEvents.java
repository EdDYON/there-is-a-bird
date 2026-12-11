package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.bird.BirdLifeBehavior;
import EdDYON.guaniao.content.bird.BirdLifeSignals;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GuaniaoMod.MOD_ID)
public final class BirdLifeEvents {
    private BirdLifeEvents() { }
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof PathfinderMob bird)) return;
        BirdSpecies species = BirdSpecies.from(bird);
        if (species == null || species == BirdSpecies.HUMMINGBIRD || species == BirdSpecies.CASSOWARY
                || species == BirdSpecies.OSTRICH) return;
        if (bird.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof BirdLifeBehavior.SceneGoal))
            bird.goalSelector.addGoal(6, new BirdLifeBehavior.SceneGoal(bird));
    }
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!event.getEntity().level().isClientSide && event.getEntity() instanceof Mob bird
                && BirdSpecies.from(bird) != null) BirdLifeBehavior.tick(bird);
    }
    @SubscribeEvent
    public static void onTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && BirdSpecies.from(event.getTarget()) != null)
            BirdLifeSignals.sendSnapshot(event.getTarget(), player);
    }
}
