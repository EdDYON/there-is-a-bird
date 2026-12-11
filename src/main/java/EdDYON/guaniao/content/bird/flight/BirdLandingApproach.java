package EdDYON.guaniao.content.bird.flight;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-side landing guidance. Height and braking follow distance along a feasible approach. */
public final class BirdLandingApproach {
    public record Profile(double speed, double acceleration, double turn, double slope,
                          double wingRoom, float pivot, float flarePitch, float legSeconds) { }
    public record Step(Vec3 movement, boolean retry) { }
    private static final Profile SMALL = new Profile(.29, .045, 14, .65, .12, 2.5F, 14, .28F);
    private static final Profile PARROT = new Profile(.30, .040, 12, .58, .20, 3.5F, 18, .35F);
    private static final Profile LARGE_PARROT = new Profile(.34, .035, 9, .50, .40, 5, 17, .32F);
    private static final Profile DOVE = new Profile(.38, .040, 11, .55, .34, 4.5F, 15, .30F);
    private static final Profile CROW = new Profile(.38, .038, 10, .52, .50, 8, 16, .35F);
    private static final Profile HERON = new Profile(.40, .035, 8, .48, .72, 6, 12, .48F);
    private static final Profile GULL = new Profile(.45, .035, 8, .45, .65, 8, 15, .35F);
    private static final Profile RAPTOR = new Profile(.42, .040, 10, .55, .40, 5, 18, .40F);
    private static final Map<Mob, Route> ROUTES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Mob, PerchMotion> PERCH_MOTION = Collections.synchronizedMap(new WeakHashMap<>());

    private BirdLandingApproach() { }

    @Nullable
    public static Profile profile(Mob bird) {
        if (!(bird instanceof BirdFlightAware flying)) return null;
        BirdFlightProfile flight = flying.birdFlightProfile();
        if (flight == BirdFlightProfile.NIGHT_HERON) return HERON;
        if (flight == BirdFlightProfile.SEAGULL) return GULL;
        if (flight == BirdFlightProfile.COLUMBID) return DOVE;
        if (flight == BirdFlightProfile.CROW) return CROW;
        if (flight == BirdFlightProfile.KESTREL) return RAPTOR;
        if (flight == BirdFlightProfile.MACAW || flight == BirdFlightProfile.UMBRELLA_COCKATOO) return LARGE_PARROT;
        if (flight == BirdFlightProfile.BUDGERIGAR || flight == BirdFlightProfile.COCKATIEL) return PARROT;
        return SMALL;
    }

    public static void clear(Mob bird) {
        ROUTES.remove(bird);
        if (bird.onGround() || !(bird instanceof BirdFlightAware flight) || !flight.isBirdFlightActive())
            BirdLandingChoices.clear(bird);
    }

    @Nullable
    public static Vec3 reservedContact(Mob bird) {
        Route route = ROUTES.get(bird);
        return route == null || route.failed ? null : route.contact;
    }

    /** Activity owners use the actual selected contact when confirming touchdown. */
    public static Vec3 contactTarget(Mob bird, Vec3 requested) {
        Route route = ROUTES.get(bird);
        return route != null && route.destination.distanceToSqr(requested) < .36 && !route.failed ? route.contact : requested;
    }

    public static boolean isActive(Mob bird) { return ROUTES.containsKey(bird); }

    /** Server players can update their previous coordinates before the bird's AI runs. */
    public static Vec3 movingPerchVelocity(Mob bird, LivingEntity owner) {
        long tick = bird.level().getGameTime();
        PerchMotion sample = PERCH_MOTION.get(bird);
        if (sample == null || !sample.owner.equals(owner.getUUID()) || tick - sample.tick > 5 || tick < sample.tick) {
            PERCH_MOTION.put(bird, new PerchMotion(owner.getUUID(), owner.position(), tick));
            return Vec3.ZERO;
        }
        if (tick == sample.tick) return sample.velocity;
        Vec3 delta = owner.position().subtract(sample.position).scale(1.0 / (tick - sample.tick));
        sample.velocity = delta.lengthSqr() > 2.25 ? Vec3.ZERO : delta;
        sample.position = owner.position(); sample.tick = tick;
        return sample.velocity;
    }

