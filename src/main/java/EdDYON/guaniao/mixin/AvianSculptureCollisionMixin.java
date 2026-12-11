package EdDYON.guaniao.mixin;

import EdDYON.guaniao.content.figurine.AvianSculptureCollisions;
import java.util.*;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native movement normally searches only one block beyond the entity, which misses the remote parts of giant statues. */
@Mixin(BlockCollisions.class)
public abstract class AvianSculptureCollisionMixin<T> {
    @Shadow @Final private CollisionGetter collisionGetter;
    @Shadow @Final private AABB box;
    @Shadow @Final private boolean onlySuffocatingBlocks;
    @Shadow @Final private CollisionContext context;
    @Shadow @Final private BlockPos.MutableBlockPos pos;
    @Shadow @Final private BiFunction<BlockPos.MutableBlockPos,VoxelShape,T> resultProvider;
    @Unique private Iterator<VoxelShape> guaniao$parts;
    @Inject(method="computeNext",at=@At("HEAD"),cancellable=true)
    private void guaniao$sculptureParts(CallbackInfoReturnable<T> cir){
        if(guaniao$parts==null){
            boolean spectator=context instanceof EntityCollisionContext c&&c.getEntity()!=null&&c.getEntity().isSpectator();
            Level level=collisionGetter instanceof Level world?world:collisionGetter instanceof AvianPathNavigationRegionAccess access?access.guaniao$level():null;
            guaniao$parts=!onlySuffocatingBlocks&&!spectator&&level!=null?AvianSculptureCollisions.query(level,box).iterator():Collections.emptyIterator();
        }
        if(guaniao$parts.hasNext()){var shape=guaniao$parts.next();pos.set(BlockPos.containing(shape.bounds().getCenter()));cir.setReturnValue(resultProvider.apply(pos,shape));}
    }
}
