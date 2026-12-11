package EdDYON.guaniao.content.bird.redstart;

import EdDYON.guaniao.content.bird.kingfisher.KingfisherHabitat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A short, loaded-only search shared by spawning and the budgeted habitat cache. */
public final class RedstartHabitat {
    private static final List<BlockPos> WATER_COLUMNS = columns();
    private RedstartHabitat() { }

    public static boolean canSpawn(ServerLevelAccessor level, MobSpawnType reason, BlockPos pos) {
        if (reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) return true;
        if (!loaded(level, pos) || !loaded(level, pos.above()) || !loaded(level, pos.below())) return false;
        BlockState floor = level.getBlockState(pos.below());
        return level.getRawBrightness(pos, 0) > 8 && level.canSeeSky(pos)
                && clear(level, pos) && clear(level, pos.above())
                && (rock(floor) || floor.is(BlockTags.DIRT) || floor.is(BlockTags.SAND)
                    || floor.is(Blocks.CLAY) || floor.is(Blocks.MUD) || floor.is(Blocks.MOSS_BLOCK))
                && floor.getFluidState().isEmpty() && floor.isFaceSturdy(level, pos.below(), Direction.UP)
                && findWater(level, pos) != null;
    }

    @Nullable public static BlockPos findWater(LevelReader level, BlockPos center) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (BlockPos offset : WATER_COLUMNS) for (int y = 0; y >= -3; --y) {
            cursor.set(center.getX() + offset.getX(), center.getY() + y, center.getZ() + offset.getZ());
            if (!loaded(level, cursor) || !loaded(level, cursor.above(2))) continue;
            // Reuse the established connected-water check; exclude ice-covered pools.
            if (KingfisherHabitat.isOpenWater(level, cursor) && level.canSeeSky(cursor.above()))
                return cursor.immutable();
        }
        return null;
    }

    public static boolean rock(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(Blocks.STONE_BRICKS) || state.is(Blocks.MOSSY_STONE_BRICKS);
    }

    public static boolean loaded(LevelReader level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) return false;
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        if (level instanceof ServerLevel server) return server.getChunkSource().getChunkNow(x, z) != null;
        if (level instanceof WorldGenRegion region)
            return x == region.getCenter().x && z == region.getCenter().z && region.hasChunk(x, z);
        return level.hasChunk(x, z);
    }

    private static boolean clear(LevelReader level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty()
                && !state.is(Blocks.FIRE) && !state.is(Blocks.SOUL_FIRE)
                && !state.is(Blocks.POWDER_SNOW) && !state.is(Blocks.SWEET_BERRY_BUSH);
    }

    private static List<BlockPos> columns() {
        List<BlockPos> offsets = new ArrayList<>();
        for (int x = -6; x <= 6; ++x) for (int z = -6; z <= 6; ++z)
            if (x * x + z * z <= 36) offsets.add(new BlockPos(x, 0, z));
        offsets.sort(Comparator.comparingInt(p -> p.getX() * p.getX() + p.getZ() * p.getZ()));
        return List.copyOf(offsets);
    }
}
