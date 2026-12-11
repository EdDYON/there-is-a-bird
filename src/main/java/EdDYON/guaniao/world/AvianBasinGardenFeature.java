package EdDYON.guaniao.world;

import com.mojang.serialization.Codec;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Native cherry groves, mixed woodland, flower meadows and living lake margins. */
public final class AvianBasinGardenFeature extends Feature<NoneFeatureConfiguration> {
    public AvianBasinGardenFeature(Codec<NoneFeatureConfiguration> codec){super(codec);}
    private static boolean grass(BlockState state){return state.is(Blocks.GRASS_BLOCK)||state.is(Blocks.MOSS_BLOCK)||state.is(Blocks.PODZOL);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context){
        var level=context.level();var random=context.random();var origin=context.origin();
        var root=AvianBasinTerrain.column(level.getLevel(),origin.getX(),origin.getZ());if(root.shape()==null||root.shape().radius()>.84)return false;
        int minX=(origin.getX()>>4)<<4,minZ=(origin.getZ()>>4)<<4;boolean changed=false;
        var trees=level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        for(int n=0;n<3;n++){
            int x=minX+random.nextInt(16),z=minZ+random.nextInt(16);var pos=surface(level,x,z);var column=AvianBasinTerrain.column(level.getLevel(),x,z);
            if(column.shape()==null||column.shape().radius()>.84||!grass(level.getBlockState(pos.below()))||!level.getBlockState(pos).canBeReplaced())continue;
            if((column.shape().clearing()&&random.nextInt(5)!=0)||AvianGiantTreeFeature.insideRuin(level,pos,6))continue;
            var b=column.shape().basin();double grove=AvianBasinShape.grove(b,x,z),lake=AvianBasinShape.lakeStrength(b,x,z);
            var key=grove>.43||lake>.12?TreeFeatures.CHERRY:random.nextInt(5)==0?TreeFeatures.FANCY_OAK:random.nextBoolean()?TreeFeatures.BIRCH:TreeFeatures.AZALEA_TREE;
            if(random.nextInt(17)==0)key=TreeFeatures.SUPER_BIRCH_BEES_0002;
            changed|=trees.getOrThrow(key).place(level,context.chunkGenerator(),random,pos);
        }
        for(int n=0;n<92;n++){
            int x=minX+random.nextInt(16),z=minZ+random.nextInt(16);var pos=surface(level,x,z);if(!level.ensureCanWrite(pos))continue;
            var ground=level.getBlockState(pos.below());var current=level.getBlockState(pos);var c=AvianBasinTerrain.column(level.getLevel(),x,z);if(c.shape()==null||c.shape().radius()>.84)continue;
            if(n<3&&ground.is(Blocks.WATER)&&pos.getY()==AvianBasinShape.WATER_Y+1&&current.isAir()&&AvianBasinShape.lakeStrength(c.shape().basin(),x,z)>.6){
                var lily=Blocks.LILY_PAD.defaultBlockState();if(lily.canSurvive(level,pos)){level.setBlock(pos,lily,2);changed=true;}continue;
            }
            if(!grass(ground)||!current.isAir()&&!current.is(Blocks.GRASS)&&!current.is(Blocks.FERN))continue;
            double grove=AvianBasinShape.grove(c.shape().basin(),x,z);
            double patch=.5+.26*Math.sin(x/13.0+z/21.0)+.22*Math.cos(z/17.0-x/29.0);
            BlockState plant;
            if(n%19==0&&nearWater(level,pos)){
                plant=Blocks.SUGAR_CANE.defaultBlockState();if(plant.canSurvive(level,pos)){for(int h=0;h<2+random.nextInt(2);h++){var p=pos.above(h);if(!level.ensureCanWrite(p)||!level.getBlockState(p).isAir()||!plant.canSurvive(level,p))break;level.setBlock(p,plant,2);}changed=true;continue;}
            }
            if(grove>.46&&patch>.43){
                plant=Blocks.PINK_PETALS.defaultBlockState().setValue(PinkPetalsBlock.AMOUNT,1+random.nextInt(4)).setValue(PinkPetalsBlock.FACING,Direction.Plane.HORIZONTAL.getRandomDirection(random));
            }else if(patch>.61){
                var flower=nearWater(level,pos)?Blocks.BLUE_ORCHID:patch>.84?Blocks.ALLIUM:patch>.74?Blocks.OXEYE_DAISY:Blocks.AZURE_BLUET;
                plant=flower.defaultBlockState();
                if(n%23==0&&level.getBlockState(pos.above()).isAir()){
                    plant=(grove>.4?Blocks.PEONY:Blocks.LILAC).defaultBlockState();if(plant.canSurvive(level,pos)){DoublePlantBlock.placeAt(level,plant,pos,2);changed=true;continue;}
                }
            }else if(patch<.23){
                plant=(random.nextBoolean()?Blocks.FERN:Blocks.MOSS_CARPET).defaultBlockState();
                if(n%29==0)plant=Blocks.FLOWERING_AZALEA.defaultBlockState();
            }else{if(n%4!=0)continue;plant=Blocks.GRASS.defaultBlockState();}
            if(plant.canSurvive(level,pos)){level.setBlock(pos,plant,2);changed=true;}
        }
        return changed;
    }
    private static BlockPos surface(WorldGenLevel level,int x,int z){return new BlockPos(x,level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z),z);}
    private static boolean nearWater(WorldGenLevel level,BlockPos pos){for(var direction:Direction.Plane.HORIZONTAL)if(level.getBlockState(pos.below().relative(direction)).is(Blocks.WATER))return true;return false;}
}
