package EdDYON.guaniao.world;

import EdDYON.guaniao.mixin.AvianBasinRandomStateAccess;
import java.lang.ref.WeakReference;
import com.mojang.serialization.Codec;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.*;

/** Runtime-only noise wrappers; saved generator settings and other dimensions remain native. */
public final class AvianBasinTerrain {
    private static final Map<Long,WeakReference<Context>> VILLAGE_CONTEXTS=Collections.synchronizedMap(new LinkedHashMap<>(32,.75F,true){
        @Override protected boolean removeEldestEntry(Map.Entry<Long,WeakReference<Context>> entry){return size()>64;}
    });
    private static final Map<RandomState,Context> CONTEXTS=Collections.synchronizedMap(new WeakHashMap<>());
    public record Column(double weight,double height,AvianBasinShape.Shape shape){}
    public static final Column OUTSIDE=new Column(0,0,null);
    public static final class Context {
        private final Map<AvianBasinShape.Basin,AvianBasinShape.Village> villages=Collections.synchronizedMap(new LinkedHashMap<>(32,.75F,true){
            @Override protected boolean removeEldestEntry(Map.Entry<AvianBasinShape.Basin,AvianBasinShape.Village> entry){return size()>64;}
        });
        public AvianBasinShape.Village village(AvianBasinShape.Basin basin){return villages.computeIfAbsent(basin,b->{
            var preferred=AvianBasinShape.village(b);var actual=AvianBasinShape.basin(sampler,Math.floorDiv(b.x(),AvianBasinShape.CELL),Math.floorDiv(b.z(),AvianBasinShape.CELL));
            if(!actual.selected())return preferred;
            source.getNoiseBiome(QuartPos.fromBlock(preferred.x()),40,QuartPos.fromBlock(preferred.z()),sampler);
            var site=AvianForestClimate.village(sampler,actual);return site==null?preferred:site;
        });}
        public boolean hasVillage(AvianBasinShape.Basin basin){village(basin);return AvianForestClimate.village(sampler,basin)!=null;}
        final Climate.Sampler sampler;final BiomeSource source;
        final Map<Long,Column> columns=new ConcurrentHashMap<>();
        private final Map<AvianBasinShape.Basin,List<AvianBasinCliffs.Site>> cliffs=Collections.synchronizedMap(new LinkedHashMap<>(32,.75F,true){
            @Override protected boolean removeEldestEntry(Map.Entry<AvianBasinShape.Basin,List<AvianBasinCliffs.Site>> entry){return size()>128;}
        });
        Context(RandomState random,BiomeSource source){this.sampler=random.sampler();this.source=source;}
        public List<AvianBasinCliffs.Site> cliffs(AvianBasinShape.Basin basin){return cliffs.computeIfAbsent(basin,b->AvianBasinCliffs.selectSites(this,b));}
        public Column column(int x,int z){
            int qx=QuartPos.fromBlock(x),qz=QuartPos.fromBlock(z);long key=((long)qx<<32)^(qz&0xffffffffL);
            if(columns.size()>16384)columns.clear();
            return columns.computeIfAbsent(key,ignored->{
                int bx=QuartPos.toBlock(qx)+2,bz=QuartPos.toBlock(qz)+2;var shape=AvianBasinShape.sample(sampler,bx,bz);
                if(shape==null||!source.getNoiseBiome(qx,40,qz,sampler).is(AvianForestClimate.BIOME))return OUTSIDE;
                var village=village(shape.basin());double settlement=1-AvianBasinShape.smooth(240,312,Math.hypot(bx-village.x(),bz-village.z()));
                double height=shape.height();
                if(AvianBasinShape.lakeStrength(shape.basin(),bx,bz)<.02&&Math.abs(bz-AvianBasinShape.channel(shape.basin(),bx))>=35)height=Mth.lerp(settlement*.65,height,village.height());
                var settled=new AvianBasinShape.Shape(shape.basin(),shape.radius(),shape.weight(),height,shape.clearing());
                return new Column(shape.weight(),height,settled);
            });
        }
    }
    private AvianBasinTerrain(){}
    public static Context context(RandomState random){return CONTEXTS.get(random);}
    public static void bindVillage(long seed,RandomState random,BiomeSource source){
        if(source.possibleBiomes().stream().noneMatch(biome->biome.is(AvianForestClimate.BIOME)))return;
        bind(random,source);var context=context(random);if(context!=null)VILLAGE_CONTEXTS.put(seed,new WeakReference<>(context));
    }
    public static AvianBasinShape.Village village(long seed,AvianBasinShape.Basin basin){
        var reference=VILLAGE_CONTEXTS.get(seed);var context=reference==null?null:reference.get();return context==null?AvianBasinShape.village(basin):context.village(basin);
    }
    public static void bind(RandomState random,BiomeSource source){
        if(!(source instanceof MultiNoiseBiomeSource))return;
        synchronized(CONTEXTS){
            if(CONTEXTS.containsKey(random))return;
            // A datapack or another worldgen mod can supply an overworld source without our biome.
            // Remember that decision, and leave its router/aquifers entirely native.
            if(source.possibleBiomes().stream().noneMatch(biome->biome.is(AvianForestClimate.BIOME))){CONTEXTS.put(random,null);return;}
            var context=new Context(random,source);var router=random.router();
            DensityFunction height=DensityFunctions.cache2d(new Field(context,true)),weight=DensityFunctions.cache2d(new Field(context,false));
            var wrapped=new NoiseRouter(router.barrierNoise(),router.fluidLevelFloodednessNoise(),router.fluidLevelSpreadNoise(),router.lavaNoise(),router.temperature(),router.vegetation(),router.continents(),router.erosion(),router.depth(),router.ridges(),
                    new BasinDensity(context,router.initialDensityWithoutJaggedness(),height,weight),new BasinDensity(context,router.finalDensity(),height,weight),router.veinToggle(),router.veinRidged(),router.veinGap());
            ((AvianBasinRandomStateAccess)(Object)random).guaniao$basinRouter(wrapped);CONTEXTS.put(random,context);
        }
    }
    public static Column column(ServerLevel level,int x,int z){
        if(level.dimension()!=net.minecraft.world.level.Level.OVERWORLD||!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator))return OUTSIDE;
        var random=level.getChunkSource().randomState();
        if(generator.generatorSettings().is(NoiseGeneratorSettings.OVERWORLD)||generator.generatorSettings().is(NoiseGeneratorSettings.LARGE_BIOMES)||generator.generatorSettings().is(NoiseGeneratorSettings.AMPLIFIED))bind(random,generator.getBiomeSource());
        var context=context(random);return context==null?OUTSIDE:context.column(x,z);
    }
    private record Field(Context context,boolean height) implements DensityFunction.SimpleFunction {
        public double compute(FunctionContext at){
            if(!height)return context.column(at.blockX(),at.blockZ()).weight;
            int x=Math.floorDiv(at.blockX()-2,4)*4+2,z=Math.floorDiv(at.blockZ()-2,4)*4+2;
            double tx=(at.blockX()-x)/4.0,tz=(at.blockZ()-z)/4.0;
            var a=context.column(x,z);var b=context.column(x+4,z);var c=context.column(x,z+4);var d=context.column(x+4,z+4);
            double w=Mth.lerp(tz,Mth.lerp(tx,a.weight,b.weight),Mth.lerp(tx,c.weight,d.weight));
            return w<.000001?0:Mth.lerp(tz,Mth.lerp(tx,a.height*a.weight,b.height*b.weight),Mth.lerp(tx,c.height*c.weight,d.height*d.weight))/w;
        }
        public double minValue(){return height?-64:0;}public double maxValue(){return height?192:1;}
        public KeyDispatchDataCodec<? extends DensityFunction> codec(){return KeyDispatchDataCodec.of(Codec.unit(this));}
    }
    private record BasinDensity(Context context,DensityFunction original,DensityFunction height,DensityFunction weight) implements DensityFunction {
        public double compute(FunctionContext at){
            double amount=weight.compute(at);if(amount<=0)return original.compute(at);
            double floor=height.compute(at),caveTop=Math.min(floor-12,-16);amount*=AvianBasinShape.smooth(caveTop-12,caveTop,at.blockY());
            if(amount<=0)return original.compute(at);
            double distance=AvianBasinCliffs.sculpt(context,context.column(at.blockX(),at.blockZ()).shape(),at.blockX(),at.blockY(),at.blockZ(),floor-at.blockY());
            double density=Mth.clamp(distance*.14,-64,64);
            return amount>=.999999?density:Mth.lerp(amount,original.compute(at),density);
        }
        public void fillArray(double[] values,ContextProvider provider){provider.fillAllDirectly(values,this);}
        public DensityFunction mapAll(Visitor visitor){return visitor.apply(new BasinDensity(context,original.mapAll(visitor),height.mapAll(visitor),weight.mapAll(visitor)));}
        public double minValue(){return Math.min(-64,original.minValue());}public double maxValue(){return Math.max(64,original.maxValue());}
        public KeyDispatchDataCodec<? extends DensityFunction> codec(){return KeyDispatchDataCodec.of(Codec.unit(this));}
    }
    public static Aquifer aquifer(Aquifer original,Context context){
        return new Aquifer(){
            boolean custom;
            public BlockState computeSubstance(DensityFunction.FunctionContext at,double density){
                var c=context.column(at.blockX(),at.blockZ());custom=c.weight>=.999999&&(at.blockY()>=c.height-12||c.shape!=null&&c.shape.radius()>.82&&c.shape.radius()<1.10&&at.blockY()>=18);
                if(!custom)return original.computeSubstance(at,density);
                if(density>0)return null;
                return at.blockY()<=AvianBasinShape.WATER_Y?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState();
            }
            public boolean shouldScheduleFluidUpdate(){return !custom&&original.shouldScheduleFluidUpdate();}
        };
    }
}
