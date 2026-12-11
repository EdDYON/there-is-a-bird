package EdDYON.guaniao.mixin.client;

import EdDYON.guaniao.client.note.BirdNoteText;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WrittenBookItem.class)
public abstract class BirdNoteBookMixin {
    @Inject(method = "getName", at = @At("RETURN"), cancellable = true, require = 1)
    private void guaniao$noteTitle(ItemStack stack, CallbackInfoReturnable<Component> cir) {
        Component title = BirdNoteText.title(stack);
        if (title != null) cir.setReturnValue(title);
    }

    @Inject(method = "appendHoverText", at = @At("TAIL"), require = 1)
    private void guaniao$noteAuthor(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag, CallbackInfo ci) {
        Component author = BirdNoteText.author(stack);
        if (author == null) return;
        for (int i = 0; i < tooltip.size(); i++) {
            Component line = tooltip.get(i);
            if (line.getContents() instanceof TranslatableContents text && text.getKey().equals("book.byAuthor"))
                tooltip.set(i, Component.translatable("book.byAuthor", author).withStyle(line.getStyle()));
        }
    }
}
