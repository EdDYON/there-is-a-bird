package EdDYON.guaniao.mixin.client;

import EdDYON.guaniao.content.figurine.BirdFigurineBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The native server accepts click offsets only near the anchor voxel, even for tall block shapes. */
@Mixin(ServerboundUseItemOnPacket.class)
public abstract class BirdFigurineUseItemMixin {
    @ModifyVariable(method="<init>(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;I)V",
            at=@At("HEAD"),argsOnly=true,require=1)
    private static BlockHitResult guaniao$anchorClick(BlockHitResult hit){
        var level=Minecraft.getInstance().level;
        if(level==null||!(level.getBlockEntity(hit.getBlockPos()) instanceof BirdFigurineBlockEntity))return hit;
        var pos=hit.getBlockPos();var point=hit.getLocation();
        var anchor=new Vec3(Mth.clamp(point.x,pos.getX(),pos.getX()+1),Mth.clamp(point.y,pos.getY(),pos.getY()+1),Mth.clamp(point.z,pos.getZ(),pos.getZ()+1));
        return anchor.equals(point)?hit:new BlockHitResult(anchor,hit.getDirection(),pos,hit.isInside());
    }
}
