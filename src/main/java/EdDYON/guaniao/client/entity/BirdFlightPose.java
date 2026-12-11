package EdDYON.guaniao.client.entity;

import EdDYON.guaniao.content.bird.flight.BirdFlightAware;
import EdDYON.guaniao.content.bird.flight.BirdFlightMotion;
import EdDYON.guaniao.content.bird.flight.BirdLandingApproach;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.cache.object.GeoBone;

/** Render-only attitude from measured travel, independent of gaze and authored wing timing. */
public final class BirdFlightPose {
    public record Pose(float bank, float pitch, float glide, float room, float pivotPixels, float flare, float contact, boolean active) { }
    public record Offset(float x, float y, float z) { }
    public static final Pose EMPTY = new Pose(0, 0, 0, 1, 0, 0, 0, false);
    private final Map<Mob, Sample> samples = new WeakHashMap<>();

    public <T extends Mob & GeoEntity> Pose sample(T bird, float partial) {
        BirdLandingApproach.Profile landing = BirdLandingApproach.profile(bird);
        if (landing == null || bird.level().getEntity(bird.getId()) != bird) return EMPTY;
        Sample s = samples.computeIfAbsent(bird, ignored -> new Sample());
        float renderTime = bird.tickCount + partial;
        if (s.renderTime == renderTime && s.cached != null) return s.cached;
        BirdFlightMotion.Style style = BirdFlightMotion.style(bird);
        boolean soaringPose = style != null;
        if (style == null) style = new BirdFlightMotion.Style(landing.acceleration(), landing.turn(),
                20, landing.pivot(), landing.wingRoom());
        if (s.tick != bird.tickCount) {
            int elapsed = s.tick == Integer.MIN_VALUE ? 1 : bird.tickCount - s.tick;
            Vec3 position = bird.position();
            boolean active = bird.isAlive() && !bird.onGround() && !bird.isPassenger()
                    && !bird.isInWaterOrBubble() && ((BirdFlightAware)bird).isBirdFlightActive();
            if (!active && s.airborne && !bird.isPassenger()) {
                s.contactTicks = 12;
                s.lastLandingTick = bird.tickCount;
                s.nextProbe = bird.tickCount;
            }
            s.airborne = active;
            if ((s.onSupport || bird.onGround()) && s.flare > .25F && !s.contacted) { s.contactTicks = 12; s.contacted = true; }
            if (!s.nearGround || s.velocity.y > .06) s.contacted = false;
            boolean absorbing = s.nearGround && s.contactTicks > 0 && !bird.isPassenger();
            if (s.contactTicks > 0) --s.contactTicks;
            Vec3 measured = s.position != null && elapsed > 0 && elapsed <= 4
                    ? position.subtract(s.position).scale(1.0 / elapsed) : bird.getDeltaMovement();
            if (measured.lengthSqr() > 4 || elapsed < 0 || elapsed > 4) {
                measured = Vec3.ZERO;
                s.velocity = Vec3.ZERO;
                s.bank = s.pitch = s.bankVelocity = 0;
            }
            Vec3 previous = s.velocity;
            s.velocity = s.position == null ? measured : previous.scale(.55).add(measured.scale(.45));
            s.position = position;
            s.tick = bird.tickCount;
            s.previousBank = s.bank;
            s.previousPitch = s.pitch;
            s.previousGlide = s.glide;
            s.previousFlare = s.flare;
            s.previousContact = s.contact;
            if ((active || absorbing || s.contactTicks > 0) && (s.nextProbe <= bird.tickCount)) {
                s.room = BirdFlightMotion.clear(bird, Vec3.ZERO, 0, style.wingClearance()) ? 1 : .2F;
                s.nearGround = !BirdFlightMotion.clear(bird, new Vec3(0, -.95, 0), 1, 0);
                s.atFeet = !BirdFlightMotion.clear(bird, new Vec3(0, -.45, 0), 1, 0);
                s.onSupport = !BirdFlightMotion.clear(bird, new Vec3(0, -.08, 0), 1, 0);
                s.nextProbe = bird.tickCount + 3;
            }
            BirdFlightAware flying = (BirdFlightAware)bird;
            Vec3 anchor = flying.birdLandingAnchor();
            boolean movingContact = anchor != null && bird.position().distanceToSqr(anchor) < 2.25;
            boolean landingPose = flying.isBirdLanding() || s.nearGround && s.velocity.y < -.005
                    && s.velocity.horizontalDistance() < landing.speed() * 1.2 || movingContact;
            if (active && landingPose && s.velocity.y <= .02) s.lastLandingTick = bird.tickCount;
            float limit = style.bankLimit() + (flying.isBirdEscaping() ? 5 : 0);
            float targetBank = active && (soaringPose || landingPose) ? BirdFlightMotion.bankDegrees(previous, s.velocity,
                    Math.max(1, elapsed), .034, limit) : 0;
            float targetPitch = active && (soaringPose || landingPose) && s.velocity.horizontalDistance() > .035
                    ? Mth.clamp((float)Math.toDegrees(Math.atan2(s.velocity.y, s.velocity.horizontalDistance())),
                            -flying.birdFlightProfile().maxPitchDegrees(), flying.birdFlightProfile().maxPitchDegrees()) : 0;
            float restraint = s.room * (s.nearGround ? .20F
                    : landingPose && s.velocity.horizontalDistance() < .27 ? .35F : 1);
            targetBank *= restraint;
            // Tick-based filtering and partial-tick interpolation keep the response independent of FPS.
            s.bankVelocity += (targetBank - s.bank) * .075F - s.bankVelocity * .48F;
            s.bankVelocity = Mth.clamp(s.bankVelocity, -1.7F, 1.7F);
            s.bank = Mth.clamp(s.bank + s.bankVelocity, -limit, limit);
            s.flare = Mth.approach(s.flare, active && landingPose && (s.nearGround || movingContact) ? 1 : 0,
                    Mth.clamp(.05F / landing.legSeconds(), .08F, .20F));
            float brakingPitch = landing.flarePitch() * s.flare
                    * Mth.clamp((float)s.velocity.horizontalDistance() / .16F, 0, 1);
            s.pitch = Mth.lerp(.26F, s.pitch, targetPitch * (1 - .9F * s.flare) + brakingPitch);
            s.contact = Mth.approach(s.contact, s.atFeet && (active && landingPose || absorbing) ? 1 : 0, .18F);
            s.pitch *= 1 - s.contact * .75F;
            s.glide = Mth.approach(s.glide, active && gliding(bird) ? 1 : 0, .2F);
            if (absorbing) {
                s.bank = s.pitch = s.bankVelocity = 0;
                s.flare = s.previousFlare = 1;
                s.contact = 1;
            }
            s.active = active || absorbing;
        }
        s.renderTime = renderTime;
        if (!s.active || bird.isPassenger()) return s.cached = EMPTY;
        return s.cached = new Pose(Mth.lerp(partial, s.previousBank, s.bank),
                Mth.lerp(partial, s.previousPitch, s.pitch), Mth.lerp(partial, s.previousGlide, s.glide),
                s.room, style.pivotPixels(), Mth.lerp(partial, s.previousFlare, s.flare),
                Mth.lerp(partial, s.previousContact, s.contact), true);
    }

