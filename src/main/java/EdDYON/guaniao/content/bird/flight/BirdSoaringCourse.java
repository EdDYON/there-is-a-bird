package EdDYON.guaniao.content.bird.flight;

import EdDYON.guaniao.content.bird.BirdNaturalBehavior;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.PathfinderMob;

/** A remembered, slowly changing turn intention; randomness is sampled once per long flight phrase. */
public final class BirdSoaringCourse {
    private double heading, fromTurn, toTurn;
    private int age, duration, side = 1;
    private Vec3 routeTarget;
    private int routeTicks;

    public void reset(Vec3 direction, RandomSource random) {
        heading = Math.atan2(direction.z, direction.x);
        age = duration = 0;
        fromTurn = toTurn = 0;
        side = random.nextBoolean() ? 1 : -1;
        routeTarget = null;
        routeTicks = 0;
    }

    public Vec3 next(PathfinderMob bird) {
        Vec3 natural = next(bird.getRandom());
        if (routeTarget == null || --routeTicks <= 0
                || routeTarget.subtract(bird.position()).horizontalDistance() < 12) {
            BirdFlightProfile profile = ((BirdFlightAware)bird).birdFlightProfile();
            Vec3 forward = BirdFlightTargeting.normalizeHorizontal(bird.getDeltaMovement(), natural);
            Vec3 candidate = BirdFlightTargeting.findAirTarget(bird, profile, forward, false);
            if (candidate != null) routeTarget = candidate;
            routeTicks = candidate == null ? 30 : 100 + bird.getRandom().nextInt(81);
        }
        if (routeTarget == null) return BirdNaturalBehavior.socialHeading(bird, natural);
        Vec3 towards = BirdFlightTargeting.normalizeHorizontal(routeTarget.subtract(bird.position()), natural);
        return BirdFlightTargeting.normalizeHorizontal(BirdNaturalBehavior.socialHeading(bird,
                towards.scale(.88).add(natural.scale(.12))), towards);
    }

    public Vec3 next(RandomSource random) {
        if (age >= duration) {
            fromTurn = toTurn;
            duration = 150 + random.nextInt(111);
            age = 0;
            // Long shallow coast, a fuller bend, or occasionally a change of side.
            int phrase = random.nextInt(6);
            if (phrase == 0) side = -side;
            toTurn = phrase == 1 ? side * .0015 : side * (.010 + random.nextDouble() * .016);
        }
        double u = (double)++age / duration;
        double ease = u * u * (3 - 2 * u);
        heading += fromTurn + (toTurn - fromTurn) * ease;
        return new Vec3(Math.cos(heading), 0, Math.sin(heading));
    }
}
