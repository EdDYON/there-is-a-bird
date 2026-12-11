package EdDYON.guaniao.content.bird.redstart;

import net.minecraft.world.phys.Vec3;

/** The authored 1.5-second catch translation, sampled by the server rather than added twice by the model. */
public final class RedstartPounceMotion {
    private RedstartPounceMotion() { }
    private static final double[] TIME = {0.0, 0.0833, 0.1667, 0.25, 0.5, 1.0, 1.0833, 1.25, 1.5};
    private static final double[] HEIGHT = {0, -1, 2.88, 6, 8, 8, 1, 0, 0};
    private static final double[] BACK = {0, 0, 1.78, 3.61, 4, -1, -0.81, 0, 0};
    private static final double[] SCALE_TIME = {0.0, 0.0833, 0.1667, 0.3333, 0.5, 0.6667, 0.8333, 1.0, 1.0833, 1.25, 1.5};
    private static final double[] SCALE_Y = {1, 1, 1.2, 1, 1, 1, 1, 1, 1.2, 1, 1};
    private static final double[] SCALE_Z = {1, 1, 0.9, 1, 1, 1, 1, 1, 0.9, 1, 1};

    public static Vec3 offset(double seconds, double renderScale) {
        double t = Math.max(0, Math.min(1.5D, seconds));
        double y = Math.max(0, sample(TIME, HEIGHT, t)) * sample(SCALE_TIME, SCALE_Y, t);
        double z = sample(TIME, BACK, t) * sample(SCALE_TIME, SCALE_Z, t);
        return new Vec3(0, y * renderScale / 16.0D, z * renderScale / 16.0D);
    }
    private static double sample(double[] times, double[] values, double t) {
        if (t <= times[0]) return values[0];
        for (int i = 0; i < times.length - 1; ++i) if (t <= times[i + 1]) {
            double u = (t - times[i]) / (times[i + 1] - times[i]);
            double a = values[Math.max(0, i - 1)], b = values[i];
            double c = values[i + 1], d = values[Math.min(values.length - 1, i + 2)];
            return 0.5D * (2 * b + (-a + c) * u + (2 * a - 5 * b + 4 * c - d) * u * u
                    + (-a + 3 * b - 3 * c + d) * u * u * u);
        }
        return values[values.length - 1];
    }
}
