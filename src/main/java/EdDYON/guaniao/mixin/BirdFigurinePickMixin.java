package EdDYON.guaniao.mixin;

import EdDYON.guaniao.content.figurine.AvianSculptureCollisions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve native wall/fluid occlusion while allowing the upper parts of life-size figurines to be selected. */
@Mixin(Entity.class)
public abstract class BirdFigurinePickMixin {
    @Inject(method="pick",at=@At("RETURN"),cancellable=true,require=1)
    private void guaniao$pickFigurine(double reach,float partial,boolean fluid,CallbackInfoReturnable<HitResult> cir){
        if(!(cir.getReturnValue() instanceof BlockHitResult current))return;
        var viewer=(Entity)(Object)this;var from=viewer.getEyePosition(partial);var to=from.add(viewer.getViewVector(partial).scale(reach));
        var hit=AvianSculptureCollisions.pickFigurine(viewer.level(),from,to,current);
        if(hit!=current)cir.setReturnValue(hit);
    }
}
