package EdDYON.guaniao.content.bird.flight;

import EdDYON.guaniao.config.BirdSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Fences/walls have invisible collision above their visible wood/stone. Physics remains native. */
public final class BirdPerchSupport {
    private BirdPerchSupport() { }

    public static double visibleDrop(Entity bird) {
        if (!(bird instanceof BirdFlightAware) && BirdSpecies.from(bird) != BirdSpecies.KIWI) return 0;
        if (!bird.isAlive() || bird.isPassenger() || bird.isInWaterOrBubble()
                || !bird.onGround() && (bird.getDeltaMovement().y > .025 || bird.getDeltaMovement().horizontalDistance() > .20)) return 0;
        for (int probe = 0; probe < 3; probe++) {
            double below = .05 + probe * .5;
            BlockPos pos = BlockPos.containing(bird.getX(), bird.getY() - below, bird.getZ());
            if (!bird.level().hasChunkAt(pos)) continue;
            var state = bird.level().getBlockState(pos);
            if (!(state.getBlock() instanceof FenceBlock) && !(state.getBlock() instanceof WallBlock)) continue;
            double x = bird.getX() - pos.getX(), z = bird.getZ() - pos.getZ();
            double physical = top(state.getCollisionShape(bird.level(), pos), x, z);
            double visible = top(state.getShape(bird.level(), pos), x, z);
            if (!Double.isFinite(physical) || !Double.isFinite(visible)) continue;
            // Carpets and other thin covers can sit below the fence's invisible collision cap.
            var above = pos.above();
            var cover = bird.level().getBlockState(above);
            double coverTop = top(cover.getShape(bird.level(), above), x, z);
            if (Double.isFinite(coverTop)) visible = Math.max(visible, 1 + coverTop);
            double gap = bird.getY() - pos.getY() - physical;
            if (gap < -.08 || gap > .45) continue;
            return Math.min(.75, Math.max(0, physical - visible)) * Mth.clamp(1 - Math.max(0, gap) / .45, 0, 1);
        }
        return 0;
    }

    private static double top(VoxelShape shape, double x, double z) {
        double top = Double.NEGATIVE_INFINITY;
        for (var box : shape.toAabbs())
            if (x + .035 > box.minX && x - .035 < box.maxX && z + .035 > box.minZ && z - .035 < box.maxZ)
                top = Math.max(top, box.maxY);
        return top;
    }
}
