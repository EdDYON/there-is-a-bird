package EdDYON.guaniao.mixin.client;

import EdDYON.guaniao.content.village.GuardianSocialScene;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VillagerModel.class)
public class GuardianSocialVillagerMixin {
    @Inject(method="setupAnim", at=@At("TAIL"), require=1)
    private void guaniao$foldedArms(Entity entity, float walk, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        var model = (VillagerModel<?>)(Object)this;
        var body = model.root().getChild("body");
        var arms = model.root().getChild("arms");
        body.xRot = 0; arms.xRot = -.75F;
        if (!(entity instanceof Villager keeper)) return;
        var view = GuardianSocialScene.timeline(keeper);
        if (view == null) return;
        float t = view.age(keeper.level().getGameTime(), age - keeper.tickCount);
        body.xRot = view.lean(t); arms.xRot += view.lean(t);
        model.getHead().xRot = view.headPitch(t);
        model.getHead().yRot = 0;
        model.getHead().zRot = view.headRoll(t);
    }
}
