package EdDYON.guaniao.mixin;

import EdDYON.guaniao.content.village.GuardianCivilizationBirds;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class GuardianBirdHeadPerchMixin {
    @Inject(method="positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V",at=@At("HEAD"),cancellable=true,require=1)
    private void guaniao$onKeeperHead(Entity passenger,Entity.MoveFunction move,CallbackInfo ci){
        Entity vehicle=(Entity)(Object)this;
        if(!GuardianCivilizationBirds.headPassenger(vehicle,passenger))return;
        Villager keeper=(Villager)vehicle;
        var scene=EdDYON.guaniao.content.village.GuardianSocialScene.timeline(passenger);
        if(scene!=null){
            var point=scene.birdPosition(scene.age(vehicle.level().getGameTime(),0));
            move.accept(passenger,point.x,point.y,point.z);passenger.setDeltaMovement(Vec3.ZERO);ci.cancel();return;
        }
        move.accept(passenger,keeper.getX(),keeper.getBoundingBox().maxY+.09,keeper.getZ());
        passenger.setDeltaMovement(Vec3.ZERO);passenger.setOnGround(true);
        passenger.setYRot(keeper.yHeadRot);passenger.setYHeadRot(keeper.yHeadRot);ci.cancel();
    }
}
