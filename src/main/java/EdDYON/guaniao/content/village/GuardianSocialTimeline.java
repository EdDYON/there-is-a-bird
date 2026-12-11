package EdDYON.guaniao.content.village;

import java.util.UUID;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** One shared clock and contact geometry for the two actors, on both logical sides. */
public record GuardianSocialTimeline(UUID keeper, UUID bird, Kind kind, int variant, long started,
        Vec3 origin, Vec3 birdStart, Vec3 landing, float yaw) {
    public enum Kind { FEED, ARMS, HEAD }
    public int duration() { return 160 + variant * 6; }
    public float age(long time, float partial) { return Math.max(0, (time - started + partial) * 160F / duration()); }
    public boolean expired(long time) { return time >= started + duration(); }
    public static float ease(float t, float from, float to) {
        float x = Mth.clamp((t - from) / (to - from), 0, 1);
        return x * x * (3 - 2 * x);
    }
    public static float hold(float t, float a, float b, float c, float d) {
        return ease(t, a, b) * (1 - ease(t, c, d));
    }
    public static float pulse(float t, float middle, float width) {
        float x = Mth.clamp(1 - Math.abs(t - middle) / width, 0, 1);
        return x * x * (3 - 2 * x);
    }
    public Vec3 local(double right, double up, double forward) {
        double angle = yaw * Mth.DEG_TO_RAD;
        return new Vec3(Math.cos(angle) * right - Math.sin(angle) * forward, up,
                Math.sin(angle) * right + Math.cos(angle) * forward);
    }
    public Vec3 keeperPosition(float t) {
        double distance = kind == Kind.HEAD ? 1.8 * ease(t, 58, 112) : 0;
        return origin.add(local(0, 0, distance));
    }
    public float lean(float t) {
        return switch (kind) {
            case FEED -> .065F * hold(t, 10, 24, 104, 125);
            case ARMS -> .095F * hold(t, 12, 33, 115, 140);
            case HEAD -> .025F * hold(t, 40, 50, 112, 127);
        };
    }
    public float headPitch(float t) {
        return switch (kind) {
            case FEED -> .35F * hold(t, 6, 24, 101, 128) + .11F * pulse(t, 124, 9);
            case ARMS -> .27F * hold(t, 24, 48, 110, 136) + .06F * pulse(t, 85, 10);
            case HEAD -> .075F * pulse(t, 51, 11);
        };
    }
    public float headRoll(float t) {
        return (kind == Kind.HEAD ? .065F * pulse(t, 54, 14)
                : kind == Kind.ARMS ? -.055F * pulse(t, 82 + variant * 3, 16) : 0);
    }
    public Vec3 perch(float t) {
        // Exact vanilla VillagerModel mesh, including its 0.9375 renderer scale.
        // Arms remain the original single folded ModelPart at (0,3,-1), rotation -0.75.
        double y, z, x = 0;
        if (kind == Kind.ARMS) {
            double angle = -.75 + lean(t);
            y = 3 + 5.7 * Math.cos(angle) + 2 * Math.sin(angle);
            z = -1 + 5.7 * Math.sin(angle) - 2 * Math.cos(angle);
        } else {
            double pitch = headPitch(t), roll = headRoll(t);
            y = -10.65 * Math.cos(pitch) * Math.cos(roll);
            x = 10.65 * Math.cos(pitch) * Math.sin(roll);
            z = -10.65 * Math.sin(pitch);
        }
        return keeperPosition(t).add(local(-x * .9375 / 16,
                (24.016 - y) * .9375 / 16 + .008, -z * .9375 / 16 + (kind == Kind.ARMS ? .012 : 0)));
    }
    public boolean perched(float t) { return (kind == Kind.ARMS || kind == Kind.HEAD) && t >= 43 && t <= 113; }
    public boolean airborne(float t) {
        return (kind == Kind.ARMS || kind == Kind.HEAD) && (t >= 15 && t < 43 || t > 113 && t < 143);
    }
    public boolean flying(float t) {
        return airborne(t) && (t < 39 || t > 113 && t < 139);
    }
    public boolean moving(float t) {
        return kind == Kind.FEED && t >= 40 && t < 77;
    }
    public Vec3 birdPosition(float t) {
        if (kind == Kind.ARMS || kind == Kind.HEAD) {
            if (t < 15) return birdStart;
            if (t < 43) return arc(birdStart, perch(t), ease(t, 15, 43), kind == Kind.HEAD ? .82 : .45);
            if (t <= 113) return perch(t);
            if (t < 143) return arc(perch(113), landing, ease(t, 113, 143), kind == Kind.HEAD ? .90 : .44);
            return landing;
        }
        return birdStart.lerp(landing, ease(t, 40, 77));
    }
    private static Vec3 arc(Vec3 a, Vec3 b, float u, double rise) {
        return a.lerp(b, u).add(0, Math.sin(Math.PI * u) * rise, 0);
    }
    public float birdYaw(float t) {
        if (perched(t)) return yaw + (kind == Kind.ARMS ? 90 : 0);
        Vec3 delta = birdPosition(t + .5F).subtract(birdPosition(Math.max(0, t - .5F)));
        if (delta.horizontalDistanceSqr() > .00001) return (float)Math.toDegrees(Math.atan2(-delta.x, delta.z));
        return kind == Kind.FEED ? yaw + 165 : yaw;
    }
}
