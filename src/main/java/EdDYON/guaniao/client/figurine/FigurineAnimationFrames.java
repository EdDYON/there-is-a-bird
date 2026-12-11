package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.BirdFigurineAnimations;
import com.eliotlash.mclib.math.*;
import com.google.gson.*;
import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.molang.functions.CosDegrees;
import software.bernie.geckolib.core.molang.functions.SinDegrees;

/** Private expression variables and immutable tracks: figurines never mutate live birds' MoLang state. */
final class FigurineAnimationFrames {
    record Transform(float[] rotation,float[] position,float[] scale){}
    private record Key(double time,IValue[] pre,IValue[] post,boolean smooth){}
    private record Track(List<Key> keys){
        float[] at(double time){
            int i=0;while(i+1<keys.size()&&keys.get(i+1).time<=time)i++;
            Key a=keys.get(i);float[] result=new float[3];
            if(i+1==keys.size()||time<=keys.get(0).time){for(int n=0;n<3;n++)result[n]=finite(a.post[n].get());return result;}
            Key b=keys.get(i+1);double t=Math.max(0,Math.min(1,(time-a.time)/(b.time-a.time)));
            for(int n=0;n<3;n++){
                double p1=a.post[n].get(),p2=b.pre[n].get(),v;
                if(a.smooth||b.smooth){double p0=keys.get(Math.max(0,i-1)).post[n].get(),p3=keys.get(Math.min(keys.size()-1,i+2)).pre[n].get();
                    v=.5*((2*p1)+(-p0+p2)*t+(2*p0-5*p1+4*p2-p3)*t*t+(-p0+3*p1-3*p2+p3)*t*t*t);
                }else v=p1+(p2-p1)*t;
                result[n]=finite(v);
            }
            return result;
        }
    }
    private record Bone(Track rotation,Track position,Track scale){}
    private static final Map<String,Clip> CACHE=new HashMap<>();
    private static final Pattern VARIABLE=Pattern.compile("(?:query|variable|q|v)\\.[A-Za-z_][A-Za-z0-9_]*");
    private static final class Clip {
        final MathBuilder math=new MathBuilder();final Map<String,Bone> bones=new LinkedHashMap<>();
        final boolean finiteLength;
        final double lengthTicks;
        Clip(JsonObject json){
            finiteLength=json.has("animation_length")||json.getAsJsonObject("bones").toString().matches("(?s).*\\\"[0-9]+\\.[0-9]+\\\"\\s*:.*");
            var original=new HashMap<>(math.functions);for(var entry:original.entrySet())math.functions.put("math."+entry.getKey(),entry.getValue());
            math.functions.put("math.sin",SinDegrees.class);math.functions.put("math.cos",CosDegrees.class);
            math.register(new Variable("query.anim_time",0));math.register(new Variable("variable.wing_stroke_time",0));
            for(var entry:json.getAsJsonObject("bones").entrySet()){
                var b=entry.getValue().getAsJsonObject();bones.put(entry.getKey(),new Bone(track(b.get("rotation")),track(b.get("position")),track(b.get("scale"))));
            }
            double last=0;for(var bone:bones.values())for(var track:new Track[]{bone.rotation,bone.position,bone.scale})
                if(track!=null&&!track.keys.isEmpty())last=Math.max(last,track.keys.get(track.keys.size()-1).time);
            lengthTicks=Math.max(.001,json.has("animation_length")?json.get("animation_length").getAsDouble()*20:last>0?last*20:40);
        }
        IValue[] vector(JsonElement element){
            while(element.isJsonObject()){var o=element.getAsJsonObject();element=o.has("vector")?o.get("vector"):o.has("post")?o.get("post"):o.get("pre");}
            IValue[] v=new IValue[3];
            for(int n=0;n<3;n++){
                var e=element.isJsonArray()?element.getAsJsonArray().get(n):element;String text=e.getAsString();
                var names=VARIABLE.matcher(text);while(names.find())if(!math.variables.containsKey(names.group()))math.register(new Variable(names.group(),0));
                try{
                    try{v[n]=new Constant(Double.parseDouble(text));}
                    catch(NumberFormatException expression){v[n]=math.parse(text);}
                }catch(Exception error){throw new IllegalArgumentException("Invalid original figurine animation expression: "+text,error);}
            }
            return v;
        }
        Track track(JsonElement e){
            if(e==null)return null;List<Key> keys=new ArrayList<>();
            if(!e.isJsonObject()||e.getAsJsonObject().has("vector")||e.getAsJsonObject().has("post")||e.getAsJsonObject().has("pre")){
                var v=vector(e);keys.add(new Key(0,v,v,false));
            }else for(var item:e.getAsJsonObject().entrySet()){
                double time=Double.parseDouble(item.getKey());var v=item.getValue();var o=v.isJsonObject()?v.getAsJsonObject():null;
                IValue[] pre=vector(o!=null&&o.has("pre")?o.get("pre"):v),post=vector(o!=null&&o.has("post")?o.get("post"):v);
                keys.add(new Key(time,pre,post,o!=null&&o.has("lerp_mode")&&o.get("lerp_mode").getAsString().equals("catmullrom")));
            }
            keys.sort(Comparator.comparingDouble(Key::time));return keys.isEmpty()?null:new Track(List.copyOf(keys));
        }
        Map<String,Transform> sample(double seconds){
            math.variables.get("query.anim_time").set(seconds);math.variables.get("variable.wing_stroke_time").set(seconds);
            if(math.variables.containsKey("q.anim_time"))math.variables.get("q.anim_time").set(seconds);
            Map<String,Transform> result=new HashMap<>();
            bones.forEach((name,b)->result.put(name,new Transform(b.rotation==null?null:b.rotation.at(seconds),b.position==null?null:b.position.at(seconds),b.scale==null?null:b.scale.at(seconds))));
            return result;
        }
    }
    static void clear(){CACHE.clear();}
    static Map<String,Transform> sample(String species,String id,double tick,boolean loop){
        if(id==null||id.isEmpty()||id.equals("gesture"))return Map.of();
        var clip=CACHE.computeIfAbsent(species+"/"+id,key->{
            var resource=new ResourceLocation("guaniao","animations/"+BirdFigurineAnimations.source(species)+".animation.json");
            try(var reader=Minecraft.getInstance().getResourceManager().getResourceOrThrow(resource).openAsReader()){
                return new Clip(JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations").getAsJsonObject(id));
            }catch(IOException error){throw new IllegalStateException("Cannot load original bird clip "+key,error);}
        });
        double time=Math.max(0,tick);
        if(loop&&clip.finiteLength)time%=clip.lengthTicks;
        else if(!loop)time=Math.min(clip.lengthTicks,time);
        return clip.sample(time/20);
    }
    private static float finite(double value){if(!Double.isFinite(value))throw new IllegalStateException("Non-finite figurine animation");return (float)value;}
}
