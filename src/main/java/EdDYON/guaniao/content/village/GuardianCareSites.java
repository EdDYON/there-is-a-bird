package EdDYON.guaniao.content.village;

import EdDYON.guaniao.content.bath.BirdBathBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Resolve the generated plot's care points once, using the same native rotation as its template. */
public final class GuardianCareSites {
    private GuardianCareSites(){}
    public static void resolve(BirdBathBlockEntity bath,Rotation rotation){
        var data=bath.getPersistentData();if(!data.getBoolean("GuaniaoVillageCare")||data.getBoolean("CareResolved"))return;
        for(String key:new String[]{"CareWater","CareSupply"}){
            var delta=data.getIntArray(key+"Delta");if(delta.length==3)data.putLong(key,world(bath.getBlockPos(),delta,0,rotation).asLong());
        }
        var deltas=data.getIntArray("CareGardenDeltas");long[] plants=new long[deltas.length/3];
        for(int i=0;i<plants.length;i++)plants[i]=world(bath.getBlockPos(),deltas,i*3,rotation).asLong();
        data.putLongArray("CareGarden",plants);data.putBoolean("CareResolved",true);bath.setChanged();
    }
    private static BlockPos world(BlockPos anchor,int[] values,int index,Rotation rotation){
        return StructureTemplate.transform(new BlockPos(values[index],values[index+1],values[index+2]),Mirror.NONE,rotation,BlockPos.ZERO).offset(anchor);
    }
}
