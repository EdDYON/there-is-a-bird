package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.bird.BirdNaturalBehavior;
import EdDYON.guaniao.content.bird.command.CommandableBird;
import EdDYON.guaniao.content.bird.hummingbird.HummingbirdEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GuaniaoMod.MOD_ID)
public final class BirdNaturalBehaviorEvents {
    private BirdNaturalBehaviorEvents() { }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof PathfinderMob bird)
                || BirdSpecies.from(bird) == null || bird instanceof HummingbirdEntity) return;
        if (bird.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.getGoal() instanceof BirdNaturalBehavior.QuietGoal)) return;
        bird.goalSelector.addGoal(8, new BirdNaturalBehavior.QuietGoal(bird));
        bird.goalSelector.addGoal(8, new BirdNaturalBehavior.SocialDepartureGoal(bird));
        if (bird instanceof TamableAnimal tame && bird instanceof CommandableBird)
            bird.goalSelector.addGoal(2, new BirdNaturalBehavior.NearbyActivityGoal(tame));
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!event.getEntity().level().isClientSide && event.getEntity() instanceof Mob bird
                && BirdSpecies.from(bird) != null && !(bird instanceof HummingbirdEntity)) BirdNaturalBehavior.observe(bird);
    }
}