    /** Allows existing behavior owners to keep their validated destination during a broad turn. */
    public static boolean retains(Mob bird, Vec3 target) {
        Route route = ROUTES.get(bird);
        return target != null && route != null && route.destination.distanceToSqr(target) < .16 && !route.failed;
    }

    public static boolean needsNewTarget(Mob bird) {
        Route route = ROUTES.get(bird);
        return route != null && route.failed;
    }

    public static boolean canPlan(Mob bird, Vec3 target) {
        Profile profile = profile(bird);
        Vec3 contact = profile == null ? null : contactPoint(bird, target);
        return contact != null && !plan(bird, target, contact, profile).failed;
    }

    /** The caller remains the sole writer of velocity and owns touchdown and behavior transitions. */
    public static Step step(Mob bird, Vec3 target, double requestedSpeed) {
        Profile profile = profile(bird);
        if (profile == null || bird.level().isClientSide || !finite(target)) return new Step(Vec3.ZERO, true);
        if (bird.level() instanceof net.minecraft.server.level.ServerLevel server
                && server.getChunkSource().getChunkNow(Mth.floor(target.x) >> 4, Mth.floor(target.z) >> 4) == null) {
            ROUTES.put(bird, new Route(target, target, bird.tickCount));
            return new Step(brake(bird, profile), true);
        }
        BirdLandingChoices.Decision decision = BirdLandingChoices.resolve(bird, target, contactPoint(bird, target));
        Vec3 contact = decision.contact();
        if (decision.goingAround() && !decision.retry()) {
            Route waiting = new Route(target, contact == null ? target : contact, bird.tickCount);
            waiting.failed = false;
            waiting.capturing = true;
            ROUTES.put(bird, waiting);
            Vec3 forward = BirdFlightTargeting.normalizeHorizontal(bird.getDeltaMovement(), bird.getLookAngle());
            Vec3 desired = forward.scale(profile.speed * .85).add(0, .13, 0);
            Vec3 movement = BirdFlightMotion.advance(bird.getDeltaMovement(), desired,
                    profile.acceleration, profile.turn, bird.getYRot());
            if (!BirdFlightMotion.clearBox(bird, bird.getBoundingBox().deflate(.015).expandTowards(movement.scale(3))))
                movement = brake(bird, profile);
            return new Step(movement, false);
        }
        if (contact == null || decision.retry()) {
            ROUTES.put(bird, new Route(target, target, bird.tickCount));
            return new Step(brake(bird, profile), true);
        }
        Step result = guide(bird, target, contact, requestedSpeed, profile, Vec3.ZERO, false);
        if (result.retry()) BirdLandingChoices.obstructed(bird);
        return result;
    }

    /** A player's existing attachment anchor, with world-space momentum matched before contact. */
    public static Step stepMoving(Mob bird, Vec3 target, Vec3 matchingVelocity, double requestedSpeed) {
        Profile profile = profile(bird);
        if (profile == null || bird.level().isClientSide || !finite(target) || !finite(matchingVelocity))
            return new Step(Vec3.ZERO, true);
        return guide(bird, target, target, requestedSpeed, profile, matchingVelocity, true);
    }

