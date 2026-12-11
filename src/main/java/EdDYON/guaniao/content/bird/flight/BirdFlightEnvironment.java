package EdDYON.guaniao.content.bird.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Small loaded-column samples give a flight leg a shoreline or tree-edge purpose. */
public final class BirdFlightEnvironment {
    private BirdFlightEnvironment() { }

    public static double score(Mob bird, Vec3 target, Vec3 heading) {
        Level level = bird.level();
        Vec3 across = new Vec3(-heading.z, 0, heading.x).normalize().scale(6);
        Column middle = column(level, target), left = column(level, target.add(across)),
                right = column(level, target.subtract(across));
        if (middle == null || left == null || right == null) return -100;
        BirdFlightProfile profile = ((BirdFlightAware)bird).birdFlightProfile();
        boolean coastal = profile == BirdFlightProfile.NIGHT_HERON || profile == BirdFlightProfile.SEAGULL;
        double score = 0;
        if (coastal) {
            // A mixed transverse sample follows a bank, instead of repeatedly crossing the river.
            score += left.water != right.water ? 7 : middle.water ? 2 : 0;
        }
        boolean edge = (left.canopy > 2) != (right.canopy > 2);
        score += edge ? 2.5 : 0;
        score -= Math.max(0, middle.top + 3 - target.y) * .7;
        score -= Math.abs(left.top - right.top) * .06;
        return score;
    }

    private static Column column(Level level, Vec3 point) {
        int x = Mth.floor(point.x), z = Mth.floor(point.z);
        if (!level.hasChunk(x >> 4, z >> 4)) return null;
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        if (ground <= level.getMinBuildHeight()) return null;
        boolean water = level.getFluidState(new BlockPos(x, ground - 1, z)).is(FluidTags.WATER);
        return new Column(top, Math.max(0, top - ground), water);
    }

    private record Column(int top, int canopy, boolean water) { }
}
