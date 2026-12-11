package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.registry.GuaniaoBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Static mesh; the server validates grounded/flying poses when placement or support changes. */
public final class AvianSculptureBlockEntity extends BlockEntity {
    private static volatile long renderGeneration;
    private AABB cachedRenderBounds;private AvianSculptureData renderData;private BlockState renderState;private long boundsGeneration;
    private float boundsPitch,boundsRoll,boundsYaw,boundsDepth;private boolean boundsCliff;
    /** Transient client geometry metadata; never part of the save or collision shape. */
    public static void invalidateRenderBounds(){renderGeneration++;}
    public boolean hasCurrentRenderBounds(){return cachedRenderBounds!=null&&renderData==data&&renderState==getBlockState()&&boundsGeneration==renderGeneration
            &&boundsCliff==cliffRelief&&boundsPitch==reliefPitch&&boundsRoll==reliefRoll&&boundsYaw==reliefYaw&&boundsDepth==reliefDepth;}
    public void cacheRenderBounds(AABB bounds){cachedRenderBounds=bounds;renderData=data;renderState=getBlockState();boundsGeneration=renderGeneration;
        boundsCliff=cliffRelief;boundsPitch=reliefPitch;boundsRoll=reliefRoll;boundsYaw=reliefYaw;boundsDepth=reliefDepth;}
    private boolean randomSpecies,moonRelic,ancient;
    private boolean cliffRelief;
    private float reliefPitch,reliefRoll,reliefYaw,reliefDepth=1;
    public boolean cliffRelief(){return cliffRelief;}
    public float reliefPitch(){return reliefPitch;}
    public float reliefRoll(){return reliefRoll;}
    public float reliefYaw(){return reliefYaw;}
    public float reliefDepth(){return reliefDepth;}
    private BlockPos cliffBack(){return worldPosition.relative(getBlockState().getValue(AvianSculptureBlock.FACING).getOpposite());}
    public boolean hasCliffSupport(){return level!=null&&level.hasChunkAt(cliffBack())&&level.getBlockState(cliffBack()).isFaceSturdy(level,cliffBack(),getBlockState().getValue(AvianSculptureBlock.FACING));}
    public boolean moonRelic(){return moonRelic;}
    public boolean ancient(){return ancient||moonRelic;}
    private java.util.List<String> allowedSpecies=java.util.List.of();
    private AvianSculptureData data=new AvianSculptureData("stone",-1,32,0);
    public AvianSculptureBlockEntity(BlockPos pos,BlockState state){super(GuaniaoBlockEntityTypes.NIGHT_HERON_SCULPTURE.get(),pos,state);}
    public AvianSculptureData data(){return data;}
    public void setData(AvianSculptureData value){
        data=value;randomSpecies=false;allowedSpecies=java.util.List.of();
        validatePlacement();
        setChanged();if(level!=null&&!level.isClientSide&&!isRemoved())level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);
    }
    @Override public void onLoad(){
        super.onLoad();
        validatePlacement();
        AvianSculptureCollisions.update(this);
    }
    @Override public void setChanged(){super.setChanged();AvianSculptureCollisions.update(this);}
    @Override public void setBlockState(BlockState state){super.setBlockState(state);AvianSculptureCollisions.update(this);}
    @Override public void setRemoved(){AvianSculptureCollisions.remove(this);super.setRemoved();}
    @Override public void onChunkUnloaded(){AvianSculptureCollisions.remove(this);super.onChunkUnloaded();}
    private boolean initializeVariation(){
        if(level!=null&&!level.isClientSide&&(randomSpecies||data.pose()<0||data.variation()==0)){
            var choices=isAirborne()?AvianSculptureData.FLYING_SPECIES:AvianSculptureData.SPECIES;
            if(!allowedSpecies.isEmpty()){
                var fitting=choices.stream().filter(allowedSpecies::contains).toList();if(!fitting.isEmpty())choices=fitting;
            }
            String species=randomSpecies?choices.get(level.random.nextInt(choices.size())):data.species();
            data=new AvianSculptureData(data.material(),data.pose()<0?level.random.nextInt(AvianSculptureData.GROUND_POSES):data.pose(),
                    data.size(),data.rotation(),data.variation()==0?(level.random.nextLong()|1L):data.variation(),species);randomSpecies=false;setChanged();return true;
        }
        return false;
    }
    public static boolean hasSupport(LevelReader level,BlockPos pos){return Block.canSupportCenter(level,pos.below(),Direction.UP);}
    public boolean isAirborne(){return level!=null&&!(cliffRelief&&(!level.hasChunkAt(cliffBack())||hasCliffSupport()))&&!hasSupport(level,worldPosition);}
    public int nextPose(){
        if(cliffRelief&&hasCliffSupport())return Math.floorMod(data.pose()+1,AvianSculptureData.poseCount(data.species()));
        return isAirborne()?AvianSculptureData.GROUND_POSES+Math.floorMod(data.pose()-AvianSculptureData.GROUND_POSES+1,2)
                :Math.floorMod(data.pose()+1,AvianSculptureData.GROUND_POSES);
    }
    /** Run on load, actual changes and scheduled neighbor updates; static sculptures have no entity ticker. */
    public void validatePlacement(){
        if(level==null||level.isClientSide||isRemoved())return;
        if(cliffRelief&&!level.hasChunkAt(cliffBack())){level.scheduleTick(worldPosition,getBlockState().getBlock(),10);return;}
        boolean changed=initializeVariation();
        if(cliffRelief&&hasCliffSupport()){
            if(changed){setChanged();level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);}return;
        }
        if(cliffRelief){cliffRelief=false;reliefPitch=reliefRoll=reliefYaw=0;reliefDepth=1;changed=true;}
        if(isAirborne()&&!AvianSculptureData.canFly(data.species())){
            settleFlightless();return;
        }
        int pose=isAirborne()?(data.flying()?data.pose():AvianSculptureData.GROUND_POSES+(int)((data.variation()>>>1)&1L))
                :(data.flying()?0:data.pose());
        if(pose!=data.pose()){
            data=new AvianSculptureData(data.material(),pose,data.size(),data.rotation(),data.variation(),data.species());
            changed=true;
        }
        if(changed){setChanged();level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);}
    }
    private void settleFlightless(){
        for(int y=worldPosition.getY()-1;y>=level.getMinBuildHeight();y--){
            var support=new BlockPos(worldPosition.getX(),y,worldPosition.getZ());
            if(!Block.canSupportCenter(level,support,Direction.UP))continue;
            var target=support.above();var old=level.getBlockState(target);
            if(!old.isAir()&&!old.canBeReplaced())break;
            if(!old.getFluidState().isEmpty()&&!old.getFluidState().is(net.minecraft.tags.FluidTags.WATER))break;
            var placed=getBlockState().setValue(AvianSculptureBlock.WATERLOGGED,old.getFluidState().is(net.minecraft.tags.FluidTags.WATER));
            if(level.setBlock(target,placed,3)&&level.getBlockEntity(target) instanceof AvianSculptureBlockEntity moved){
                moved.moonRelic=moonRelic;moved.ancient=ancient;moved.setData(data);level.removeBlock(worldPosition,false);return;
            }
            break;
        }
        // A flightless stone bird over a void returns its saved item instead of hovering in a standing pose.
        Block.popResource(level,worldPosition,toItem());level.removeBlock(worldPosition,false);
    }
    public ItemStack toItem(){
        var result=new ItemStack(getBlockState().getBlock().asItem());var tag=data.write();if(moonRelic)tag.putBoolean("MoonRelic",true);if(ancient)tag.putBoolean("Ancient",true);writeRelief(tag);result.addTagElement("BlockEntityTag",tag);return result;
    }
    private void writeRelief(CompoundTag tag){if(cliffRelief){tag.putBoolean("CliffRelief",true);tag.putFloat("ReliefPitch",reliefPitch);tag.putFloat("ReliefRoll",reliefRoll);tag.putFloat("ReliefYaw",reliefYaw);tag.putFloat("ReliefDepth",reliefDepth);}}
    private static float finite(float value,float fallback,float low,float high){return Float.isFinite(value)?net.minecraft.util.Mth.clamp(value,low,high):fallback;}
    @Override protected void saveAdditional(CompoundTag tag){super.saveAdditional(tag);tag.merge(data.write());writeRelief(tag);if(moonRelic)tag.putBoolean("MoonRelic",true);if(ancient)tag.putBoolean("Ancient",true);if(randomSpecies){
            tag.putBoolean("RandomSpecies",true);var pool=new net.minecraft.nbt.ListTag();
            for(var species:allowedSpecies)pool.add(net.minecraft.nbt.StringTag.valueOf(species));tag.put("AllowedSpecies",pool);
        }}
    @Override public void load(CompoundTag tag){super.load(tag);data=AvianSculptureData.read(tag);moonRelic=tag.getBoolean("MoonRelic");ancient=tag.getBoolean("Ancient");randomSpecies=tag.getBoolean("RandomSpecies");
        cliffRelief=tag.getBoolean("CliffRelief");reliefPitch=cliffRelief?finite(tag.getFloat("ReliefPitch"),0,-55,55):0;reliefRoll=cliffRelief?finite(tag.getFloat("ReliefRoll"),0,-35,35):0;reliefYaw=cliffRelief?finite(tag.getFloat("ReliefYaw"),0,-180,180):0;reliefDepth=cliffRelief?finite(tag.contains("ReliefDepth")?tag.getFloat("ReliefDepth"):1,1,.35F,1):1;
        var pool=tag.getList("AllowedSpecies",net.minecraft.nbt.Tag.TAG_STRING);var valid=new java.util.ArrayList<String>();
        for(int i=0;i<Math.min(pool.size(),AvianSculptureData.SPECIES.size());i++)if(AvianSculptureData.SPECIES.contains(pool.getString(i)))valid.add(pool.getString(i));
        allowedSpecies=java.util.List.copyOf(valid);AvianSculptureCollisions.update(this);if(level!=null&&!level.isClientSide)level.scheduleTick(worldPosition,getBlockState().getBlock(),1);}
    @Override public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    @Override public void onDataPacket(Connection connection,ClientboundBlockEntityDataPacket packet){if(packet.getTag()!=null)load(packet.getTag());}
    @Override public AABB getRenderBoundingBox(){return hasCurrentRenderBounds()?cachedRenderBounds:new AABB(worldPosition).inflate(data.size()*6.0);}
}
