package EdDYON.guaniao.world;

import java.util.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Seeded, widely spaced bowls. The same horizontal field drives biomes and terrain. */
public final class AvianBasinShape {
    public static final int CELL=3072, CLOUD_Y=88, WATER_Y=10;
    private static final Map<Climate.Sampler,Map<Long,Basin>> CACHE=Collections.synchronizedMap(new WeakHashMap<>());
    public record Basin(int x,int z,double rx,double rz,double phase,boolean selected){}
    public record Shape(Basin basin,double radius,double weight,double height,boolean clearing){}
    public record Lake(int x,int z,double rx,double rz){}
    public record Village(int x,int z,int height){}
    private static final Map<Basin,Village> VILLAGES=Collections.synchronizedMap(new LinkedHashMap<>(128,.75F,true){
        @Override protected boolean removeEldestEntry(Map.Entry<Basin,Village> entry){return size()>256;}
    });
    private AvianBasinShape(){}
    private static long hash(long x){x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;x=(x^(x>>>27))*0x94d049bb133111ebL;return x^(x>>>31);}
    private static double unit(long value){return (hash(value)>>>11)*0x1.0p-53;}
    public static Basin layout(int cellX,int cellZ){
        long h=hash((((long)cellX<<32)^(cellZ&0xffffffffL))^0x415649414e424153L);
        return new Basin(cellX*CELL+CELL/2+(int)((unit(h)-.5)*400),cellZ*CELL+CELL/2+(int)((unit(h+1)-.5)*400),
                820+unit(h+2)*180,730+unit(h+3)*180,unit(h+4)*Math.PI*2,true);
    }
    public static Village village(Basin basin){return VILLAGES.computeIfAbsent(basin,b->{
        Village best=null;double score=-Double.MAX_VALUE;var lake=mainLake(b);var pond=secondLake(b);
        for(var offset:new double[][]{{-.33,.25},{.29,.32},{.10,-.34}}){
            int x=((int)Math.floor(b.x+offset[0]*b.rx)>>4)*16+8,z=((int)Math.floor(b.z+offset[1]*b.rz)>>4)*16+8;
            double clearance=Double.MAX_VALUE;
            for(int dx=-112;dx<=112;dx+=56)for(int dz=-112;dz<=112;dz+=56){
                double dry=Math.min(Math.abs(z+dz-channel(b,x+dx))-32,
                        Math.min((Math.hypot((x+dx-lake.x)/lake.rx,(z+dz-lake.z)/lake.rz)-1.25)*Math.min(lake.rx,lake.rz),
                                (Math.hypot((x+dx-pond.x)/pond.rx,(z+dz-pond.z)/pond.rz)-1.25)*Math.min(pond.rx,pond.rz)));
                clearance=Math.min(clearance,dry);
            }
            if(clearance>score){score=clearance;best=new Village(x,z,Math.max(18,(int)Math.round(rolling(b,x,z))));}
        }return best;
    });}
    public static Basin basin(Climate.Sampler sampler,int cellX,int cellZ){
        Map<Long,Basin> cache;
        synchronized(CACHE){cache=CACHE.computeIfAbsent(sampler,key->Collections.synchronizedMap(new LinkedHashMap<>(128,.75F,true){
            @Override protected boolean removeEldestEntry(Map.Entry<Long,Basin> entry){return size()>256;}
        }));}
        long key=((long)cellX<<32)^(cellZ&0xffffffffL);
        return cache.computeIfAbsent(key,ignored->{
            var layout=layout(cellX,cellZ);int x=layout.x,z=layout.z;
            double macro=sampler.temperature().compute(new DensityFunction.SinglePointContext((int)Math.floor(x/14.6),80,(int)Math.floor(z/14.6)));
            double inland=sampler.continentalness().compute(new DensityFunction.SinglePointContext(x,80,z));
            return new Basin(x,z,layout.rx,layout.rz,layout.phase,macro>=.18&&macro<=.42&&inland>.12);
        });
    }
    public static Shape sample(Climate.Sampler sampler,int x,int z){
        var b=basin(sampler,Math.floorDiv(x,CELL),Math.floorDiv(z,CELL));if(!b.selected)return null;
        return sample(b,x,z);
    }
    public static Shape sample(Basin b,int x,int z){
        double dx=(x-b.x)/b.rx,dz=(z-b.z)/b.rz,angle=Math.atan2(dz,dx);
        double radius=Math.hypot(dx,dz)/(1+.045*Math.sin(angle*3+b.phase)+.025*Math.cos(angle*5-b.phase));
        if(radius>=1.20)return null;
        double weight=1-smooth(1.06,1.20,radius);
        double floor=rolling(b,x,z);
        double river=1-smooth(3.8+Math.sin(x/57.0+b.phase),24+4*Math.cos(x/93.0),Math.abs(z-channel(b,x)));
        floor=Mth.lerp(river,floor,7.1);
        double lake=lakeStrength(b,x,z);
        floor=Mth.lerp(lake,floor,4.7+1.1*Math.sin(x/39.0)*Math.cos(z/47.0));
        var main=mainLake(b);double island=Math.hypot((x-main.x+37)/42.0,(z-main.z-19)/34.0);
        floor=Mth.lerp(1-smooth(.48,1.28,island),floor,16+2.5*Math.sin(x/31.0+b.phase));
        double pocket1=Math.hypot((dx+.33)/.074,(dz-.25)/.080),pocket2=Math.hypot((dx-.29)/.076,(dz-.32)/.071),pocket3=Math.hypot((dx-.10)/.069,(dz+.34)/.080);
        double pocket=Math.min(pocket1,Math.min(pocket2,pocket3));
        double home=rolling(b,b.x+(pocket1<pocket2&&pocket1<pocket3?-0.33:pocket2<pocket3?.29:.10)*b.rx,b.z+(pocket1<pocket2&&pocket1<pocket3?.25:pocket2<pocket3?.32:-.34)*b.rz);
        if(lake<.05&&river<.1)floor=Mth.lerp((1-smooth(.35,1.25,pocket))*.72,floor,home);
        double terraces=8*smooth(.71,.77,radius)+12*smooth(.79,.84,radius)+66*smooth(.86,1.015,radius);
        double gap=Math.max(Math.exp(-Math.pow(wrap(angle-b.phase)/.11,2)),Math.exp(-Math.pow(wrap(angle-b.phase-Math.PI*.93)/.13,2)));
        terraces*=1-gap*.87;
        boolean clearing=pocket<1;
        return new Shape(b,radius,weight,floor+terraces,clearing);
    }
    private static double rolling(Basin b,double x,double z){
        double dx=x-b.x,dz=z-b.z;
        return 22+7.5*Math.sin(dx/176+b.phase)*Math.cos(dz/217-b.phase*.6)+4.2*Math.sin((dx+dz)/91+b.phase)+2.0*Math.cos((dx-dz)/61)
                +9*Math.exp(-Math.pow((dx+b.rx*.12)/165,2)-Math.pow((dz-b.rz*.40)/132,2));
    }
    public static double channel(Basin b,double x){return b.z+Math.sin((x-b.x)/187.0+b.phase)*88+Math.cos((x-b.x)/97.0-b.phase*.3)*23;}
    public static Lake mainLake(Basin b){int x=b.x+(int)(b.rx*.22);return new Lake(x,(int)channel(b,x)-14,190,145);}
    public static Lake secondLake(Basin b){int x=b.x-(int)(b.rx*.32);return new Lake(x,(int)channel(b,x)+26,118,91);}
    public static double lakeStrength(Basin b,double x,double z){return Math.max(lakeStrength(mainLake(b),b.phase,x,z),lakeStrength(secondLake(b),b.phase+1.7,x,z));}
    private static double lakeStrength(Lake lake,double phase,double x,double z){
        double dx=(x-lake.x)/lake.rx,dz=(z-lake.z)/lake.rz,angle=Math.atan2(dz,dx);
        double radius=Math.hypot(dx,dz)/(1+.10*Math.sin(angle*3+phase)+.06*Math.cos(angle*5-phase)+.035*Math.sin(x/31+z/43));
        return 1-smooth(.72,1.22,radius);
    }
    public static double grove(Basin b,int x,int z){return .5+.29*Math.sin((x-b.x)/113.0+b.phase)+.23*Math.cos((z-b.z)/139.0-b.phase);}
    public static double smooth(double a,double b,double value){double t=Mth.clamp((value-a)/(b-a),0,1);return t*t*(3-2*t);}
    private static double wrap(double angle){return Math.atan2(Math.sin(angle),Math.cos(angle));}
}
