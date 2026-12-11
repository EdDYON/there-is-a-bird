package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.bird.columbid.SpottedDoveEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/** Observe the vanilla sneak state without client key code or extra input packets. */
@Mod.EventBusSubscriber(modid = GuaniaoMod.MOD_ID)
public final class SpottedDoveCourtshipEvents {
    private static final Map<ServerPlayer, Gesture> GESTURES = new WeakHashMap<>();
    private static final double AIM_COSINE = Math.cos(Math.toRadians(35.0D));
    private static final double HELD_TARGET_COSINE = Math.cos(Math.toRadians(45.0D));

    private SpottedDoveCourtshipEvents() { }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        Gesture gesture = GESTURES.computeIfAbsent(player, ignored -> new Gesture());
        boolean down = player.isShiftKeyDown();
        boolean pressed = down && !gesture.wasDown;
        gesture.wasDown = down;
        long now = player.level().getGameTime();
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isSleeping()
                || player.containerMenu != player.inventoryMenu || now - gesture.firstPress > 40L) {
            gesture.clear();
        }
        if (!pressed || !player.isAlive() || player.isSpectator() || player.isPassenger()
                || player.isSleeping() || player.containerMenu != player.inventoryMenu) return;

        SpottedDoveEntity target = aimedAt(player, gesture.target, HELD_TARGET_COSINE)
                ? gesture.target : findTarget(player);
        if (target == null) {
            gesture.clear();
            return;
        }
        if (target != gesture.target || gesture.presses == 0) {
            gesture.target = target;
            gesture.firstPress = now;
            gesture.presses = 0;
        }
        if (++gesture.presses >= 3) {
            target.tryStartPlayerCourtship(player);
            gesture.clear();
        }
    }

    private static boolean aimedAt(ServerPlayer player, SpottedDoveEntity bird, double cosine) {
        if (bird == null || bird.isRemoved() || !bird.canCourtPlayer(player)
                || player.distanceToSqr(bird) > 36.0D || !player.hasLineOfSight(bird)) return false;
        Vec3 towardBird = bird.getBoundingBox().getCenter().subtract(player.getEyePosition());
        return towardBird.lengthSqr() > 1.0E-6D
                && player.getLookAngle().dot(towardBird.normalize()) >= cosine;
    }

    private static SpottedDoveEntity findTarget(ServerPlayer player) {
        SpottedDoveEntity best = null;
        double bestScore = -Double.MAX_VALUE;
        for (SpottedDoveEntity bird : player.level().getEntitiesOfClass(SpottedDoveEntity.class,
                player.getBoundingBox().inflate(6.0D), bird -> aimedAt(player, bird, AIM_COSINE))) {
            Vec3 direction = bird.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
            double score = player.getLookAngle().dot(direction) - player.distanceToSqr(bird) * 0.0001D;
            if (score > bestScore) {
                bestScore = score;
                best = bird;
            }
        }
        return best;
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        GESTURES.remove(event.getEntity());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        GESTURES.clear();
    }

    private static final class Gesture {
        private boolean wasDown;
        private long firstPress;
        private int presses;
        private SpottedDoveEntity target;

        private void clear() {
            this.presses = 0;
            this.target = null;
        }
    }
}
