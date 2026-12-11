package EdDYON.guaniao.mixin;

import EdDYON.guaniao.content.village.GuardianSocialScene;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Yield only the short paired scene; never write the persistent NoAI flag or replace the brain. */
@Mixin(LivingEntity.class)
public class GuardianSocialAiMixin {
    @Redirect(method="tick", at=@At(value="INVOKE", target="Lnet/minecraft/world/entity/LivingEntity;aiStep()V"), require=1)
    private void guaniao$pairedScene(LivingEntity actor) {
        // Species also update their flight/feeding brains after super.aiStep(). Yield the
        // complete dispatch, while ordinary living ticks (damage, air, effects) still run.
        if (!actor.level().isClientSide && actor instanceof Mob && GuardianSocialScene.active(actor)) return;
        actor.aiStep();
    }
}
