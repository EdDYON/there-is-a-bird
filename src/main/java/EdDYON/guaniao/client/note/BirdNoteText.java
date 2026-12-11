package EdDYON.guaniao.client.note;

import EdDYON.guaniao.content.note.BirdNoteContent;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Localizes both existing and new notes without rewriting book NBT or developer identities. */
public final class BirdNoteText {
    private record Note(String title, String author, String suffix) { }
    private static final String BODY_PREFIX = "note.guaniao.body.";
    private static final Map<String, Note> NOTES = notes();

    private BirdNoteText() { }

    private static Map<String, Note> notes() {
        Map<String, Note> notes = new HashMap<>();
        for (ItemStack stack : BirdNoteContent.allNotes()) {
            String key = bodyKey(stack);
            if (key != null) notes.put(key, new Note(stack.getTag().getString("title"),
                    stack.getTag().getString("author"), key.substring(BODY_PREFIX.length())));
        }
        return Map.copyOf(notes);
    }

    private static String bodyKey(ItemStack stack) {
        if (!stack.is(Items.WRITTEN_BOOK) || !stack.hasTag()
                || stack.getTag().getByte(BirdNoteContent.NOTE_TAG) != 1) return null;
        var pages = stack.getTag().getList("pages", Tag.TAG_STRING);
        if (pages.isEmpty() || pages.getString(0).length() > 512) return null;
        try {
            JsonElement page = JsonParser.parseString(pages.getString(0));
            if (!page.isJsonObject()) return null;
            JsonElement key = page.getAsJsonObject().get("translate");
            if (key == null || !key.isJsonPrimitive() || !key.getAsJsonPrimitive().isString()) return null;
            String value = key.getAsString();
            return value.startsWith(BODY_PREFIX) ? value : null;
        } catch (JsonParseException malformedPage) {
            return null; // Leave malformed or player-authored books to vanilla display.
        }
    }

    public static Component title(ItemStack stack) {
        String key = bodyKey(stack);
        Note note = NOTES.get(key == null ? "" : key);
        if (note != null && note.title.equals(stack.getTag().getString("title")))
            return Component.translatable("note.guaniao.title." + note.suffix);
        if (key != null && "佚名的笔记".equals(stack.getTag().getString("title")))
            return Component.translatable("note.guaniao.title.unknown");
        return null;
    }

    public static Component author(ItemStack stack) {
        String key = bodyKey(stack);
        Note note = NOTES.get(key == null ? "" : key);
        if (note != null && note.author.equals(stack.getTag().getString("author")))
            return Component.translatable("note.guaniao.author." + note.suffix);
        if (key != null && "佚名的笔记".equals(stack.getTag().getString("title"))
                && "佚名".equals(stack.getTag().getString("author")))
            return Component.translatable("note.guaniao.author.unknown");
        return null;
    }
}
