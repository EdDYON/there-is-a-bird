package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.config.BirdSpecies;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/** A frozen authored pose, with a material from the active Minecraft block atlas. */
public record AvianSculptureData(String material,int pose,int size,int rotation,long variation,String species) {
    public static final int GROUND_POSES=6,POSES=8;
    public static final List<String> SPECIES=Arrays.stream(BirdSpecies.values()).map(BirdSpecies::id).toList();
    public static final List<String> FLYING_SPECIES=SPECIES.stream().filter(AvianSculptureData::canFly).toList();
    public static boolean canFly(String species){
        var bird=BirdSpecies.fromId(species);
        return bird!=null&&bird!=BirdSpecies.KIWI&&bird!=BirdSpecies.CASSOWARY&&bird!=BirdSpecies.OSTRICH;
    }
    public static int poseCount(String species){return canFly(species)?POSES:GROUND_POSES;}
    public boolean flying(){return pose>=GROUND_POSES;}
    public static final List<String> MATERIALS=List.of("stone","mossy_cobblestone","iron_block","copper_block",
            "gold_block","emerald_block","diamond_block","amethyst_block","oxidized_copper");
    public AvianSculptureData(String material,int pose,int size,int rotation){this(material,pose,size,rotation,0,"night_heron");}
    public AvianSculptureData(String material,int pose,int size,int rotation,long variation){this(material,pose,size,rotation,variation,"night_heron");}
    public AvianSculptureData {
        if(material==null||!MATERIALS.contains(material))material="stone";
        species=BirdSpecies.fromId(species)==null?"night_heron":BirdSpecies.fromId(species).id();
        pose=Mth.clamp(pose,-1,poseCount(species)-1);size=Mth.clamp(size,8,64);rotation=Math.floorMod(rotation,16);
    }
    public CompoundTag write(){
        var tag=new CompoundTag();tag.putString("Material",material);tag.putInt("Pose",pose);
        tag.putInt("Size",size);tag.putInt("Rotation",rotation);tag.putLong("Variation",variation);tag.putString("Species",species);return tag;
    }
    public static AvianSculptureData read(CompoundTag tag){
        return new AvianSculptureData(tag.getString("Material"),tag.contains("Pose")?tag.getInt("Pose"):-1,
                tag.contains("Size")?tag.getInt("Size"):32,tag.getInt("Rotation"),tag.getLong("Variation"),tag.getString("Species"));
    }
}
