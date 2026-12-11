package EdDYON.guaniao.mixin.client;

import EdDYON.guaniao.content.dropping.PrankFoodUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Resolve generated names on the viewing client, including tooltips and the selected hotbar item. */
@Mixin(ItemStack.class)
public abstract class PrankFoodNameMixin {
    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true, require = 1)
    private void guaniao$localizePrankName(CallbackInfoReturnable<Component> cir) {
        ItemStack stack = (ItemStack) (Object) this;
        if (PrankFoodUtil.isPrankFood(stack)) {
            cir.setReturnValue(PrankFoodUtil.storedPrankDisplayName(stack, cir.getReturnValue()));
        }
    }
}
