package EdDYON.guaniao.content.bird.ostrich;

import EdDYON.guaniao.content.bird.BirdFoodSafety;
import EdDYON.guaniao.content.bird.BirdTags;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Small, bounded path probes shared by the ostrich's ground goals. */
final class OstrichNavigation {
    private OstrichNavigation() { }

    @Nullable static Path pathTo(OstrichEntity bird, Vec3 destination) {
        Path path = bird.getNavigation().createPath(destination.x, destination.y, destination.z, 0);
        return path != null && path.canReach() ? path : null;
    }

    static boolean canPeck(OstrichEntity bird, @Nullable ItemEntity item, double distance) {
        if (item == null || !item.isAlive() || !item.onGround()
                || !BirdFoodSafety.matchesClean(BirdTags.OSTRICH_FOODS, item.getItem())
                || bird.distanceToSqr(item) > distance * distance || !bird.hasLineOfSight(item)) return false;
        // Its standing eyes can see over a fence that the lowered bill cannot reach through.
        Vec3 billApproach = bird.position().add(0.0D, 0.25D, 0.0D);
        Vec3 food = item.position().add(0.0D, 0.1D, 0.0D);
        return bird.level().clip(new ClipContext(billApproach, food, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, bird)).getType() == HitResult.Type.MISS;
    }

    @Nullable static Path escapePath(OstrichEntity bird, @Nullable Vec3 threat) {
        double currentDistance = threat == null ? 0 : bird.position().distanceToSqr(threat);
        Vec3 heading = bird.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D);
        Path fallback = null;
        double fallbackDistance = 0;
        for (int attempt = 0; attempt < 5; ++attempt) {
            Vec3 destination = threat == null ? LandRandomPos.getPos(bird, 10, 3)
                    : LandRandomPos.getPosAway(bird, 12, 3, threat);
            if (destination == null) continue;
            Path path = pathTo(bird, destination);
            if (path == null || path.getNodeCount() == 0) continue;
            // Wide mobs do not stand at the block's +0.5 center: validate the actual navigation endpoint.
            Vec3 endpoint = path.getEntityPosAtNode(bird, path.getNodeCount() - 1);
            Vec3 offset = endpoint.subtract(bird.position());
            double distance = offset.horizontalDistanceSqr();
            if (distance < 2.25D || threat != null && endpoint.distanceToSqr(threat) <= currentDistance + 1.0D) continue;
            if (distance > fallbackDistance) {
                fallback = path;
                fallbackDistance = distance;
            }
            // Prefer a proper run over a tiny hop or an abrupt reversal; keep short detours in tight spaces.
            if (distance >= 36.0D && (heading.horizontalDistanceSqr() < 0.01D || heading.dot(offset) >= 0.0D)) return path;
        }
        return fallback;
    }

    static boolean nearEscapePathEnd(OstrichEntity bird) {
        Path path = bird.getNavigation().getPath();
        return path == null || path.isDone() || path.getNodeCount() == 0
                || bird.position().distanceToSqr(path.getEntityPosAtNode(bird, path.getNodeCount() - 1)) < 4.5D * 4.5D;
    }

    static final class Progress {
        private Vec3 lastPosition = Vec3.ZERO;
        private int stationaryTicks;

        void reset(OstrichEntity bird) { this.lastPosition = bird.position(); this.stationaryTicks = 0; }

        boolean stalled(OstrichEntity bird, int limit) {
            if (bird.position().distanceToSqr(this.lastPosition) >= 0.0625D) {
                this.reset(bird);
                return false;
            }
            return ++this.stationaryTicks >= limit;
        }
    }
}
