package EdDYON.guaniao.content.effect;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.registry.GuaniaoMobEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Reduces pressure from a quiet observer, without suppressing damage or predator responses. */
@Mod.EventBusSubscriber(modid = GuaniaoMod.MOD_ID)
public final class QuietObservationEffect extends MobEffect {
    public static final int DURATION_TICKS = 45 * 20;
    public static final double DISTANCE_SCALE = 0.8D;
    private static final double CLOSE_DISTANCE = 2.0D;

    public QuietObservationEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x6589BC);
    }

    public static boolean isQuiet(Player player) {
        return player != null && player.isAlive() && !player.isSpectator()
                && player.hasEffect(GuaniaoMobEffects.QUIET_OBSERVATION.get())
                && player.onGround() && !player.isSprinting() && !player.isSwimming()
                && !player.isFallFlying() && player.getDeltaMovement().horizontalDistanceSqr() <= 0.0625D;
    }

    public static double scareDistance(Player player, double usualDistance) {
        return isQuiet(player)
                ? Math.min(usualDistance, Math.max(CLOSE_DISTANCE, usualDistance * DISTANCE_SCALE))
                : usualDistance;
    }

    public static double perceivedDistanceSqr(LivingEntity bird, Player player) {
        double distance = bird.distanceToSqr(player);
        return distance > CLOSE_DISTANCE * CLOSE_DISTANCE && isQuiet(player)
                ? distance / (DISTANCE_SCALE * DISTANCE_SCALE) : distance;
    }

    public static double perceivedDistance(Player player, double distance) {
        return distance > CLOSE_DISTANCE && isQuiet(player) ? distance / DISTANCE_SCALE : distance;
    }

    /** Rank each observer separately so a quiet player cannot conceal a louder neighbour. */
    public static Player findNearestPlayer(LivingEntity bird, double radius) {
        Player nearest = null;
        double closest = radius * radius;
        for (Player player : bird.level().players()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            double distance = perceivedDistanceSqr(bird, player);
            if (distance < closest) {
                closest = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide) player.removeEffect(GuaniaoMobEffects.QUIET_OBSERVATION.get());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamageByPlayer(LivingHurtEvent event) {
        if (!event.getEntity().level().isClientSide && event.getAmount() > 0
                && event.getSource().getEntity() instanceof Player player) {
            player.removeEffect(GuaniaoMobEffects.QUIET_OBSERVATION.get());
        }
    }
}
