package EdDYON.guaniao.client.entity;

import EdDYON.guaniao.content.bird.BirdHeadLookRules;
import EdDYON.guaniao.content.bird.BirdLifeSignals;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import org.joml.Quaternionf;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Native synchronized head angles, composed only for the duration of the head draw. */
public class BirdHeadTrackingRenderer<T extends Mob & GeoEntity> extends GeoEntityRenderer<T> {
    private final Map<T, Blend> headBlends = new WeakHashMap<>();
    private final BirdFlightPose flightPoses = new BirdFlightPose();
    private final BirdGroundLandingPose groundLandings = new BirdGroundLandingPose();
    private final BirdLifePose lifePoses = new BirdLifePose();
    private boolean measuringLanding;
    private double landingLift;

    @Override
    public void render(T bird, float yaw, float partial, PoseStack pose, MultiBufferSource source, int light) {
        var social = EdDYON.guaniao.content.village.GuardianSocialScene.timeline(bird);
        pose.pushPose();
        if (social != null) {
            var target = social.birdPosition(social.age(bird.level().getGameTime(), partial));
            pose.translate(target.x - Mth.lerp(partial, bird.xOld, bird.getX()),
                    target.y - Mth.lerp(partial, bird.yOld, bird.getY()),
                    target.z - Mth.lerp(partial, bird.zOld, bird.getZ()));
        }
        try { super.render(bird, yaw, partial, pose, source, light); } finally { pose.popPose(); }
    }

    public BirdHeadTrackingRenderer(EntityRendererProvider.Context context, GeoModel<T> model) {
        super(context, model);
        this.addRenderLayer(new BirdBeakLayer<>(this));
    }

    @Override
    protected void applyRotations(T bird, PoseStack pose, float age, float bodyYaw, float partialTick) {
        if (EdDYON.guaniao.content.village.GuardianSocialScene.active(bird))
            bodyYaw = Mth.rotLerp(partialTick, bird.yRotO, bird.getYRot());
        super.applyRotations(bird, pose, age, bodyYaw, partialTick);
        BirdFlightPose.Pose flight = flightPoses.sample(bird, partialTick);
        if (flight.active()) {
            double pivot = flight.pivotPixels() / 16.0;
            pose.translate(0, pivot, 0);
            pose.mulPose(Axis.XP.rotationDegrees(flight.pitch()));
            pose.mulPose(Axis.ZP.rotationDegrees(flight.bank()));
            pose.translate(0, -pivot, 0);
        }
    }

