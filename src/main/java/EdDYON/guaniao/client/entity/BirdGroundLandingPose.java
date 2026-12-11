package EdDYON.guaniao.client.entity;

import EdDYON.guaniao.content.bird.cassowary.CassowaryEntity;
import EdDYON.guaniao.content.bird.kiwi.KiwiEntity;
import EdDYON.guaniao.content.bird.ostrich.OstrichEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.cache.object.GeoBone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.Consumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A brief torso compression after a real fall. Leg branches and server movement remain planted. */
public final class BirdGroundLandingPose {
    private final Map<Mob, Impact> samples = new WeakHashMap<>();
    private float lastDrop;
    private double lastLift;
    private boolean measuring;

    public float drop(Mob bird, GeoBone bone, float partial) {
        String torso = bird instanceof CassowaryEntity ? "body"
                : bird instanceof KiwiEntity || bird instanceof OstrichEntity ? "upbody" : "";
        if (!bone.getName().equals(torso) || bird.level().getEntity(bird.getId()) != bird) return 0;
        if (!bird.isAlive() || bird.isPassenger() || bird.isVehicle() || bird.isInWaterOrBubble()) return lastDrop = 0;
        Impact sample = sample(bird);
        float age = bird.tickCount + partial - sample.impact;
        if (age < 0 || age >= 10 || bird.getDeltaMovement().y > .06) return lastDrop = 0;
        float phase = age / 10;
        return lastDrop = sample.amplitude * Mth.sin(phase * Mth.PI) * (float)Math.exp(-.75 * phase);
    }

    public boolean needsClearance(Mob bird) {
        if (!(bird instanceof KiwiEntity || bird instanceof CassowaryEntity || bird instanceof OstrichEntity)
                || bird.level().getEntity(bird.getId()) != bird || !bird.isAlive()
                || bird.isPassenger() || bird.isVehicle() || bird.isInWaterOrBubble()) return false;
        Impact sample = sample(bird);
        return bird.onGround() && bird.tickCount - sample.impact < 40;
    }

    /** Match the rendered feet to support while the authored idle pose takes over from a fall. */
    public void renderRoot(PoseStack pose, Mob bird, GeoBone bone, float partial, Matrix4f entityBase,
                           boolean reRender, Runnable draw, Consumer<VertexConsumer> measureDraw) {
        if (reRender || measuring) { draw.run(); return; }
        lastLift = 0;
        if (!needsClearance(bird)) { draw.run(); return; }
        pose.pushPose();
        try {
            Matrix4f inverse = new Matrix4f(entityBase).invert();
            BirdLandingClearance measure = new BirdLandingClearance(bird, inverse, partial);
            measuring = true;
            try { measureDraw.accept(measure); }
            finally { measuring = false; }
            lastLift = measure.lift();
            if (lastLift > 0) {
                Vector3f correction = inverse.mul(new Matrix4f(pose.last().pose())).invert()
                        .transformDirection(new Vector3f(0, (float)lastLift, 0));
                pose.translate(correction.x, correction.y, correction.z);
            }
            draw.run();
        } finally { pose.popPose(); }
    }

    private Impact sample(Mob bird) {
        Impact sample = samples.computeIfAbsent(bird, ignored -> new Impact());
        if (sample.tick != bird.tickCount) {
            double vertical = sample.tick != Integer.MIN_VALUE && bird.tickCount - sample.tick <= 4
                    ? bird.getY() - sample.y : bird.getDeltaMovement().y;
            if (!bird.onGround()) sample.fallSpeed = Math.min(sample.fallSpeed, vertical);
            if (bird.onGround() && !sample.grounded) {
                if (sample.fallSpeed < -.08) {
                    sample.amplitude = Math.min(.08F, bird.getBbHeight() * .035F)
                            * Mth.clamp((float)-sample.fallSpeed / .7F, .25F, 1);
                    sample.impact = bird.tickCount;
                }
                sample.fallSpeed = 0;
            }
            sample.grounded = bird.onGround(); sample.tick = bird.tickCount; sample.y = bird.getY();
        }
        return sample;
    }

    private static final class Impact {
        int tick = Integer.MIN_VALUE, impact = -1000;
        double y, fallSpeed;
        float amplitude;
        boolean grounded;
    }
}
