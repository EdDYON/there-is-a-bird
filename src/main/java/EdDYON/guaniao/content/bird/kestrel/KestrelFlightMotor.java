package EdDYON.guaniao.content.bird.kestrel;

import EdDYON.guaniao.content.bird.flight.BirdFlightMotion;
import EdDYON.guaniao.content.bird.flight.BirdLandingApproach;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** One server-side writer for airborne velocity and facing. Behaviors only submit intent. */
public final class KestrelFlightMotor {
    public enum Mode {
        CRUISE(0.035, 4), LAUNCH(0.040, 7), HOVER(0.055, 6), DIVE(0.065, 4),
        RECOVER(0.045, 6), LAND(0.050, 5), OWNER_PERCH(0.050, 10), FLEE(0.060, 10), FOLLOW(0.045, 7), FETCH(0.045, 6);
        public final double acceleration;
        public final double turnDegrees;
        Mode(double acceleration, double turnDegrees) {
            this.acceleration = acceleration;
            this.turnDegrees = turnDegrees;
        }
    }

    public record Intent(Mode mode, Vec3 target, double speed, double minY, double maxY,
                         double arrivalRadius, Vec3 matchingVelocity, @Nullable Vec3 lookTarget) { }
    @Nullable private Intent intent;
    @Nullable private Mode previousMode;
    @Nullable private Vec3 previousPosition;
    @Nullable private Vec3 detour;
    @Nullable private Vec3 detourDirection;
    private int detourTicks;
    private int stationaryTicks;
    private int recoveryCooldown;

    public void beginTick() { this.intent = null; }
    public void request(Intent intent) { this.intent = intent; }

    public void tick(KestrelEntity bird) {
        Intent request = this.intent;
        if (request == null || bird.isPassenger() || !bird.isAlive()) {
            this.resetAvoidance();
            return;
        }
        if (this.previousMode != request.mode()) this.resetAvoidance();
        this.previousMode = request.mode();
        bird.getNavigation().stop();
        bird.setNoGravity(true);
        Vec3 current = bird.getDeltaMovement();
        boolean landing = request.mode() == Mode.LAND || request.mode() == Mode.OWNER_PERCH;
        Vec3 desired = desiredVelocity(bird.position(), current, request);
        Vec3 next;
        if (landing) {
            next = (request.mode() == Mode.OWNER_PERCH
                    ? BirdLandingApproach.stepMoving(bird, request.target(), request.matchingVelocity(), request.speed())
                    : BirdLandingApproach.step(bird, request.target(), request.speed())).movement();
        } else {
            BirdLandingApproach.clear(bird);
            desired = this.steerAroundObstacles(bird, desired, request);
            next = request.mode() == Mode.CRUISE && this.detour == null
                    ? BirdFlightMotion.cruise(bird, current, desired)
                    : advance(current, desired, request.mode(), bird.getYRot());
        }
        // Contact safety wins over inertia; keep turning even when translation must stop.
        boolean blocked = !landing && !clear(bird, next, 1.0D);
        if (blocked) {
            Vec3 vertical = new Vec3(0, next.y, 0);
            next = clear(bird, vertical, 1.0D) ? vertical : Vec3.ZERO;
        }
        bird.setDeltaMovement(next);
        bird.hasImpulse = true;
        double horizontal = next.horizontalDistance();
        float yaw = bird.getYRot();
        if (blocked && desired.horizontalDistanceSqr() > 1.0E-6D) {
            float targetYaw = (float)Math.toDegrees(Math.atan2(desired.z, desired.x)) - 90.0F;
            yaw += Mth.clamp(Mth.wrapDegrees(targetYaw - yaw),
                    (float)-request.mode().turnDegrees, (float)request.mode().turnDegrees);
        } else if (request.lookTarget() != null && horizontal < 0.08D) {
            Vec3 look = request.lookTarget().subtract(bird.position());
            if (look.horizontalDistanceSqr() > 1.0E-6D) {
                float targetYaw = (float)Math.toDegrees(Math.atan2(look.z, look.x)) - 90.0F;
                yaw += Mth.clamp(Mth.wrapDegrees(targetYaw - yaw), -3.0F, 3.0F);
            }
        } else if (horizontal > 1.0E-5D) {
            yaw = (float)Math.toDegrees(Math.atan2(next.z, next.x)) - 90.0F;
        }
        bird.setYRot(yaw);
        bird.yBodyRot = yaw;
        bird.setYHeadRot(yaw);
        float pitch = horizontal < 0.08D ? 0.0F
                : Mth.clamp((float)-Math.toDegrees(Math.atan2(next.y, horizontal)), -65.0F, 40.0F);
        bird.setXRot(Mth.approach(bird.getXRot(), pitch, 4.0F));
    }

