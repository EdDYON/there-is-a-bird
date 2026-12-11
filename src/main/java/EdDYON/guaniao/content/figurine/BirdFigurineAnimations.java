package EdDYON.guaniao.content.figurine;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Bundled metadata is available on dedicated servers without loading client rendering classes. */
public final class BirdFigurineAnimations {
    public record Clip(String id,int ticks) {}
    private record Profile(String source,String idle,List<Clip> clips) {}
    private static Map<String,Profile> profiles;
    private BirdFigurineAnimations() {}
    private static Map<String,Profile> profiles() {
        if(profiles!=null)return profiles;
        try(var input=BirdFigurineAnimations.class.getResourceAsStream("/assets/guaniao/figurine/animations.json")){
            if(input==null)throw new IOException("Missing figurine animation catalogue");
            var json=JsonParser.parseReader(new InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String,Profile> result=new LinkedHashMap<>();
            for(var entry:json.entrySet()){
                var value=entry.getValue().getAsJsonObject();List<Clip> clips=new ArrayList<>();
                for(var c:value.getAsJsonArray("clips")){var clip=c.getAsJsonObject();clips.add(new Clip(clip.get("id").getAsString(),clip.get("ticks").getAsInt()));}
                result.put(entry.getKey(),new Profile(value.get("source").getAsString(),value.get("idle").getAsString(),List.copyOf(clips)));
            }
            return profiles=Map.copyOf(result);
        }catch(IOException|RuntimeException error){throw new IllegalStateException("Cannot load figurine animation catalogue",error);}
    }
    public static List<Clip> clips(String species){var p=profiles().get(species);return p==null?List.of():p.clips;}
    public static boolean valid(String species,String id){return id!=null&&!id.isEmpty()&&clips(species).stream().anyMatch(c->c.id.equals(id));}
    public static String source(String species){var p=profiles().get(species);return p==null?"":p.source;}
    public static String idle(String species){var p=profiles().get(species);return p==null?"":p.idle;}
    public static String gesture(String species){return clips(species).stream().map(Clip::id).filter(s->s.endsWith("idle_diff_1")||s.equals("idle_looking")).findFirst().orElse(idle(species));}
    public static int ticks(String species,String id){return clips(species).stream().filter(c->c.id.equals(id)).mapToInt(Clip::ticks).findFirst().orElse(32);}
}
