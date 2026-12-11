package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.registry.GuaniaoBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class AvianHarmonyBlockEntity extends BlockEntity {
    public AvianHarmonyBlockEntity(BlockPos pos,BlockState state){super(GuaniaoBlockEntityTypes.AVIAN_HARMONY.get(),pos,state);}
    @Override public void onLoad(){super.onLoad();AvianSculptureCollisions.update(this);}
    @Override public void setBlockState(BlockState state){super.setBlockState(state);AvianSculptureCollisions.update(this);}
    @Override public void setRemoved(){AvianSculptureCollisions.remove(this);super.setRemoved();}
    @Override public void onChunkUnloaded(){AvianSculptureCollisions.remove(this);super.onChunkUnloaded();}
    @Override public AABB getRenderBoundingBox(){return new AABB(worldPosition).inflate(4*AvianHarmonyBlock.MONUMENT_SCALE,6*AvianHarmonyBlock.MONUMENT_SCALE,4*AvianHarmonyBlock.MONUMENT_SCALE);}
}