    public static Vec3 desiredVelocity(Vec3 position, Vec3 current, Intent request) {
        Vec3 delta = request.target().subtract(position);
        double distance = delta.length();
        if (request.mode() == Mode.DIVE) {
            // Preserve the committed three-dimensional line even on a steep dive.
            // Ease near impact so the recovery can flatten before ground contact.
            Vec3 dive = delta.scale(Math.min(0.22D, request.speed() / Math.max(distance, 1.0E-5D)));
            if (dive.y < request.minY()) dive = dive.scale(request.minY() / dive.y);
            if (dive.y > request.maxY()) dive = dive.scale(request.maxY() / dive.y);
            return dive.add(request.matchingVelocity());
        }
        double horizontal = delta.horizontalDistance();
        double speed = request.speed();
        if (request.arrivalRadius() > 0) speed *= Math.min(1.0D, distance / request.arrivalRadius());
        // Brake before a reversal instead of tracing a tight circle around an arrival point.
        if (request.arrivalRadius() > 0 && current.horizontalDistance() > 0.05D && horizontal > 1.0E-5D) {
            double alignment = (delta.x * current.x + delta.z * current.z) / (horizontal * current.horizontalDistance());
            speed *= 0.15D + 0.85D * Math.max(0.0D, alignment);
        }
        Vec3 horizontalVelocity = horizontal < 1.0E-5D ? Vec3.ZERO
                : new Vec3(delta.x, 0, delta.z).scale(speed / horizontal);
        return horizontalVelocity.add(0, Mth.clamp(delta.y * 0.16D, request.minY(), request.maxY()), 0)
                .add(request.matchingVelocity());
    }

    /** Bounded vector acceleration plus bounded heading; also used by numerical regressions. */
    public static Vec3 advance(Vec3 current, Vec3 desired, Mode mode, float fallbackYaw) {
        return BirdFlightMotion.advance(current, desired, mode.acceleration, mode.turnDegrees, fallbackYaw);
    }

    private static boolean clear(KestrelEntity bird, Vec3 movement, double ticks) {
        var corridor = bird.getBoundingBox().deflate(0.015D).expandTowards(movement.scale(ticks));
        if (corridor.minY < bird.level().getMinBuildHeight() || corridor.maxY >= bird.level().getMaxBuildHeight()
                || !bird.level().getWorldBorder().isWithinBounds(corridor)) return false;
        // Collision shapes may inspect neighbors. Keep that margin loaded before probing.
        for (int x = Mth.floor(corridor.minX - 1) >> 4; x <= Mth.floor(corridor.maxX + 1) >> 4; x++)
            for (int z = Mth.floor(corridor.minZ - 1) >> 4; z <= Mth.floor(corridor.maxZ + 1) >> 4; z++)
                if (!bird.level().hasChunk(x, z)) return false;
        return bird.level().noCollision(bird, corridor);
    }

    private void resetAvoidance() {
        this.previousMode = null;
        this.previousPosition = null;
        this.detour = null;
        this.detourDirection = null;
        this.detourTicks = 0;
        this.stationaryTicks = 0;
        this.recoveryCooldown = 0;
    }

