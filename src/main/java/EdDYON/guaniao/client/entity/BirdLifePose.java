package EdDYON.guaniao.client.entity;

import EdDYON.guaniao.content.bird.BirdHeadLookRules;
import EdDYON.guaniao.content.bird.BirdLifeSignals;
import EdDYON.guaniao.content.bird.flight.BirdPerchSupport;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;

/** Small additive movements; no collision, position, animation clock or server decisions. */
public final class BirdLifePose {
    private final Map<Mob, Motion> motions = new WeakHashMap<>();

    public float perchDrop(Mob bird, float partial) {
        Motion motion = sample(bird);
        return Mth.lerp(partial, motion.previousDrop, motion.drop);
    }

    public BirdFlightPose.Offset offset(Mob bird, GeoBone bone, BirdFlightPose.Pose flight, float partial) {
        Motion motion = sample(bird);
        String name = bone.getName().toLowerCase(Locale.ROOT);
        boolean head = name.equals("head"), tail = name.equals("tail") || name.equals("tali");
        boolean body = name.equals("body_up") || name.equals("upbody")
                || name.equals("body") && (bone.getParent() == null || bone.getParent().getName().equals("root"))
                    && bone.getChildBones().stream().noneMatch(child -> child.getName().equals("body_up") || child.getName().equals("upbody"));
        boolean left = name.contains("left"), right = name.contains("right");
        boolean wing = name.contains("wing") && (left || right) && bone.getScaleX() > .05 && bone.getScaleY() > .05;
        float x = 0, y = 0, z = 0;
        if (flight.active()) {
            float freedom = flight.room() * (1 - flight.contact()) * (1 - flight.flare() * .85F);
            if (head) {
                y = Mth.clamp(motion.turn * .06F, -.20F, .20F) * freedom;
                z = -flight.bank() * Mth.DEG_TO_RAD * .36F * freedom;
            }
            if (wing) {
                float side = left ? 1 : -1;
                float tip = name.endsWith("2") || name.endsWith("_2") ? .5F : 1;
                x = Mth.clamp(motion.acceleration * -.8F, -.065F, .065F) * freedom * tip;
                z = Mth.clamp(motion.turn * .016F + side * motion.lateral * .45F, -.085F, .085F)
                        * freedom * flight.glide() * tip;
            }
            if (tail) {
                x = Mth.clamp(-motion.acceleration, -.07F, .07F) * freedom;
                y = Mth.clamp(-motion.turn * .014F, -.09F, .09F) * freedom;
            }
            if (name.equals("lefttail") || name.equals("righttail"))
                y = (left ? 1 : -1) * Math.min(.13F, Math.abs(motion.turn) * .018F + flight.flare() * .10F);
        } else if (motion.narrow && BirdHeadLookRules.canTrack(bird)) {
            float balance = Mth.clamp(motion.lateral * 1.8F + motion.gaze * .0008F, -.035F, .035F) * motion.narrowWeight;
            if (body) z = balance;
            if (head) z = -balance * .8F;
            if (tail) { z = -balance * 1.5F; x = -Math.abs(balance) * .8F; }
            if (name.contains("leg") && (left || right)) x = (left ? -1 : 1) * balance * .65F;
        }
        // A hanging tail clears the narrow post; this also applies during authored feeding/idle poses.
        if (tail) x -= .14F * motion.narrowWeight;
        BirdLifeSignals.Phase phase = BirdLifeSignals.phase(bird);
        float age = BirdLifeSignals.age(bird, partial);
        float envelope = Math.min(1, age / 6) * Math.min(1, Math.max(0, phase.ticks - age) / 6);
        float dip = 0, roll = 0, wingLift = 0, glance = 0;
        switch (phase) {
            case TEST_WATER -> { dip = pulse(age, 9, 13) * .45F; glance = Mth.sin(age * .10F) * .06F; }
            case SPLASH -> { dip = .35F + .2F * Mth.sin(age * .28F); wingLift = .25F + .16F * Mth.sin(age * .65F); roll = Mth.sin(age * .33F) * .05F; }
            case SHAKE -> { roll = Mth.sin(age * 1.8F) * .12F; wingLift = Math.abs(Mth.sin(age * .9F)) * .1F; }
            case PREEN -> { dip = .35F; glance = .55F * (Mth.sin(age * .06F) >= 0 ? 1 : -1); roll = .06F * Mth.sin(age * .06F); }
            case SEARCH, PHOTO_LOOK -> { glance = Mth.sin(age * .055F) * .14F; roll = .10F * Mth.sin(age * .08F); }
            case PECK, PHOTO_PECK -> dip = pulse(age, 6, 9);
            case TUG -> dip = .55F + .18F * Mth.sin(age * .38F);
            case HANDLE_FOOD -> { dip = .18F * Mth.sin(age * .22F); glance = .06F * Mth.sin(age * .1F); }
            case WOOL_PLUCK -> dip = .6F + .18F * Mth.sin(age * .38F);
            default -> { }
        }
        if (head) { x -= dip * .56F * envelope; y += glance * envelope; z += roll * envelope; }
        if (body) { x -= dip * .10F * envelope; z += roll * .55F * envelope; }
        if (tail) { x += dip * .12F * envelope; z -= roll * .7F * envelope; }
        if (wing && !flight.active()) z += (left ? 1 : -1) * wingLift * envelope;
        return Math.abs(x) + Math.abs(y) + Math.abs(z) < .00001 ? null : new BirdFlightPose.Offset(x, y, z);
    }

