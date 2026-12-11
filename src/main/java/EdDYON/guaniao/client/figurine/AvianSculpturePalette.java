package EdDYON.guaniao.client.figurine;

import EdDYON.guaniao.content.figurine.AvianSculptureData;
import net.minecraft.resources.ResourceLocation;
import java.util.Locale;

/** Stable, anatomical inlays over a weathered stone body; never a whole-body precious material. */
public final class AvianSculpturePalette {
    public enum Kind { STONE,MOSS,GEM,METAL }
    public enum Region { BODY,EYE,WING,CREST,LEG,FOOT,NECK }
    public enum Swatch {
        STONE("stone",Kind.STONE,0xE7E1D2),LIMESTONE("calcite",Kind.STONE,0xC9C3B2),
        WING_STONE("polished_andesite",Kind.STONE,0xACB1AD),DARK_STONE("polished_deepslate",Kind.STONE,0xBCC0B8),
        ANDESITE("andesite",Kind.STONE,0xD5D1C3),TUFF("tuff",Kind.STONE,0xCECBBB),COBBLE("cobblestone",Kind.STONE,0xC5C4B7),
        MOSS_STONE("mossy_cobblestone",Kind.MOSS,0xC6C8B3),MOSS("moss_block",Kind.MOSS,0x7E8B70),
        COPPER("copper_block",Kind.METAL,0xC9AB82),BRONZE("copper_block",Kind.METAL,0xA98A58),
        AGED_COPPER("weathered_copper",Kind.METAL,0xAFB4A1),PATINA("oxidized_copper",Kind.METAL,0xA5B3A3),
        IRON("iron_block",Kind.METAL,0xA7AFAD),GOLD("gold_block",Kind.METAL,0xBAA579),
        RUBY("amethyst_block",Kind.GEM,0xEF4052),SAPPHIRE("diamond_block",Kind.GEM,0x546FBB),
        EMERALD("emerald_block",Kind.GEM,0x8BAA8B),DIAMOND("diamond_block",Kind.GEM,0x86BDC5),
        WEATHERED("calcite",Kind.STONE,0xBEC4BA),WATER_STAIN("tuff",Kind.STONE,0x83928A),
        AMBER("amethyst_block",Kind.GEM,0xD4AD69),
        AMETHYST("amethyst_block",Kind.GEM,0xB8A9C9),LAPIS("lapis_block",Kind.GEM,0x8F9DB8);
        public final ResourceLocation texture;public final Kind kind;public final int tint;
        Swatch(String texture,Kind kind){this(texture,kind,0xFFFFFF);}
        Swatch(String texture,Kind kind,int tint){this.texture=new ResourceLocation("minecraft","block/"+texture);this.kind=kind;this.tint=tint;}
    }
    public record Patch(String bone,float u,float v,float width,float height,float x,float y,float z,float normalY,float normalZ,boolean eyeSocket,boolean eyeGem,boolean beak){}
    private static final Swatch[] EYES={Swatch.RUBY,Swatch.EMERALD,Swatch.SAPPHIRE,Swatch.AMETHYST,Swatch.DIAMOND};
    private static final Swatch[] WINGS={Swatch.LAPIS,Swatch.EMERALD,Swatch.SAPPHIRE,Swatch.AMETHYST,Swatch.DIAMOND};
    private AvianSculpturePalette(){}
    public static Region region(String bone){
        bone=bone.toLowerCase(Locale.ROOT);
        if(bone.contains("eye"))return Region.EYE;
        if(bone.contains("wing"))return Region.WING;
        if(bone.contains("foot")||bone.contains("feet")||bone.contains("_f_"))return Region.FOOT;
        if(bone.contains("leg"))return Region.LEG;
        if(bone.contains("neck"))return Region.NECK;
        if(bone.startsWith("tianxian")||bone.contains("crest"))return Region.CREST;
        return Region.BODY;
    }
    public static Swatch eyeGem(AvianSculptureData data){
        return switch(data.material()){
            case "emerald_block"->Swatch.EMERALD;case "diamond_block"->Swatch.DIAMOND;case "amethyst_block"->Swatch.AMETHYST;
            case "copper_block","gold_block"->Swatch.AMBER;
            default->EYES[(int)Math.floorMod(mix(seed(data)),EYES.length)];
        };
    }
    public static Swatch wingGem(AvianSculptureData data){
        return switch(data.material()){
            case "emerald_block"->Swatch.EMERALD;case "diamond_block"->Swatch.DIAMOND;case "amethyst_block"->Swatch.AMETHYST;
            case "copper_block","gold_block"->Swatch.AMBER;
            default->WINGS[(int)Math.floorMod(mix(seed(data)^0x57494E47534CL),WINGS.length)];
        };
    }
    public static Swatch metal(AvianSculptureData data){
        return switch(data.material()){
            case "iron_block"->Swatch.IRON;case "copper_block"->Swatch.COPPER;case "gold_block"->Swatch.GOLD;case "oxidized_copper"->Swatch.PATINA;
            default->(mix(seed(data)^0x4D4554414CL)&7)==0?Swatch.GOLD:Swatch.BRONZE;
        };
    }
    public static Swatch at(AvianSculptureData data,Patch p){
        Region region=region(p.bone());
        // The original eye has an outer socket cube and an independently modelled pupil.
        if(p.eyeSocket())return metal(data);
        if(p.eyeGem()||region==Region.EYE)return eyeGem(data);
        float s=p.width()<p.height()?p.u():p.v(),t=p.width()<p.height()?p.v():p.u();
        boolean broad=Math.min(p.width(),p.height())>.065F;
        if(region==Region.WING&&broad){
            // Small pointed inlays follow the feather axis. Muted stone rims keep the wing readable.
            double distance=Double.POSITIVE_INFINITY;
            for(int n=0;n<3;n++){float center=.25F+n*.22F;distance=Math.min(distance,Math.abs(s-.74F)/.075F+Math.abs(t-center)/.055F);}
            if(distance<1)return wingGem(data);
            if(distance<1.25)return metal(data);
            if((s<.045F||s>.955F)&&t>.09F&&t<.93F)return Swatch.DARK_STONE;
        }
        if(region==Region.LEG&&p.bone().startsWith("lowerleg_")&&t>.70F&&t<.77F)return metal(data);
        if(region==Region.NECK&&t>.64F&&t<.72F)return metal(data);
        long seed=seed(data);double moss=noise(seed^0x4D4F53534CL,p.x()*7,p.y()*7,p.z()*7);
        double threshold=.77-(p.normalZ()>.25F&&p.normalY()<.4F?.09:0)-(p.y()<.28F?.06:0)-(data.material().equals("mossy_cobblestone")?.075:0);
        if(moss>threshold){
            return p.normalY()>.75F&&p.y()<.12F&&moss>.92?Swatch.MOSS:Swatch.MOSS_STONE;
        }
        double weather=noise(seed^0x57454154484552L,p.x()*9,p.y()*2.5,p.z()*9);
        if(p.y()<.18F&&p.normalY()<.5F&&weather>.6)return Swatch.WATER_STAIN;
        if(p.y()>.55F&&p.normalY()>.4F&&weather>.56)return Swatch.WEATHERED;
        double stone=noise(seed^0x53544F4E45L,p.x()*4.5,p.y()*4.5,p.z()*4.5);
        if(stone>.63)return Swatch.ANDESITE;
        if(stone<.29)return Swatch.TUFF;
        if(stone<.35&&p.y()<.3F)return Swatch.COBBLE;
        if(p.beak()||region==Region.CREST)return Swatch.DARK_STONE;
        if(p.bone().toLowerCase(Locale.ROOT).startsWith("head#"))return p.y()>.905F?Swatch.DARK_STONE:Swatch.LIMESTONE;
        if(region==Region.BODY&&p.normalZ()<-.35F)return Swatch.LIMESTONE;
        if(region==Region.WING)return Swatch.WING_STONE;
        return Swatch.STONE;
    }
    private static long seed(AvianSculptureData data){return data.variation()==0?0x415649414E4CL:data.variation();}
    private static long mix(long value){value=(value^(value>>>30))*0xbf58476d1ce4e5b9L;value=(value^(value>>>27))*0x94d049bb133111ebL;return value^(value>>>31);}
    private static double point(long seed,int x,int y,int z){return (mix(seed^x*0x632BE59BD9B4E019L^y*0x9E3779B97F4A7C15L^z*0x85157AF5L)>>>11)*0x1.0p-53;}
    private static double smooth(double v){return v*v*(3-2*v);}
    private static double lerp(double a,double b,double f){return a+(b-a)*f;}
    private static double noise(long seed,double x,double y,double z){
        int a=(int)Math.floor(x),b=(int)Math.floor(y),c=(int)Math.floor(z);double u=smooth(x-a),v=smooth(y-b),w=smooth(z-c);
        double lower=lerp(lerp(point(seed,a,b,c),point(seed,a+1,b,c),u),lerp(point(seed,a,b+1,c),point(seed,a+1,b+1,c),u),v);
        double upper=lerp(lerp(point(seed,a,b,c+1),point(seed,a+1,b,c+1),u),lerp(point(seed,a,b+1,c+1),point(seed,a+1,b+1,c+1),u),v);
        return lerp(lower,upper,w);
    }
}