    private static Step guide(Mob bird, Vec3 target, Vec3 contact, double requestedSpeed,
                              Profile profile, Vec3 matchingVelocity, boolean moving) {
        Vec3 relativePosition = contact.subtract(bird.position());
        if (moving && relativePosition.horizontalDistance() < 3 && Math.abs(relativePosition.y) < .75) {
            // A moving perch needs a damped final capture in its own frame, after the descending entry.
            Route capture = new Route(target, contact, bird.tickCount);
            capture.failed = false;
            capture.capturing = true;
            ROUTES.put(bird, capture);
            double distance = relativePosition.length();
            double speed = Math.min(Mth.clamp(requestedSpeed, .16, profile.speed),
                    Math.min(distance * .33, Math.sqrt(profile.acceleration * distance)));
            Vec3 desired = distance < 1.0E-6 ? Vec3.ZERO : relativePosition.scale(speed / distance);
            Vec3 next = accelerate(bird.getDeltaMovement().subtract(matchingVelocity), desired, profile.acceleration)
                    .add(matchingVelocity);
            if (!BirdFlightMotion.clearBox(bird, bird.getBoundingBox().deflate(.015).expandTowards(next))) {
                capture.failed = true;
                return new Step(brake(bird, profile), true);
            }
            return new Step(next, false);
        }
        Route route = ROUTES.get(bird);
        if (moving && route != null && !route.failed && !route.capturing && route.destination.distanceToSqr(target) < 1)
            route.shift(target.subtract(route.destination));
        if (route == null || route.capturing || route.destination.distanceToSqr(target) > .16
                || bird.tickCount - route.lastTick > 3 || route.contact.distanceToSqr(contact) > .01) {
            route = plan(bird, target, contact, profile);
            ROUTES.put(bird, route);
        }
        route.lastTick = bird.tickCount;
        if (route.failed) return new Step(brake(bird, profile), true);
        Vec3 position = bird.position();
        double height = position.y - contact.y;
        double horizontal = position.subtract(contact).horizontalDistance();
        route.advance(position);
        if (route.progress > route.bestProgress + .12) {
            route.bestProgress = route.progress;
            route.progressTick = bird.tickCount;
        } else if (bird.tickCount - route.progressTick > 60) {
            route.failed = true;
            return new Step(brake(bird, profile), true);
        }
        double remaining = route.length[route.length.length - 1] - route.progress;
        boolean contactPhase = horizontal < .65 && height > -.20 && height < .42;
        // A displacement or a missed approach is replanned; it never becomes a high vertical settle.
        if (route.distanceToPath > 2.5 || remaining < .7 && height > .65
                || remaining < .10 && !contactPhase) {
            if (++route.misses > 2) route.failed = true;
            else {
                Route replacement = plan(bird, target, contact, profile);
                replacement.misses = route.misses;
                ROUTES.put(bird, replacement);
                route = replacement;
            }
            return new Step(brake(bird, profile), route.failed);
        }
        double speed = Mth.clamp(requestedSpeed, .16, profile.speed);
        Vec3 aim = route.pointAt(route.progress + Mth.clamp(speed * 5, .65, 2.0));
        Vec3 offset = aim.subtract(position);
        speed = Math.min(speed, Math.sqrt(Math.max(0, profile.acceleration * remaining)));
        Vec3 desired = offset.lengthSqr() < 1.0E-8 ? Vec3.ZERO : offset.normalize().scale(speed);
        if (contactPhase) {
            // The feet are already within reach: absorb the remaining motion rather than orbiting.
            Vec3 finalOffset = contact.subtract(position);
            desired = finalOffset.scale(.42);
            double limit = Math.min(speed, .16);
            if (desired.length() > limit && limit > 0) desired = desired.normalize().scale(limit);
            if (horizontal < .22) desired = new Vec3(desired.x, Math.min(desired.y, -.035), desired.z);
        }
        if (moving && contactPhase) desired = contact.subtract(position).scale(.42);
        Vec3 relative = bird.getDeltaMovement().subtract(matchingVelocity);
        Vec3 next = (contactPhase ? accelerate(relative, desired, profile.acceleration)
                : BirdFlightMotion.advance(relative, desired, profile.acceleration, profile.turn, bird.getYRot()))
                .add(matchingVelocity);
        if (!contactPhase) {
            AABB preview = envelope(bird, bird.position(), contact, profile)
                    .expandTowards(next.x * 3, height > .6 ? next.y * 3 : 0, next.z * 3);
            if (!BirdFlightMotion.clearBox(bird, preview)) {
                route.failed = true;
                return new Step(brake(bird, profile), true);
            }
        }
        AABB swept = bird.getBoundingBox().deflate(.015).expandTowards(next);
        if (!BirdFlightMotion.clearBox(bird, swept)) {
            // Downward support contact is intentional. Side walls still invalidate the approach.
            boolean touchingSupport = contactPhase && next.y < 0
                    && BirdFlightMotion.clearBox(bird, bird.getBoundingBox().deflate(.015)
                            .expandTowards(next.x, 0, next.z));
            if (!touchingSupport) {
                route.failed = true;
                return new Step(brake(bird, profile), true);
            }
        }
        return new Step(next, false);
    }