    private Vec3 steerAroundObstacles(KestrelEntity bird, Vec3 desired, Intent request) {
        Vec3 position = bird.position();
        if (this.previousPosition != null && position.distanceToSqr(this.previousPosition) < 0.000225D
                && desired.lengthSqr() > 0.01D) ++this.stationaryTicks;
        else this.stationaryTicks = 0;
        this.previousPosition = position;
        if (this.recoveryCooldown > 0) --this.recoveryCooldown;
        if (this.detour != null) {
            --this.detourTicks;
            boolean directClear = clear(bird, desired, 4.0D);
            if (this.detourTicks <= 0 || !this.clearDetour(bird, this.detour.subtract(position))
                    || this.detourTicks < 68 && directClear) {
                this.detour = null;
            } else if (position.distanceToSqr(this.detour) < 0.12D) {
                // A broad canopy can require several local segments in the same direction.
                // Do not turn back toward the blocked destination at every short waypoint.
                Vec3 continuation = this.detourDirection.scale(2.5D);
                if (!directClear && this.clearDetour(bird, continuation)) {
                    this.detour = position.add(continuation);
                    this.detourTicks = 80;
                } else this.detour = null;
            }
        }
        if (this.detour != null) return this.detourVelocity(bird, request);

        Vec3 steered = this.avoidObstacles(bird, desired);
        if (this.recoveryCooldown == 0 && desired.lengthSqr() > 0.01D
                && (steered.lengthSqr() < 1.0E-6D || this.stationaryTicks >= 12)) {
            // A remembered short route prevents switching sides before the bird can turn.
            this.detour = this.findDetour(bird, desired);
            this.recoveryCooldown = 10;
            this.detourTicks = 80;
            this.stationaryTicks = 0;
            if (this.detour != null) {
                this.detourDirection = this.detour.subtract(position).normalize();
                return this.detourVelocity(bird, request);
            }
        }
        return steered;
    }

    private Vec3 detourVelocity(KestrelEntity bird, Intent request) {
        return desiredVelocity(bird.position(), bird.getDeltaMovement(),
                new Intent(request.mode(), this.detour, Math.min(0.32D, request.speed()),
                        -0.22D, 0.22D, 1.5D, Vec3.ZERO, null));
    }

    private boolean clearDetour(KestrelEntity bird, Vec3 movement) {
        if (!clear(bird, movement, 1.0D)) return false;
        // Descending out of a canopy must not introduce a water or lava landing.
        return movement.y >= 0 || !bird.level().containsAnyLiquid(
                bird.getBoundingBox().expandTowards(movement));
    }

    @Nullable
    private Vec3 findDetour(KestrelEntity bird, Vec3 desired) {
        Vec3 forward = desired.multiply(1, 0, 1);
        if (forward.horizontalDistanceSqr() < 1.0E-6D) {
            double yaw = Math.toRadians(bird.getYRot());
            forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        } else forward = forward.normalize();
        Vec3 aim = desired.normalize();
        int side = (bird.getId() & 1) == 0 ? 1 : -1;
        for (double distance : new double[]{2.5D, 1.25D}) {
            Vec3 best = null;
            double bestScore = -Double.MAX_VALUE;
            // Pure vertical exits also work when a tree trunk leaves no forward clearance.
            for (int turn : new int[]{0, 45, -45, 90, -90, 135, -135, 180, 360, -360}) {
                for (double climb : new double[]{0, 0.6D, -0.6D}) {
                    if (Math.abs(turn) == 360 && climb != 0) continue;
                    Vec3 direction = Math.abs(turn) == 360 ? new Vec3(0, turn > 0 ? 1 : -1, 0)
                            : forward.yRot((float)Math.toRadians(turn * side)).add(0, climb, 0).normalize();
                    Vec3 movement = direction.scale(distance);
                    if (!this.clearDetour(bird, movement)) continue;
                    double score = direction.dot(aim) * 2.0D - Math.abs(direction.y) * 0.2D
                            - Math.min(180, Math.abs(turn)) * 0.001D;
                    if (score > bestScore) { bestScore = score; best = bird.position().add(movement); }
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    private Vec3 avoidObstacles(KestrelEntity bird, Vec3 desired) {
        Vec3 probe = bird.getDeltaMovement().scale(0.65D).add(desired.scale(0.35D));
        if (clear(bird, probe, 4.0D) && clear(bird, desired, 4.0D)) return desired;
        Vec3 best = Vec3.ZERO;
        double bestScore = -Double.MAX_VALUE;
        for (int turn : new int[]{0, -25, 25, -45, 45}) {
            for (double climb : new double[]{0.0D, 0.22D}) {
                Vec3 candidate = desired.yRot((float)Math.toRadians(turn));
                candidate = new Vec3(candidate.x, Math.max(candidate.y, climb == 0 ? -1 : climb), candidate.z);
                if (!clear(bird, candidate, 4.0D)) continue;
                double score = -candidate.distanceToSqr(desired) - Math.abs(turn) * 0.001D;
                if (score > bestScore) { bestScore = score; best = candidate; }
            }
        }
        return best;
    }
}
