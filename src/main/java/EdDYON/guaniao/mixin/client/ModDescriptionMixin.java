package EdDYON.guaniao.mixin.client;

import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.ModListScreen;
import net.minecraftforge.forgespi.language.IModInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Forge renders metadata as a plain string, so localize our description at that client boundary. */
@Mixin(value = ModListScreen.class, remap = false)
public abstract class ModDescriptionMixin {
    @Redirect(method = "updateCache", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/forgespi/language/IModInfo;getDescription()Ljava/lang/String;"), require = 1)
    private String guaniao$description(IModInfo info) {
        return "guaniao".equals(info.getModId())
                ? Component.translatable("mod.guaniao.description").getString() : info.getDescription();
    }
}