    @Nullable
    static Vec3 contactPoint(Mob bird, Vec3 target) {
        BlockPos below = BlockPos.containing(target.x, target.y - .10, target.z);
        if (!(bird.level() instanceof net.minecraft.server.level.ServerLevel server)) return null;
        for (int x = (below.getX() - 1) >> 4; x <= (below.getX() + 1) >> 4; x++)
            for (int z = (below.getZ() - 1) >> 4; z <= (below.getZ() + 1) >> 4; z++)
                if (server.getChunkSource().getChunkNow(x, z) == null) return null;
        var state = bird.level().getBlockState(below);
        var shape = state.getCollisionShape(bird.level(), below);
        // Tall collision shapes (fences/walls) extend into the air cell above their block.
        if (shape.isEmpty()) {
            below = below.below();
            state = bird.level().getBlockState(below);
            shape = state.getCollisionShape(bird.level(), below);
        }
        if (shape.isEmpty() || !bird.level().getFluidState(below.above()).isEmpty()) return null;
        double top = below.getY() + shape.max(Direction.Axis.Y);
        if (Math.abs(top - target.y) > .60) return null;
        return new Vec3(target.x, top, target.z);
    }

    private static Route plan(Mob bird, Vec3 destination, Vec3 contact, Profile profile) {
        Vec3 start = bird.position();
        Vec3 delta = contact.subtract(start);
        double distance = delta.horizontalDistance(), height = Math.max(0, -delta.y);
        Vec3 direct = BirdFlightTargeting.normalizeHorizontal(delta, bird.getLookAngle());
        Vec3 forward = BirdFlightTargeting.normalizeHorizontal(bird.getDeltaMovement(), direct);
        double speed = Math.max(.16, bird.getDeltaMovement().horizontalDistance());
        double radius = speed / Math.toRadians(profile.turn);
        Route best = null;
        if (distance > height / (profile.slope * 1.7) || height < .65) {
            double lead = Math.min(Math.max(radius, distance * .28), Math.max(1, distance * .48));
            double finalLead = Math.min(Math.max(.65, distance * .30), 6);
            Vec3 c1 = start.add(forward.scale(lead)).add(0, Mth.clamp(bird.getDeltaMovement().y * 3, -.4, .6), 0);
            Vec3 c2 = contact.subtract(direct.scale(finalLead)).add(0,
                    Math.max(.08, Math.min(Math.max(.08, height * .65), Math.min(.40, finalLead * .10))), 0);
            best = candidate(bird, destination, contact, start, c1, c2, profile);
        }
        // An offset, descending return arc gives a high bird room to lose altitude and turn.
        // Opposite sides are tested deterministically, without loading chunks or random mid-flight jitter.
        double reach = Math.max(Math.max(3, radius * 2.5), Math.max(height / profile.slope, distance * .55));
        for (int attempt = 0; best == null && attempt < 8; attempt++) {
            double side = ((attempt + bird.getId()) & 1) == 0 ? 1 : -1;
            double span = reach * (1 + (attempt / 2) * .45);
            Vec3 right = new Vec3(forward.z, 0, -forward.x);
            Vec3 c1 = start.add(forward.scale(span)).subtract(right.scale(span * .40 * side))
                    .add(0, Math.min(.4, height * .03), 0);
            Vec3 c2 = contact.add(forward.scale(span)).add(right.scale(span * .85 * side))
                    .add(0, Math.max(.12, Math.min(.40, height * .65)), 0);
            best = candidate(bird, destination, contact, start, c1, c2, profile);
        }
        return best == null ? new Route(destination, contact, bird.tickCount) : best;
    }

    @Nullable
    private static Route candidate(Mob bird, Vec3 destination, Vec3 contact, Vec3 start,
                                   Vec3 c1, Vec3 c2, Profile profile) {
        double estimate = start.distanceTo(c1) + c1.distanceTo(c2) + c2.distanceTo(contact);
        int count = Mth.clamp((int)Math.ceil(estimate / .6), 12, 240);
        Vec3[] points = new Vec3[count + 1];
        double[] length = new double[count + 1];
        AABB previousEnvelope = null;
        for (int i = 0; i <= count; i++) {
            double t = (double)i / count, u = 1 - t;
            Vec3 point = start.scale(u * u * u).add(c1.scale(3 * u * u * t))
                    .add(c2.scale(3 * u * t * t)).add(contact.scale(t * t * t));
            points[i] = point;
            AABB box = envelope(bird, point, contact, profile);
            if (!BirdFlightMotion.clearBox(bird, box)) return null;
            if (i > 0) {
                Vec3 segment = point.subtract(points[i - 1]);
                if (point.y > contact.y + .5 && -segment.y > segment.horizontalDistance() * profile.slope * 1.7) return null;
                if (!BirdFlightMotion.clearBox(bird, box.minmax(previousEnvelope))) return null;
                length[i] = length[i - 1] + segment.length();
            }
            previousEnvelope = box;
        }
        return new Route(destination, contact, bird.tickCount, points, length);
    }