    private static <T extends Mob & GeoEntity> boolean gliding(T bird) {
        for (var c : bird.getAnimatableInstanceCache().getManagerForId(bird.getId()).getAnimationControllers().values()) {
            var current = c.getCurrentAnimation();
            if (current != null && current.animation().name().endsWith("fly_loop")) return true;
        }
        return false;
    }

    /** Keep authored wing/idle handoffs clear for two seconds after contact, without changing ground locomotion. */
    public boolean needsContactClearance(Mob bird) {
        Sample sample = samples.get(bird);
        return sample != null && sample.nearGround && sample.lastLandingTick != Integer.MIN_VALUE
                && bird.tickCount - sample.lastLandingTick < 40 && bird.isAlive()
                && !bird.isPassenger() && !bird.isInWaterOrBubble();
    }

    public static Offset offset(Mob bird, GeoBone bone, Pose pose, float age) {
        if (!pose.active) return null;
        String name = bone.getName().toLowerCase(Locale.ROOT);
        float bank = pose.bank * Mth.DEG_TO_RAD;
        if (name.equals("head")) return new Offset(-pose.pitch * Mth.DEG_TO_RAD * .08F, 0, -bank * .22F);
        float weight = pose.glide * pose.room * (1 - pose.contact);
        float dive = Mth.clamp(-pose.pitch / 28, 0, 1);
        float climb = Mth.clamp(pose.pitch / 28, 0, 1);
        if (name.contains("wing") && (name.contains("left") || name.contains("right"))
                && bone.getScaleX() > .01F && bone.getScaleY() > .01F) {
            float tip = name.endsWith("_2") || name.endsWith("wing2") ? .55F : 1;
            float side = name.contains("right") ? -1 : 1;
            return weight + pose.flare < .001F ? null : new Offset(climb * .018F * weight * tip,
                    side * (dive * .075F * weight - pose.flare * (1 - pose.contact) * .09F * pose.room) * tip,
                    -bank * (.13F + dive * .08F) * weight * tip);
        }
        if (name.equals("tail") || name.equals("tali"))
            return new Offset((-pose.pitch * Mth.DEG_TO_RAD * .10F + pose.flare * (1 - pose.contact) * .10F)
                    * pose.room * (.35F + .65F * pose.glide), bank * .20F * weight, 0);
        return null;
    }

