package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.config.BirdSpecies;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public record BirdFigurineData(String species, int pose, int rotation, boolean small,
                               boolean stone, boolean animated, boolean ancient, String name,
                               String displayAnimation, String touchAnimation, float yawOffset,
                               float pitch, float roll, float speed, boolean loopDisplay, BirdFigurineSize size) {
    public static final BirdFigurineData BLANK = new BirdFigurineData("", 0, 0, false, false, true, "");

    public BirdFigurineData(String species,int pose,int rotation,boolean small,boolean stone,boolean animated,String name) {
        this(species,pose,rotation,small,stone,animated,false,name);
    }

    public BirdFigurineData(String species,int pose,int rotation,boolean small,boolean stone,boolean animated,boolean ancient,String name) {
        this(species,pose,rotation,small,stone,animated,ancient,name,"","gesture",0,0,0,1,true);
    }

    public BirdFigurineData(String species,int pose,int rotation,boolean small,boolean stone,boolean animated,boolean ancient,String name,
                            String displayAnimation,String touchAnimation,float yawOffset,float pitch,float roll,float speed,boolean loopDisplay) {
        this(species,pose,rotation,small,stone,animated,ancient,name,displayAnimation,touchAnimation,yawOffset,pitch,roll,speed,loopDisplay,
                small ? BirdFigurineSize.SMALL : BirdFigurineSize.ORIGINAL);
    }

    public BirdFigurineData {
        BirdSpecies bird = BirdSpecies.fromId(species);
        species = bird == null ? "" : bird.id();
        pose = Mth.clamp(pose, 0, 2);
        rotation = Math.floorMod(rotation, 16);
        name = name == null ? "" : name.replaceAll("[\\p{Cntrl}]", "").strip();
        if (name.codePointCount(0, name.length()) > 48)
            name = name.substring(0, name.offsetByCodePoints(0, 48));
        displayAnimation = BirdFigurineAnimations.valid(species, displayAnimation) ? displayAnimation : "";
        touchAnimation = "gesture".equals(touchAnimation) || BirdFigurineAnimations.valid(species, touchAnimation) ? touchAnimation : "";
        yawOffset = Float.isFinite(yawOffset) ? Mth.wrapDegrees(yawOffset) : 0;
        pitch = Float.isFinite(pitch) ? Mth.clamp(pitch,-45,45) : 0;
        roll = Float.isFinite(roll) ? Mth.clamp(roll,-30,30) : 0;
        speed = Float.isFinite(speed) ? Mth.clamp(speed,.25F,2) : 1;
        size = size == null ? (small ? BirdFigurineSize.SMALL : BirdFigurineSize.ORIGINAL) : size;
        small = size == BirdFigurineSize.SMALL;
    }

    public boolean blank() { return species.isEmpty(); }
    public float yaw() { return Mth.wrapDegrees(rotation * 22.5F + yawOffset); }
    public BirdFigurineData withSpecies(String value) {
        return new BirdFigurineData(value,0,rotation,small,stone,true,ancient,name,
                "",BirdFigurineAnimations.gesture(value),yawOffset,pitch,roll,speed,loopDisplay,size);
    }
    public BirdFigurineData withPlayback(String display,String touch,float rate,boolean loop) {
        return new BirdFigurineData(species,pose,rotation,small,stone,!touch.isEmpty(),ancient,name,display,touch,yawOffset,pitch,roll,rate,loop,size);
    }
    public BirdFigurineData withPlacement(float yaw,float pitch,float roll,boolean small) {
        return withPlacement(yaw,pitch,roll,small==this.small?size:(small?BirdFigurineSize.SMALL:BirdFigurineSize.ORIGINAL));
    }
    public BirdFigurineData withPlacement(float yaw,float pitch,float roll,BirdFigurineSize size) {
        return new BirdFigurineData(species,pose,0,small,stone,animated,ancient,name,displayAnimation,touchAnimation,yaw,pitch,roll,speed,loopDisplay,size);
    }
    public BirdFigurineData withSize(BirdFigurineSize size) {
        return new BirdFigurineData(species,pose,rotation,small,stone,animated,ancient,name,displayAnimation,touchAnimation,yawOffset,pitch,roll,speed,loopDisplay,size);
    }
    public BirdFigurineData withPose(int pose) {
        return new BirdFigurineData(species,pose,rotation,small,stone,animated,ancient,name,displayAnimation,touchAnimation,yawOffset,pitch,roll,speed,loopDisplay,size);
    }
    public BirdFigurineData withName(String name) {
        return new BirdFigurineData(species,pose,rotation,small,stone,animated,ancient,name,displayAnimation,touchAnimation,yawOffset,pitch,roll,speed,loopDisplay,size);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Species", species);
        tag.putInt("Pose", pose);
        tag.putInt("Rotation", rotation);
        tag.putBoolean("Small", small);
        tag.putString("Size",size.id());
        tag.putBoolean("Stone", stone);
        tag.putBoolean("Animated", animated);
        tag.putBoolean("Ancient", ancient);
        tag.putString("Name", name);
        tag.putString("DisplayAnimation",displayAnimation);tag.putString("TouchAnimation",touchAnimation);
        tag.putInt("PlaybackVersion",2);
        tag.putFloat("FineYaw",yawOffset);tag.putFloat("Pitch",pitch);tag.putFloat("Roll",roll);
        tag.putFloat("AnimationSpeed",speed);tag.putBoolean("LoopDisplay",loopDisplay);
        return tag;
    }

    public static BirdFigurineData read(CompoundTag tag) {
        if (tag == null) return BLANK;
        String species=tag.getString("Species"),display=tag.getString("DisplayAnimation");
        // The first carving release wrote idle automatically. New saves distinguish explicit selections.
        if(tag.getInt("PlaybackVersion")<2&&!display.isEmpty()&&display.equals(BirdFigurineAnimations.idle(species)))display="";
        return new BirdFigurineData(tag.getString("Species"), tag.getInt("Pose"), tag.getInt("Rotation"),
                tag.getBoolean("Small"), tag.getBoolean("Stone"),
                !tag.contains("Animated") || tag.getBoolean("Animated"), tag.getBoolean("Ancient"), tag.getString("Name"),
                display, tag.contains("TouchAnimation")?tag.getString("TouchAnimation"):"gesture",
                tag.getFloat("FineYaw"),tag.getFloat("Pitch"),tag.getFloat("Roll"),
                tag.contains("AnimationSpeed")?tag.getFloat("AnimationSpeed"):1,
                !tag.contains("LoopDisplay")||tag.getBoolean("LoopDisplay"),BirdFigurineSize.read(tag.getString("Size"),tag.getBoolean("Small")));
    }

    public static BirdFigurineData fromItem(ItemStack stack) {
        CompoundTag tag = stack.getTagElement("BlockEntityTag");
        return tag == null ? BLANK : read(tag.getCompound("Figurine"));
    }
}