    private static AABB envelope(Mob bird, Vec3 point, Vec3 contact, Profile profile) {
        double height = point.y - contact.y;
        double room = profile.wingRoom * Mth.clamp(height / 1.5, .15, 1);
        double overhead = profile.wingRoom * .65 * Mth.clamp(height / 1.5, .35, 1);
        return bird.getBoundingBox().move(point.subtract(bird.position())).deflate(.015)
                .inflate(room, 0, room).expandTowards(0, overhead, 0);
    }

    private static Vec3 brake(Mob bird, Profile profile) {
        Vec3 desired = new Vec3(0, Math.max(0, bird.getDeltaMovement().y), 0);
        Vec3 result = accelerate(bird.getDeltaMovement(), desired, profile.acceleration * 1.5);
        return BirdFlightMotion.clearBox(bird, bird.getBoundingBox().deflate(.015).expandTowards(result)) ? result : Vec3.ZERO;
    }

    private static Vec3 accelerate(Vec3 current, Vec3 desired, double limit) {
        Vec3 change = desired.subtract(current);
        return current.add(change.lengthSqr() > limit * limit ? change.normalize().scale(limit) : change);
    }

    private static boolean finite(Vec3 point) {
        return point != null && Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
    }

    private static final class Route {
        Vec3 destination, contact;
        Vec3[] points;
        double[] length;
        int lastTick, segment, misses, progressTick;
        double progress, distanceToPath, bestProgress;
        boolean failed, capturing;

        Route(Vec3 destination, Vec3 contact, int tick) {
            this.destination = destination; this.contact = contact; this.lastTick = this.progressTick = tick; this.failed = true;
        }

        Route(Vec3 destination, Vec3 contact, int tick, Vec3[] points, double[] length) {
            this.destination = destination; this.contact = contact; this.lastTick = this.progressTick = tick;
            this.points = points; this.length = length;
        }

        void advance(Vec3 position) {
            double best = Double.MAX_VALUE, along = progress;
            int next = segment;
            for (int i = Math.max(0, segment - 1); i < Math.min(points.length - 1, segment + 12); i++) {
                Vec3 delta = points[i + 1].subtract(points[i]);
                double t = Mth.clamp(position.subtract(points[i]).dot(delta) / Math.max(1.0E-9, delta.lengthSqr()), 0, 1);
                double distance = position.distanceToSqr(points[i].add(delta.scale(t)));
                if (distance < best) { best = distance; along = length[i] + delta.length() * t; next = i; }
            }
            progress = Math.max(progress, along); segment = Math.max(segment, next); distanceToPath = Math.sqrt(best);
        }

        Vec3 pointAt(double along) {
            for (int i = segment; i < points.length - 1; i++) {
                if (length[i + 1] >= along) return points[i].lerp(points[i + 1],
                        Mth.clamp((along - length[i]) / Math.max(1.0E-9, length[i + 1] - length[i]), 0, 1));
            }
            return contact;
        }

        void shift(Vec3 displacement) {
            destination = destination.add(displacement); contact = contact.add(displacement);
            for (int i = 0; i < points.length; i++) points[i] = points[i].add(displacement);
            progress = Math.max(0, progress - displacement.length());
            while (segment > 0 && length[segment] > progress) --segment;
        }
    }

    private static final class PerchMotion {
        final java.util.UUID owner;
        Vec3 position, velocity = Vec3.ZERO;
        long tick;

        PerchMotion(java.util.UUID owner, Vec3 position, long tick) {
            this.owner = owner; this.position = position; this.tick = tick;
        }
    }
}