    @Override
    public void renderRecursively(PoseStack pose, T bird, GeoBone bone, RenderType renderType,
            MultiBufferSource source, VertexConsumer vertices, boolean reRender, float partialTick,
            int light, int overlay, float red, float green, float blue, float alpha) {
        BirdFlightPose.Pose flight = flightPoses.sample(bird, partialTick);
        boolean contactRoot = bone.getParent() == null && !measuringLanding && !reRender;
        if (contactRoot) {
            landingLift = 0;
            pose.pushPose();
            float perchDrop = lifePoses.perchDrop(bird, partialTick);
            if (perchDrop > .001) translateVertical(pose, -perchDrop);
            if (flight.active() && flight.flare() > .05F || flightPoses.needsContactClearance(bird)
                    || groundLandings.needsClearance(bird) || EdDYON.guaniao.content.village.GuardianSocialScene.active(bird) || BirdLifeSignals.phase(bird) != BirdLifeSignals.Phase.NONE || perchDrop > .001) {
                Matrix4f inverse = new Matrix4f(this.entityRenderTranslations).invert();
                BirdLifeSignals.Phase activity = BirdLifeSignals.phase(bird);
                double supportRise = activity == BirdLifeSignals.Phase.TEST_WATER || activity == BirdLifeSignals.Phase.SPLASH ? .32 : .12;
                BirdLandingClearance measure = new BirdLandingClearance(bird, inverse, partialTick, supportRise);
                measuringLanding = true;
                try {
                    this.renderRecursively(pose, bird, bone, renderType, ignored -> measure, measure, true,
                            partialTick, light, overlay, red, green, blue, alpha);
                } finally { measuringLanding = false; }
                landingLift = measure.lift();
                if (landingLift > 0) {
                    Matrix4f relative = inverse.mul(new Matrix4f(pose.last().pose())).invert();
                    Vector3f correction = relative.transformDirection(new Vector3f(0, (float)landingLift, 0));
                    pose.translate(correction.x, correction.y, correction.z);
                }
            }
        }
        BirdFlightPose.Offset offset = BirdFlightPose.offset(bird, bone, flight, bird.tickCount + partialTick);
        BirdFlightPose.Offset life = lifePoses.offset(bird, bone, flight, partialTick);
        if (life != null) offset = offset == null ? life : new BirdFlightPose.Offset(
                offset.x() + life.x(), offset.y() + life.y(), offset.z() + life.z());
        if (bone.getParent() == null) {
            float wet = BirdLifeSignals.wetness(bird);
            red *= 1 - wet * .14F; green *= 1 - wet * .12F; blue *= 1 - wet * .08F;
        }
        float x = bone.getRotX(), y = bone.getRotY(), z = bone.getRotZ();
        float px = bone.getPosX(), py = bone.getPosY(), pz = bone.getPosZ();
        float sx = bone.getScaleX(), sy = bone.getScaleY(), sz = bone.getScaleZ();
        boolean leg = BirdFlightPose.composeLandingBone(bone, flight);
        float groundDrop = groundLandings.drop(bird, bone, partialTick);
        if (groundDrop > 0) bone.setPosY(py - groundDrop * 16 / Math.max(.01F, this.scaleHeight));
        if (offset != null) {
            Quaternionf parent = parentRotation(bone.getParent());
            Quaternionf adjusted = new Quaternionf(parent).invert().rotateXYZ(offset.x(), offset.y(), offset.z())
                    .mul(parent).mul(new Quaternionf().rotationZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX()));
            setRotation(bone, adjusted);
        }
        try (var social = GuardianBirdSocialPose.apply(bird, bone, partialTick)) {
            renderWithHeadTracking(pose, bird, bone, renderType, source, vertices, reRender,
                    partialTick, light, overlay, red, green, blue, alpha);
        } finally {
            if (offset != null || leg) { bone.setRotX(x); bone.setRotY(y); bone.setRotZ(z); }
            if (leg) { bone.setPosX(px); bone.setPosY(py); bone.setPosZ(pz); }
            if (leg) { bone.setScaleX(sx); bone.setScaleY(sy); bone.setScaleZ(sz); }
            if (groundDrop > 0) bone.setPosY(py);
            if (contactRoot) pose.popPose();
        }
    }

    private void renderWithHeadTracking(PoseStack pose, T bird, GeoBone bone, RenderType renderType,
            MultiBufferSource source, VertexConsumer vertices, boolean reRender, float partialTick,
            int light, int overlay, float red, float green, float blue, float alpha) {
        if (!bone.getName().equalsIgnoreCase("head") || bird.level().getEntity(bird.getId()) != bird) {
            super.renderRecursively(pose, bird, bone, renderType, source, vertices, reRender,
                    partialTick, light, overlay, red, green, blue, alpha);
            return;
        }
        float bodyYaw = Mth.rotLerp(partialTick, bird.yBodyRotO, bird.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, bird.yHeadRotO, bird.yHeadRot);
        float yaw = Mth.clamp(-Mth.wrapDegrees(headYaw - bodyYaw), -60, 60);
        float pitch = Mth.clamp(-Mth.lerp(partialTick, bird.xRotO, bird.getXRot()), -35, 35);
        BirdLifeSignals.Phase phase = BirdLifeSignals.phase(bird);
        boolean lifeGaze = phase == BirdLifeSignals.Phase.PHOTO_LOOK || phase == BirdLifeSignals.Phase.PHOTO_PECK
                || phase == BirdLifeSignals.Phase.SEARCH || phase == BirdLifeSignals.Phase.PECK || phase == BirdLifeSignals.Phase.TUG;
        boolean allowed = !EdDYON.guaniao.content.village.GuardianSocialScene.active(bird) && (BirdHeadLookRules.canTrack(bird) || lifeGaze) && (!hasAuthoredHeadAction(bird) || lifeGaze)
                && Float.isFinite(yaw) && Float.isFinite(pitch);
        Blend blend = headBlends.computeIfAbsent(bird, ignored -> new Blend());
        if (blend.tick != bird.tickCount) {
            int elapsed = blend.tick == Integer.MIN_VALUE ? 1 : Mth.clamp(bird.tickCount - blend.tick, 1, 5);
            blend.tick = bird.tickCount;
            blend.previous = blend.weight;
            float target = allowed && Math.max(Math.abs(yaw), Math.abs(pitch)) > 0.5F ? 1 : 0;
            blend.weight = Mth.approach(blend.weight, target, 0.2F * elapsed);
        }
        float weight = allowed ? Mth.lerp(partialTick, blend.previous, blend.weight) : 0;
        if (weight < 0.001F) {
            super.renderRecursively(pose, bird, bone, renderType, source, vertices, reRender,
                    partialTick, light, overlay, red, green, blue, alpha);
            return;
        }
        float originalX = bone.getRotX(), originalY = bone.getRotY(), originalZ = bone.getRotZ();
        try {
            var bind = bone.getInitialSnapshot();
            // Some artists tilt the torso (e.g. the Java sparrow's upper body by 50 degrees).
            // Convert entity-space gaze into that parent's frame, rather than yawing around
            // its tilted local axis and unintentionally rolling the whole head sideways.
            Quaternionf parent = parentRotation(bone.getParent());
            Quaternionf target = new Quaternionf(parent).invert()
                    .rotateY(yaw * Mth.DEG_TO_RAD).rotateX(pitch * Mth.DEG_TO_RAD)
                    .mul(parent).rotateZYX(originalZ, lifeGaze ? originalY : bind.getRotY(), lifeGaze ? originalX : bind.getRotX());
            Quaternionf rotation = new Quaternionf().rotationZYX(originalZ, originalY, originalX)
                    .slerp(target, weight).normalize();
            setRotation(bone, rotation);
            super.renderRecursively(pose, bird, bone, renderType, source, vertices, reRender,
                    partialTick, light, overlay, red, green, blue, alpha);
        } finally {
            // Bones are shared between entities and passes. Never leave this bird's gaze behind.
            bone.setRotX(originalX);
            bone.setRotY(originalY);
            bone.setRotZ(originalZ);
        }
    }

    private static Quaternionf parentRotation(GeoBone bone) {
        if (bone == null) return new Quaternionf();
        return parentRotation(bone.getParent()).rotateZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX());
    }

    private void translateVertical(PoseStack pose, double amount) {
        Matrix4f relative = new Matrix4f(this.entityRenderTranslations).invert().mul(new Matrix4f(pose.last().pose())).invert();
        Vector3f correction = relative.transformDirection(new Vector3f(0, (float)amount, 0));
        pose.translate(correction.x, correction.y, correction.z);
    }

    private static void setRotation(GeoBone bone, Quaternionf q) {
        // Minecraft bundles JOML 1.10.5, whose ZYX extraction has an incorrect X
        // denominator. Extract the same Z-Y-X order that GeckoLib renders directly.
        bone.setRotX((float)Math.atan2(2 * (q.w * q.x + q.y * q.z), 1 - 2 * (q.x * q.x + q.y * q.y)));
        bone.setRotY((float)Math.asin(Mth.clamp(2 * (q.w * q.y - q.x * q.z), -1, 1)));
        bone.setRotZ((float)Math.atan2(2 * (q.w * q.z + q.x * q.y), 1 - 2 * (q.y * q.y + q.z * q.z)));
    }

    private boolean hasAuthoredHeadAction(T bird) {
        var manager = bird.getAnimatableInstanceCache().getManagerForId(getInstanceId(bird));
        for (var controller : manager.getAnimationControllers().values()) {
            var current = controller.getCurrentAnimation();
            if (current == null) continue;
            String name = current.animation().name();
            if (name.contains("idle_diff") || name.contains("preen") || name.contains("sleep")
                    || name.contains("eat") || name.contains("peck") || name.contains("dance")
                    || name.contains("bath") || name.contains("nectar") || name.contains("emotion")
                    || name.contains("attack") || name.contains("defecate") || name.contains("shake"))
                return true;
        }
        return false;
    }

    private static final class Blend {
        private int tick = Integer.MIN_VALUE;
        private float previous, weight;
    }
}