    private static float pulse(float age, float middle, float width) {
        return Math.max(0, 1 - Math.abs(age - middle) / width);
    }
    private Motion sample(Mob bird) {
        Motion s = motions.computeIfAbsent(bird, ignored -> new Motion());
        if (s.tick == bird.tickCount) return s;
        int elapsed = bird.tickCount - s.tick;
        float targetDrop = (float)BirdPerchSupport.visibleDrop(bird);
        s.previousDrop = s.drop;
        s.drop = s.position == null || elapsed < 1 || elapsed > 4 ? targetDrop : Mth.approach(s.drop, targetDrop, .10F);
        if (s.position == null || elapsed < 1 || elapsed > 4) s.previousDrop = s.drop;
        Vec3 movement = s.position != null && elapsed > 0 && elapsed <= 4
                ? bird.position().subtract(s.position).scale(1D / elapsed) : Vec3.ZERO;
        if (movement.lengthSqr() > 4) movement = Vec3.ZERO;
        float heading = movement.horizontalDistance() > .025
                ? (float)Math.toDegrees(Math.atan2(-movement.x, movement.z)) : bird.yBodyRot;
        float turn = s.position == null || elapsed < 1 || elapsed > 4 ? 0 : Mth.wrapDegrees(heading - s.heading) / elapsed;
        Vec3 acceleration = movement.subtract(s.velocity);
        double yaw = heading * Mth.DEG_TO_RAD;
        s.lateral = Mth.lerp(.3F, s.lateral, (float)(acceleration.x * Math.cos(yaw) + acceleration.z * Math.sin(yaw)));
        s.acceleration = Mth.lerp(.3F, s.acceleration, (float)(movement.length() - s.velocity.length()));
        s.turn = Mth.lerp(.3F, s.turn, Mth.clamp(turn, -8, 8));
        s.gaze = Mth.lerp(.12F, s.gaze, Mth.wrapDegrees(bird.getYHeadRot() - bird.yBodyRot));
        {
            BlockPos support = BlockPos.containing(bird.getX(), bird.getY() - .05, bird.getZ());
            var block = bird.level().getBlockState(support).getBlock();
            if (!(block instanceof FenceBlock) && !(block instanceof WallBlock) && !(block instanceof IronBarsBlock))
                block = bird.level().getBlockState(BlockPos.containing(bird.getX(), bird.getY() - .55, bird.getZ())).getBlock();
            s.narrow = bird.onGround() && (block instanceof FenceBlock || block instanceof WallBlock || block instanceof IronBarsBlock);
        }
        s.narrowWeight = s.position == null ? (s.narrow ? 1 : 0) : Mth.approach(s.narrowWeight, s.narrow ? 1 : 0, .3F);
        s.position = bird.position(); s.velocity = movement; s.heading = heading; s.tick = bird.tickCount;
        return s;
    }
    private static final class Motion {
        int tick = Integer.MIN_VALUE;
        Vec3 position, velocity = Vec3.ZERO;
        float heading, turn, acceleration, lateral, gaze;
        float previousDrop, drop;
        float narrowWeight;
        boolean narrow;
    }
}