    /** Unfold the leg chain, then blend into a contact stance in each bone's local bind frame. */
    public static boolean composeLandingBone(GeoBone bone, Pose pose) {
        String name = bone.getName().toLowerCase(Locale.ROOT);
        if (!pose.active) return false;
        boolean auxiliaryParent = false;
        for (GeoBone parent = bone.getParent(); parent != null; parent = parent.getParent()) {
            if (flightWing(parent.getName().toLowerCase(Locale.ROOT))) { auxiliaryParent = true; break; }
        }
        if (auxiliaryParent) return false;
        if (flightWing(name)) {
            if (pose.contact < .001F) return false;
            float remaining = 1 - pose.contact;
            bone.setScaleX(bone.getScaleX() * remaining);
            bone.setScaleY(bone.getScaleY() * remaining);
            bone.setScaleZ(bone.getScaleZ() * remaining);
            return true;
        }
        boolean limb = name.contains("leg") || name.contains("foot");
        if (!limb && !name.contains("wing")) return false;
        float weight = limb ? Math.max(pose.flare, pose.contact) : pose.contact;
        if (weight < .001) return false;
        var bind = bone.getInitialSnapshot();
        if (bind == null) return false;
        bone.setRotX(Mth.lerp(weight, bone.getRotX(), bind.getRotX()));
        bone.setRotY(Mth.lerp(weight, bone.getRotY(), bind.getRotY()));
        bone.setRotZ(Mth.lerp(weight, bone.getRotZ(), bind.getRotZ()));
        bone.setPosX(Mth.lerp(weight, bone.getPosX(), bind.getOffsetX()));
        bone.setPosY(Mth.lerp(weight, bone.getPosY(), bind.getOffsetY()));
        bone.setPosZ(Mth.lerp(weight, bone.getPosZ(), bind.getOffsetZ()));
        if (name.contains("wing")) {
            bone.setScaleX(Mth.lerp(pose.contact, bone.getScaleX(), bind.getScaleX()));
            bone.setScaleY(Mth.lerp(pose.contact, bone.getScaleY(), bind.getScaleY()));
            bone.setScaleZ(Mth.lerp(pose.contact, bone.getScaleZ(), bind.getScaleZ()));
        }
        return true;
    }

    private static boolean flightWing(String name) {
        return name.equals("fly") || name.startsWith("fly_wing") || name.contains("wing_fly");
    }

    private static final class Sample {
        int tick = Integer.MIN_VALUE, lastLandingTick = Integer.MIN_VALUE, nextProbe, contactTicks;
        Vec3 position, velocity = Vec3.ZERO;
        float previousBank, bank, bankVelocity, previousPitch, pitch, previousGlide, glide,
                previousFlare, flare, previousContact, contact, room = 1;
        boolean active, airborne, nearGround, atFeet, onSupport, contacted;
        float renderTime = Float.NaN;
        Pose cached;
    }
}
