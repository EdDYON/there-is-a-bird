package EdDYON.guaniao.content.bird.flight;

import EdDYON.guaniao.content.bird.BirdNaturalBehavior;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import java.util.WeakHashMap;

/** Shared airborne kinematics. Presentation never substitutes a different client-only route. */
public final class BirdFlightMotion {
    public record Style(double acceleration, double turnDegrees, float bankLimit, float pivotPixels,
                        double wingClearance) { }
    private static final Style GULL = new Style(.035, 4.2, 34, 8, .65);
    private static final Style DOVE = new Style(.040, 6.0, 32, 4.5F, .34);
    private static final Style CROW = new Style(.038, 5.2, 32, 8, .65);
    private static final Style HERON = new Style(.035, 4.0, 28, 6, .72);
    private static final Style KESTREL = new Style(.035, 4.0, 36, 5, .40);
    private static final Map<Mob, CruiseTurn> CRUISE_TURNS = new WeakHashMap<>();

    private BirdFlightMotion() { }

    public static Style style(Mob bird) {
        if (!(bird instanceof BirdFlightAware flying)) return null;
        BirdFlightProfile profile = flying.birdFlightProfile();
        if (profile == BirdFlightProfile.SEAGULL) return GULL;
        if (profile == BirdFlightProfile.COLUMBID) return DOVE;
        if (profile == BirdFlightProfile.CROW) return CROW;
        if (profile == BirdFlightProfile.NIGHT_HERON) return HERON;
        if (profile == BirdFlightProfile.KESTREL) return KESTREL;
        return null;
    }

    /** Extracted from the kestrel motor: turn the velocity itself, with bounded vector acceleration. */
    public static Vec3 advance(Vec3 current, Vec3 desired, double accelerationLimit,
                               double turnDegrees, float fallbackYaw) {
        double oldSpeed = current.horizontalDistance();
        double desiredSpeed = desired.horizontalDistance();
        double heading = oldSpeed > .05 ? Math.atan2(current.z, current.x)
                : Math.toRadians(fallbackYaw + 90.0);
        double desiredHeading = desiredSpeed > 1.0E-5 ? Math.atan2(desired.z, desired.x) : heading;
        double turn = Math.atan2(Math.sin(desiredHeading - heading), Math.cos(desiredHeading - heading));
        double maxTurn = Math.toRadians(turnDegrees / Math.max(1.0, oldSpeed / .65));
        heading += Mth.clamp(turn, -maxTurn, maxTurn);
        double speed = oldSpeed + Mth.clamp(desiredSpeed - oldSpeed, -accelerationLimit, accelerationLimit);
        double y = current.y + Mth.clamp(desired.y - current.y, -accelerationLimit, accelerationLimit);
        Vec3 candidate = new Vec3(Math.cos(heading) * speed, y, Math.sin(heading) * speed);
        Vec3 acceleration = candidate.subtract(current);
        if (acceleration.lengthSqr() > accelerationLimit * accelerationLimit)
            candidate = current.add(acceleration.normalize().scale(accelerationLimit));
        return candidate;
    }

    public static Vec3 steer(Mob bird, Vec3 desired, boolean approach) {
        if (!approach && bird instanceof BirdFlightAware flight && !flight.isBirdLanding() && !flight.isBirdEscaping())
            desired = desired.add(0, BirdNaturalBehavior.socialLift(bird), 0);
        Style style = style(bird);
        if (style == null || bird.onGround() || bird.isInWaterOrBubble()) {
            CRUISE_TURNS.remove(bird);
            return desired;
        }
        BirdFlightAware flying = (BirdFlightAware)bird;
        Vec3 current = bird.getDeltaMovement();
        double acceleration = approach ? .06 : flying.isBirdEscaping() ? .06 : style.acceleration;
        double turn = approach ? 14 : flying.isBirdEscaping() ? style.turnDegrees * 1.6 : style.turnDegrees;
        boolean cruise = !approach && !flying.isBirdEscaping();
        if (!cruise) CRUISE_TURNS.remove(bird);
        Vec3 next = cruise ? cruise(bird, current, desired)
                : advance(current, desired, acceleration, turn, bird.getYRot());
        if (approach) {
            // Vertical contact with the perch is intentional; vanilla travel owns the final landing.
            if (clear(bird, new Vec3(next.x, 0, next.z), 1, 0)) return next;
            return new Vec3(0, next.y, 0);
        }
        // Look ahead far enough to brake before wide wings reach a wall. Near a tight corridor,
        // keep the old avoidance intent authoritative rather than curving across it.
        if (clear(bird, next, 4, style.wingClearance)) return next;
        CRUISE_TURNS.remove(bird);
        Vec3 quicker = advance(current, desired, .07, 18, bird.getYRot());
        if (clear(bird, quicker, 3, style.wingClearance)) return quicker;
        Vec3 braking = advance(current, new Vec3(0, desired.y, 0), .075, 18, bird.getYRot());
        if (clear(bird, braking, 1, 0)) return braking;
        Vec3 vertical = new Vec3(0, Math.max(0, desired.y), 0);
        return clear(bird, vertical, 1, 0) ? vertical : Vec3.ZERO;
    }

