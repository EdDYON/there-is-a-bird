package EdDYON.guaniao.mixin;

import EdDYON.guaniao.content.figurine.AvianSculptureCollisions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.pathfinder.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The path's block view must see the same remote sculpture parts as actual movement. */
@Mixin(WalkNodeEvaluator.class)
public abstract class AvianSculpturePathMixin extends NodeEvaluator {
    @Inject(method="getBlockPathType(Lnet/minecraft/world/level/BlockGetter;III)Lnet/minecraft/world/level/pathfinder/BlockPathTypes;",at=@At("RETURN"),cancellable=true)
    private void guaniao$planterEdge(BlockGetter view,int x,int y,int z,CallbackInfoReturnable<BlockPathTypes> cir){
        if(cir.getReturnValue()!=BlockPathTypes.TRAPDOOR||!(mob instanceof net.minecraft.world.entity.npc.Villager)
                ||!mob.getTags().contains("guaniao.guardian"))return;
        var state=view.getBlockState(new BlockPos(x,y,z));
        // Upright shutters around the original houses' flower boxes are barriers. Closed
        // trapdoor floors and the behaviour of villagers outside this settlement stay native.
        if(state.getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock&&state.getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN))
            cir.setReturnValue(BlockPathTypes.FENCE);
    }
    @Inject(method="getBlockPathTypeRaw",at=@At("RETURN"),cancellable=true)
    private static void guaniao$sculptureNode(BlockGetter view,BlockPos pos,CallbackInfoReturnable<BlockPathTypes> cir){
        if(cir.getReturnValue()==BlockPathTypes.BLOCKED)return;
        Level level=view instanceof Level world?world:view instanceof AvianPathNavigationRegionAccess access?access.guaniao$level():null;
        if(level!=null&&AvianSculptureCollisions.blocksNavigation(level,pos))cir.setReturnValue(BlockPathTypes.BLOCKED);
    }
}
