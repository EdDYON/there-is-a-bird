package EdDYON.guaniao.client.entity.ostrich;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.client.camera.CameraClientCapture;
import EdDYON.guaniao.content.bird.ostrich.OstrichEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GuaniaoMod.MOD_ID, value = Dist.CLIENT)
public final class OstrichRidingCamera {
    private static final Motion MOTION = new Motion();
    private static OstrichEntity mount;
    private static Vec3 previousPosition;
    private static Vec3 previousNetworkPosition;

    private OstrichRidingCamera() { }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        OstrichEntity riding = ridingOstrich(minecraft);
        if (riding == null) {
            mount = null;
            previousPosition = previousNetworkPosition = null;
            MOTION.reset();
            return;
        }
        Vec3 position = riding.position();
        Vec3 networkPosition = riding.getPositionCodec().decode(0, 0, 0);
        if (riding != mount || previousPosition == null || !canSway(minecraft)) {
            mount = riding;
            previousPosition = position;
            previousNetworkPosition = networkPosition;
            MOTION.reset();
            return;
        }
        Vec3 movement = position.subtract(previousPosition);
        boolean trackingCorrection = networkPosition.distanceToSqr(previousNetworkPosition) > 4.0D;
        previousPosition = position;
        previousNetworkPosition = networkPosition;
        if (trackingCorrection || movement.lengthSqr() > 4.0D) {
            MOTION.reset();
            return;
        }
        MOTION.update(movement.x, movement.y, movement.z, riding.onGround(), riding.getModelRenderScale());
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (mount == null || ridingOstrich(minecraft) != mount || !canSway(minecraft)
                || event.getCamera().getEntity() != minecraft.player) return;
        Angles angles = MOTION.sample((float) event.getPartialTick());
        // Apply to this rendered view only; rider look/input angles remain untouched.
        event.setPitch(event.getPitch() + angles.pitch());
        event.setYaw(event.getYaw() + angles.yaw());
        event.setRoll(event.getRoll() + angles.roll());
    }

    private static OstrichEntity ridingOstrich(Minecraft minecraft) {
        if (minecraft.player == null || minecraft.level == null
                || !(minecraft.player.getVehicle() instanceof OstrichEntity bird)
                || bird.level() != minecraft.level || !bird.isAlive() || bird.isRemoved()) return null;
        return bird;
    }

    private static boolean canSway(Minecraft minecraft) {
        return minecraft.screen == null && !minecraft.isPaused()
                && minecraft.options.getCameraType().isFirstPerson()
                && minecraft.getCameraEntity() == minecraft.player
                && !CameraClientCapture.isViewfinderOpen() && !CameraClientCapture.isCleanCapturePending();
    }

    public record Angles(float pitch, float yaw, float roll) {
        private static final Angles ZERO = new Angles(0.0F, 0.0F, 0.0F);
    }

    /** Tick-based motion, kept separate from rendering so interpolation cannot advance the gait. */
    public static final class Motion {
        private double phase;
        private double previousVertical;
        private double previousHeading;
        private boolean hasHeading;
        private float strength;
        private float roughness;
        private float turn;
        private float slope;
        private Angles previous = Angles.ZERO;
        private Angles current = Angles.ZERO;

        public void reset() {
            phase = previousVertical = previousHeading = 0.0D;
            hasHeading = false;
            strength = roughness = turn = slope = 0.0F;
            previous = current = Angles.ZERO;
        }

        public void update(double dx, double dy, double dz, boolean onGround, float renderScale) {
            if (!Double.isFinite(dx) || !Double.isFinite(dy) || !Double.isFinite(dz)
                    || !Float.isFinite(renderScale) || dx * dx + dy * dy + dz * dz > 4.0D) {
                reset();
                return;
            }
            previous = current;
            double distance = Math.sqrt(dx * dx + dz * dz);
            boolean moving = distance > 0.002D;
            float scale = Mth.clamp(renderScale, 0.25F, 4.0F);
            float targetStrength = moving ? Mth.clamp((float) (distance / (0.24D * scale)), 0.15F, 1.0F) : 0.0F;
            if (!onGround) targetStrength *= 0.45F;
            strength = Mth.lerp(moving ? 0.35F : 0.28F, strength, targetStrength);
            if (strength < 0.003F) strength = 0.0F;

            float targetRoughness = moving
                    ? Mth.clamp((float) (Math.abs(dy) * 4.0D + Math.abs(dy - previousVertical) * 2.0D), 0.0F, 1.0F) : 0.0F;
            roughness = Mth.lerp(targetRoughness > roughness ? 0.4F : 0.18F, roughness, targetRoughness);
            previousVertical = dy;
            float targetTurn = 0.0F;
            float targetSlope = 0.0F;
            if (moving) {
                phase = (phase + distance * Math.PI * 2.0D / (2.6D * scale)) % (Math.PI * 2.0D);
                double heading = Math.atan2(dz, dx) * Mth.RAD_TO_DEG;
                if (hasHeading) targetTurn = Mth.clamp(Mth.wrapDegrees((float) (heading - previousHeading)) * 0.05F, -1.2F, 1.2F);
                previousHeading = heading;
                hasHeading = true;
                if (onGround) targetSlope = Mth.clamp((float) (Math.atan2(dy, distance) * Mth.RAD_TO_DEG * 0.065D), -2.0F, 2.0F);
            } else {
                hasHeading = false;
            }
            turn = Mth.lerp(0.25F, turn, targetTurn);
            slope = Mth.lerp(0.25F, slope, targetSlope);

            float stride = (float) Math.sin(phase);
            float step = (float) Math.sin(phase * 2.0D);
            current = new Angles(
                    Mth.clamp((step * (0.55F + roughness * 1.55F) - slope) * strength, -4.0F, 4.0F),
                    Mth.clamp(stride * (0.12F + roughness * 0.22F) * strength, -0.65F, 0.65F),
                    Mth.clamp((stride * (0.7F + roughness * 1.7F) - turn) * strength, -4.0F, 4.0F));
        }

        public Angles sample(float partialTick) {
            float partial = Mth.clamp(partialTick, 0.0F, 1.0F);
            return new Angles(Mth.lerp(partial, previous.pitch(), current.pitch()),
                    Mth.lerp(partial, previous.yaw(), current.yaw()),
                    Mth.lerp(partial, previous.roll(), current.roll()));
        }
    }
}
