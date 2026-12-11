package EdDYON.guaniao.mixin.client;

import EdDYON.guaniao.client.forest.AvianCanopyLight;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightTexture.class)
public abstract class AvianCanopyLightMixin {
    @Inject(method="updateLightTexture",at=@At("HEAD"),require=1)
    private void guaniao$sampleCanopy(float partialTick,CallbackInfo ci){AvianCanopyLight.update();}
    @ModifyArg(method="updateLightTexture",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/platform/NativeImage;setPixelRGBA(III)V"),index=2,require=1)
    private int guaniao$softForestLight(int color){return AvianCanopyLight.color(color);}
}
