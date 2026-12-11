package EdDYON.guaniao.client.entity;

import EdDYON.guaniao.content.village.GuardianSocialScene;
import java.util.Locale;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.cache.object.GeoBone;
import static EdDYON.guaniao.content.village.GuardianSocialTimeline.*;

/** Additive poses are scoped to a draw, so shared GeckoLib bones never retain another bird's pose. */
public final class GuardianBirdSocialPose {
    private GuardianBirdSocialPose() { }
    public static Scope apply(Mob bird, GeoBone bone, float partial) {
        var view = GuardianSocialScene.timeline(bird);
        if (view == null) return Scope.NONE;
        float t = view.age(bird.level().getGameTime(), partial);
        String name = bone.getName().toLowerCase(Locale.ROOT);
        boolean head = name.equals("head"), tail = name.equals("tail");
        float x = 0, y = 0, z = 0;
        if (view.kind() == Kind.FEED) {
            float dip = pulse(t, 86, 9) + .85F * pulse(t, 99, 8);
            if (head) { x -= .85F * dip; z += .17F * pulse(t, 32 + view.variant() * 2, 11); y += .30F * hold(t, 113, 123, 139, 151); }
            if (name.equals("body_up") || name.equals("waist") || name.equals("upbody")) x -= .15F * dip;
            if (tail) x += .17F * dip;
        } else if (view.perched(t)) {
            float look = pulse(t, 70 + view.variant() * 3, 13) - .7F * pulse(t, 95, 11);
            float balance = (float)Math.sin(t * .22) * .024F * hold(t, 44, 51, 106, 113);
            if (head) { z += look * .20F - balance; y += .28F * look; x += .10F * pulse(t, 82, 9); }
            if (name.equals("body_up") || name.equals("waist")) z += balance;
            if (tail) { z -= balance * 1.5F; x += .09F * pulse(t, 48, 7); }
        }
        return Math.abs(x) + Math.abs(y) + Math.abs(z) < .000001F ? Scope.NONE : new Scope(bone, x, y, z);
    }
    public static final class Scope implements AutoCloseable {
        private static final Scope NONE = new Scope();
        private final GeoBone bone;
        private final float x, y, z;
        private final boolean rotationChanged, positionChanged, scaleChanged;
        private Scope() { bone = null; x = y = z = 0; rotationChanged = positionChanged = scaleChanged = false; }
        private Scope(GeoBone bone, float dx, float dy, float dz) {
            this.bone = bone; x = bone.getRotX(); y = bone.getRotY(); z = bone.getRotZ();
            rotationChanged = bone.hasRotationChanged(); positionChanged = bone.hasPositionChanged(); scaleChanged = bone.hasScaleChanged();
            bone.setRotX(x + dx); bone.setRotY(y + dy); bone.setRotZ(z + dz);
        }
        @Override public void close() {
            if (bone == null) return;
            bone.setRotX(x); bone.setRotY(y); bone.setRotZ(z);
            // Setters mark bones as authored. Preserve the old markers too, otherwise
            // a completed fly clip cannot reset its unkeyed root back to the idle pose.
            bone.resetStateChanges();
            if (rotationChanged) bone.markRotationAsChanged();
            if (positionChanged) bone.markPositionAsChanged();
            if (scaleChanged) bone.markScaleAsChanged();
        }
    }
}