    /** Cruise has angular momentum: enter the arc, hold it, then gently unwind. */
    public static Vec3 cruise(Mob bird, Vec3 current, Vec3 desired) {
        Style style = style(bird);
        if (style == null) return desired;
        CruiseTurn state = CRUISE_TURNS.computeIfAbsent(bird, ignored -> new CruiseTurn());
        Vec3 intent = state.intent(bird, desired, style);
        return state.advance(current, intent, style, bird.tickCount, bird.getYRot());
    }

    public static final class CruiseTurn {
        private int tick = Integer.MIN_VALUE;
        private double rate;
        private boolean avoiding;
        private Vec3 diversion, probePosition, originalDirection;
        private int nextProbe, holdUntil;

        private Vec3 intent(Mob bird, Vec3 desired, Style style) {
            Vec3 forward = desired.multiply(1, 0, 1).normalize();
            if (probePosition != null && bird.position().distanceToSqr(probePosition) > 16
                    || originalDirection != null && originalDirection.dot(forward) < .75) nextProbe = 0;
            if (bird.tickCount >= nextProbe) {
                nextProbe = bird.tickCount + 5;
                probePosition = bird.position();
                originalDirection = forward;
                boolean direct = forecast(bird, desired, style, false);
                if (direct && (diversion == null || bird.tickCount >= holdUntil)) diversion = null;
                else if (diversion == null || !forecast(bird, diversion, style, true)) {
                    Vec3 best = null;
                    double bestScore = Double.NEGATIVE_INFINITY;
                    int side = (bird.getUUID().getLeastSignificantBits() & 1) == 0 ? 1 : -1;
                    for (int angle : new int[]{0, 35, -35, 70, -70, 105, -105}) {
                        Vec3 turned = desired.yRot((float)Math.toRadians(angle * side));
                        for (double lift : new double[]{Math.max(0, desired.y), .14}) {
                            Vec3 candidate = new Vec3(turned.x, lift, turned.z);
                            if (!forecast(bird, candidate, style, true)) continue;
                            double score = candidate.multiply(1, 0, 1).normalize().dot(forward) * 4
                                    - Math.abs(lift - desired.y) * 4 - Math.abs(angle) * .004;
                            if (score > bestScore) { bestScore = score; best = candidate; }
                        }
                    }
                    diversion = best;
                    holdUntil = bird.tickCount + 24;
                    if (best == null) nextProbe = bird.tickCount + 10;
                }
            }
            avoiding = diversion != null;
            if (!avoiding) return desired;
            Vec3 horizontal = diversion.multiply(1, 0, 1).normalize().scale(desired.horizontalDistance());
            return new Vec3(horizontal.x, diversion.y, horizontal.z);
        }

        private boolean forecast(Mob bird, Vec3 desired, Style style, boolean diverting) {
            CruiseTurn future = new CruiseTurn();
            future.tick = bird.tickCount;
            future.rate = rate;
            future.avoiding = diverting;
            Vec3 velocity = bird.getDeltaMovement(), offset = Vec3.ZERO, lastProbe = Vec3.ZERO;
            int horizon = velocity.horizontalDistance() > .5 ? 40 : 36;
            for (int i = 1; i <= horizon; i++) {
                velocity = future.advance(velocity, desired, style, bird.tickCount + i, bird.getYRot());
                offset = offset.add(velocity);
                if (i % 3 != 0 && i != horizon) continue;
                AABB box = bird.getBoundingBox().deflate(.015).move(lastProbe)
                        .inflate(style.wingClearance, style.wingClearance * .4, style.wingClearance)
                        .expandTowards(offset.subtract(lastProbe));
                if (!clearBox(bird, box)) return false;
                lastProbe = offset;
            }
            return true;
        }

