package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.bird.BirdHeadLookRules;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GuaniaoMod.MOD_ID)
public final class BirdHeadLookEvents {
    private BirdHeadLookEvents() { }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob bird)) return;
        BirdSpecies species = BirdSpecies.from(bird);
        if (species == null || species == BirdSpecies.CASSOWARY || species == BirdSpecies.OSTRICH) return;
        if (bird.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof WatchPlayerGoal))
            bird.goalSelector.addGoal(9, new WatchPlayerGoal(bird));
    }

    private static final class WatchPlayerGoal extends LookAtPlayerGoal {
        private final Mob bird;
        private WatchPlayerGoal(Mob bird) {
            super(bird, Player.class, 8.0F, 0.05F);
            this.bird = bird;
        }
        @Override public boolean canUse() { return BirdHeadLookRules.canTrack(bird) && super.canUse(); }
        @Override public boolean canContinueToUse() {
            return BirdHeadLookRules.canTrack(bird) && super.canContinueToUse();
        }
    }
}
