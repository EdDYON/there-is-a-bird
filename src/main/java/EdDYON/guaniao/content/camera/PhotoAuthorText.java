package EdDYON.guaniao.content.camera;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Presentation only: author values stay unchanged in album metadata and item NBT. */
public final class PhotoAuthorText {
    private static final String DEVELOPER = "开发组";

    private PhotoAuthorText() { }

    public static Component component(String author) {
        return DEVELOPER.equals(author)
                ? Component.translatable("photo.guaniao.author.developer").withStyle(ChatFormatting.GOLD)
                : Component.literal(author);
    }

    public static int color(String author, int fallback) {
        return DEVELOPER.equals(author) ? ChatFormatting.GOLD.getColor() : fallback;
    }
}
