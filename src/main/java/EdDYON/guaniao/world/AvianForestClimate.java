package EdDYON.guaniao.world;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.*;

/** Seeded inland basin regions, preserving protected and third-party biomes. */
public final class AvianForestClimate {
    public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME,
            new ResourceLocation("guaniao", "relic_feather_forest"));
    private static final Map<Climate.ParameterList<Holder<Biome>>,Binding> SOURCES=Collections.synchronizedMap(new WeakHashMap<>());
    private record Binding(Climate.ParameterList<Holder<Biome>> original,Holder<Biome> forest){}
    private static final Map<Climate.Sampler,Map<AvianBasinShape.Basin,Optional<AvianBasinShape.Village>>> SETTLEMENTS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Climate.Sampler,Binding> LAND_MASKS=Collections.synchronizedMap(new WeakHashMap<>());
    private static Map<AvianBasinShape.Basin,Optional<AvianBasinShape.Village>> settlements(Climate.Sampler sampler){
        synchronized(SETTLEMENTS){return SETTLEMENTS.computeIfAbsent(sampler,key->Collections.synchronizedMap(new LinkedHashMap<>(64,.75F,true){
            @Override protected boolean removeEldestEntry(Map.Entry<AvianBasinShape.Basin,Optional<AvianBasinShape.Village>> entry){return size()>128;}
        }));}
    }
    public static AvianBasinShape.Village village(Climate.Sampler sampler,AvianBasinShape.Basin basin){
        var source=LAND_MASKS.get(sampler);return source==null?null:settlement(source,sampler,basin);
    }
    private static AvianBasinShape.Village settlement(Binding source,Climate.Sampler sampler,AvianBasinShape.Basin basin){
        return settlements(sampler).computeIfAbsent(basin,b->{
            var preferred=AvianBasinShape.village(b);
            // Test the original land mask directly: selecting a settlement must never recurse through the mapped biome source.
            for(int ring=0;ring<=14;ring++)for(int dx=-ring;dx<=ring;dx++)for(int dz=-ring;dz<=ring;dz++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=ring)continue;
                int x=preferred.x()+dx*64,z=preferred.z()+dz*64;var shape=AvianBasinShape.sample(b,x,z);
                if(shape==null||shape.radius()>.70||!fitsSettlement(source,sampler,b,x,z))continue;
                return Optional.of(new AvianBasinShape.Village(x,z,Math.max(18,(int)Math.round(shape.height()))));
            }
            return Optional.empty();
        }).orElse(null);
    }
    private static boolean fitsSettlement(Binding source,Climate.Sampler sampler,AvianBasinShape.Basin basin,int x,int z){
        for(int step:new int[]{240,16})for(int dx=-240;dx<=240;dx+=step)for(int dz=-240;dz<=240;dz+=step){
            // The village occupies four avenues. Unbuilt corner meadows may keep
            // their ponds and relief instead of vetoing the entire settlement.
            if(Math.min(Math.abs(dx),Math.abs(dz))>96)continue;
            int bx=x+dx,bz=z+dz;var shape=AvianBasinShape.sample(basin,bx,bz);
            if(shape==null||shape.radius()>.82||shape.height()<9||AvianBasinShape.lakeStrength(basin,bx,bz)>.02
                    ||Math.abs(bz-AvianBasinShape.channel(basin,bx))<35||!nativeLand(source,sampler,bx>>2,bz>>2))return false;
        }return true;
    }
    private static boolean nativeLand(Binding source,Climate.Sampler sampler,int x,int z){
        var surface=sampler.sample(x,20,z);var biome=source.original.findValue(surface);
        return biome.unwrapKey().map(key->key.location().getNamespace().equals("minecraft")).orElse(false)
                &&surface.continentalness()>Climate.quantizeCoord(.02F)
                &&!biome.is(Biomes.DESERT)&&!biome.is(Biomes.BADLANDS)&&!biome.is(Biomes.ERODED_BADLANDS)&&!biome.is(Biomes.WOODED_BADLANDS)
                &&!biome.is(Biomes.ICE_SPIKES)&&!biome.is(Biomes.FROZEN_PEAKS)&&!biome.is(Biomes.JAGGED_PEAKS);
    }
    private AvianForestClimate() { }

    public static Climate.ParameterList<Holder<Biome>> insert(Climate.ParameterList<Holder<Biome>> original, Holder<Biome> forest) {
        var values = new ArrayList<Pair<Climate.ParameterPoint, Holder<Biome>>>();
        values.addAll(original.values());
        // Advertise the biome to vanilla structure placement and /locate, while preserving the original index.
        values.add(Pair.of(Climate.parameters(2,2,2,2,2,2,1),forest));
        var expanded=new Climate.ParameterList<>(values);
        SOURCES.put(expanded,new Binding(original,forest));
        return expanded;
    }

    public static Holder<Biome> sample(Climate.ParameterList<Holder<Biome>> parameters,int x,int y,int z,Climate.Sampler sampler){
        Binding source=SOURCES.get(parameters);if(source==null)return null;
        LAND_MASKS.put(sampler,source);
        var actual=sampler.sample(x,y,z);var ordinary=source.original.findValue(actual);
        int bx=net.minecraft.core.QuartPos.toBlock(x),bz=net.minecraft.core.QuartPos.toBlock(z);
        var shape=AvianBasinShape.sample(sampler,bx,bz);if(shape==null||shape.weight()<.0001||net.minecraft.core.QuartPos.toBlock(y)<shape.height()-24)return ordinary;
        // The biome and its village are a single decision: unsuitable fragments stay native instead of becoming empty bird forests.
        if(settlement(source,sampler,shape.basin())==null)return ordinary;
        return nativeLand(source,sampler,x,z)?source.forest:ordinary;
    }
}
