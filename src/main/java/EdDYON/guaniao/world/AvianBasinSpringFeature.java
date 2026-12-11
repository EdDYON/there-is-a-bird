package EdDYON.guaniao.world;

import com.mojang.serialization.Codec;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.Blocks;

/** Rock faces, moss seams and sparse springs on the exposed basin walls. */
public final class AvianBasinSpringFeature extends Feature<NoneFeatureConfiguration> {
    public AvianBasinSpringFeature(Codec<NoneFeatureConfiguration> codec){super(codec);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context){
        var level=context.level();var origin=context.origin();var chunk=new ChunkPos(origin);AvianBasinTerrain.Column column=null;
        // The random feature origin may sit just outside the wall; inspect the chunk footprint so sweeps do not lose a seam.
        for(int dx:new int[]{0,8,15})for(int dz:new int[]{0,8,15}){
            var c=AvianBasinTerrain.column(level.getLevel(),chunk.getMinBlockX()+dx,chunk.getMinBlockZ()+dz);
            if(c.shape()!=null&&c.shape().radius()>.78&&c.shape().radius()<1.14&&c.height()>30)column=c;
        }
        if(column==null)return false;
        if(AvianGiantTreeFeature.insideRuin(level,origin))return false;
        AvianCliffDecorations.decorate(level,chunk,column.shape().basin());
        boolean changed=true;
        if(context.random().nextInt(96)!=0)return changed;
        var basin=column.shape().basin();var direction=Direction.getNearest(basin.x()-origin.getX(),0,basin.z()-origin.getZ());
        for(int step=0;step<8;step++){
            var at=origin.relative(direction,step);int top=level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,at.getX(),at.getZ())-1;
            var source=new BlockPos(at.getX(),top-1,at.getZ());var exit=source.relative(direction);
            if(!level.getBlockState(exit).isAir()){source=source.above();exit=source.relative(direction);}
            if(!level.ensureCanWrite(source)||!level.getBlockState(exit).isAir())continue;
            var rock=level.getBlockState(source);if(!rock.is(BlockTags.BASE_STONE_OVERWORLD)&&!rock.is(BlockTags.DIRT))continue;
            if(!level.getBlockState(source.below()).isSolid())continue;
            level.setBlock(source,Blocks.WATER.defaultBlockState(),2);level.scheduleTick(source,Fluids.WATER,5);return true;
        }
        return changed;
    }
}