        public Vec3 advance(Vec3 current, Vec3 desired, Style style, int now, float yaw) {
            if (tick == Integer.MIN_VALUE || now - tick > 3 || now < tick
                    || current.horizontalDistance() < .08) rate = 0;
            tick = now;
            double heading = current.horizontalDistance() > .05 ? Math.atan2(current.z, current.x)
                    : Math.toRadians(yaw + 90);
            double goal = desired.horizontalDistance() > 1.0E-5 ? Math.atan2(desired.z, desired.x) : heading;
            double error = Math.atan2(Math.sin(goal - heading), Math.cos(goal - heading));
            double limit = Math.toRadians(style == HERON ? 1.6 : style == GULL ? 1.7
                    : style == DOVE ? 2.6 : style == CROW ? 2.2 : 2.0);
            if (avoiding) limit = Math.min(Math.toRadians(style.turnDegrees), limit * 1.6);
            double requested = Mth.clamp(error * .065, -limit, limit);
            double acceleration = Math.toRadians(style == HERON || style == GULL ? .065 : .10);
            if (avoiding) acceleration *= 2;
            rate += Mth.clamp((requested - rate) * .14, -acceleration, acceleration);
            // Exchanging altitude and airspeed is gradual, still bounded by the motor acceleration.
            double speed = desired.horizontalDistance() * Mth.clamp(1 - desired.y * 1.25, .86, 1.18);
            Vec3 course = new Vec3(Math.cos(heading + rate) * speed, desired.y,
                    Math.sin(heading + rate) * speed);
            return BirdFlightMotion.advance(current, course, style.acceleration, style.turnDegrees, yaw);
        }
    }

    /** Controlled flight owns acceleration, as in the kestrel motor; ground drag must not consume it. */
    public static boolean travel(Mob bird) {
        if (!bird.isNoGravity() || bird.isPassenger() || bird.isInWaterOrBubble()) return false;
        if (bird.isEffectiveAi()) bird.move(MoverType.SELF, bird.getDeltaMovement());
        bird.calculateEntityAnimation(false);
        return true;
    }

    /** Loaded, bounded collision probes only; shared by steering and near-obstacle pose reduction. */
    public static boolean clear(Mob bird, Vec3 movement, double ticks, double margin) {
        AABB corridor = bird.getBoundingBox().deflate(.015).inflate(margin, margin * .4, margin)
                .expandTowards(movement.scale(ticks));
        return clearBox(bird, corridor);
    }

    public static boolean clearBox(Mob bird, AABB corridor) {
        if (corridor.minY < bird.level().getMinBuildHeight() || corridor.maxY >= bird.level().getMaxBuildHeight()
                || !bird.level().getWorldBorder().isWithinBounds(corridor)) return false;
        for (int x = Mth.floor(corridor.minX - 1) >> 4; x <= Mth.floor(corridor.maxX + 1) >> 4; x++)
            for (int z = Mth.floor(corridor.minZ - 1) >> 4; z <= Mth.floor(corridor.maxZ + 1) >> 4; z++)
                if (bird.level() instanceof net.minecraft.server.level.ServerLevel server
                        ? server.getChunkSource().getChunkNow(x, z) == null : !bird.level().hasChunk(x, z)) return false;
        // Plan against visible foliage even when the optional physical leaf passage is enabled.
        if (bird.level().noCollision(null, corridor)) return true;
        // Preserve a way out for an existing bird that is already inside passable leaves.
        return !bird.level().noCollision(null, bird.getBoundingBox().deflate(.015))
                && bird.level().noCollision(bird, corridor);
    }

    /** Sign matches a model facing -Z, rendered with Minecraft's 180-yaw transform. */
    public static float bankDegrees(Vec3 previous, Vec3 current, double elapsedTicks,
                                    double effectiveGravity, float limit) {
        double speed = current.horizontalDistance();
        if (speed < .025 || previous.horizontalDistanceSqr() < .000625 || elapsedTicks <= 0) return 0;
        double cross = previous.x * current.z - previous.z * current.x;
        double dot = previous.x * current.x + previous.z * current.z;
        double turnRate = Math.atan2(cross, dot) / elapsedTicks;
        return Mth.clamp((float)-Math.toDegrees(Math.atan2(speed * turnRate, effectiveGravity)), -limit, limit);
    }
}
