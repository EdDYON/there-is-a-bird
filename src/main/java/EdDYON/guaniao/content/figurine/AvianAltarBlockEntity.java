package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.registry.GuaniaoBlockEntityTypes;
import EdDYON.guaniao.world.AvianSpringLayout;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** Four shoreline watchers; scheduled work exists only during a stream or the reveal. */
public final class AvianAltarBlockEntity extends BlockEntity {
    private static final DustParticleOptions LIGHT=new DustParticleOptions(new Vector3f(.35F,.87F,.82F),.8F);
    public static final int STREAM_TICKS=56, BURST_TICK=38, CHEST_TICK=56;
    private boolean solved,configured,rewardIssued;
    private int group=-1,initialStep=-1,mask,revealAge=-1;
    private final int[] streamAge={-1,-1,-1,-1};
    private BlockPos center=BlockPos.ZERO,master=BlockPos.ZERO;
    private BlockPos[] watchers=new BlockPos[0];
    private List<List<BlockPos>> routes=List.of();
    private ResourceLocation loot=new ResourceLocation("guaniao","chests/avian_sanctuary");
    private long lootSeed;
    public AvianAltarBlockEntity(BlockPos pos,BlockState state){super(GuaniaoBlockEntityTypes.AVIAN_ALTAR.get(),pos,state);}
    public boolean solved(){return solved;}
    public boolean moonSpring(){return configured;}
    public int channel(){return group;}
    public int activationMask(){return mask;}
    public int revealAge(){return revealAge;}
    public BlockPos poolCenter(){return center;}
    public boolean rewardIssued(){return rewardIssued;}
    public void configure(int group,BlockPos center,BlockPos master,BlockPos[] watchers,List<List<BlockPos>> routes){
        this.group=group;this.center=center.immutable();this.master=master.immutable();
        this.watchers=watchers.clone();this.routes=routes.stream().map(List::copyOf).toList();configured=true;setChanged();
    }
    @Override public void onLoad(){
        super.onLoad();
        if(level instanceof ServerLevel){
            initializeLayout();
            if(configured&&worldPosition.equals(master)&&(mask!=0||revealAge>=0)&&!rewardIssued)wake();
        }
    }
    private void initializeLayout(){
        if(level instanceof ServerLevel&&!configured&&initialStep>=0&&group>=0&&group<4)
            AvianSpringLayout.configure(this,group,((AvianAltarBlock.step(getBlockState())-initialStep)&15)/4);
    }
    public int targetStep(){
        return Math.floorMod((int)Math.round(Math.atan2(center.getX()-worldPosition.getX(),worldPosition.getZ()-center.getZ())*8/Math.PI),16);
    }
    private AvianAltarBlockEntity controller(){
        return configured&&level!=null&&level.hasChunkAt(master)&&level.getBlockEntity(master) instanceof AvianAltarBlockEntity altar&&altar.configured?altar:null;
    }
    public int alignedWatchers(){var controller=controller();return controller==null?0:Integer.bitCount(controller.mask);}
    public boolean acceptAlignment(){
        if(!(level instanceof ServerLevel server)||!configured||solved||AvianAltarBlock.step(getBlockState())!=targetStep())return false;
        var controller=controller();if(controller==null)return false;
        if(AvianSpringLayout.rewardClaimed(server,center)){controller.finishRemembered();solved=true;setChanged();return false;}
        int bit=1<<group;if((controller.mask&bit)!=0){solved=true;setChanged();return false;}
        controller.mask|=bit;controller.streamAge[group]=0;controller.setChanged();controller.wake();
        solved=true;level.setBlock(worldPosition,getBlockState().setValue(AvianAltarBlock.LIT,true),3);setChanged();
        server.playSound(null,worldPosition,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.8F,.8F+group*.12F);
        server.sendParticles(ParticleTypes.GLOW,worldPosition.getX()+.5,worldPosition.getY()+.6,worldPosition.getZ()+.5,12,.25,.15,.25,.01);
        return true;
    }
    private void wake(){if(level instanceof ServerLevel server)server.scheduleTick(worldPosition,getBlockState().getBlock(),2);}
    public void rememberLoot(ResourceLocation table,long seed){loot=table;lootSeed=seed;setChanged();}
    public void finishRemembered(){rewardIssued=true;mask=15;solved=true;revealAge=CHEST_TICK+1;setChanged();}
    public void advance(){
        if(!(level instanceof ServerLevel server)||!configured||!worldPosition.equals(master)||rewardIssued)return;
        if(AvianSpringLayout.rewardClaimed(server,center)){finishRemembered();return;}
        boolean moving=false;
        for(int i=0;i<4;i++)if(streamAge[i]>=0&&streamAge[i]<STREAM_TICKS){
            streamAge[i]=Math.min(STREAM_TICKS,streamAge[i]+2);drawStream(server,i,streamAge[i]);moving|=streamAge[i]<STREAM_TICKS;
        }
        if(mask==15&&!moving){
            if(revealAge<0){revealAge=0;server.playSound(null,center,SoundEvents.BEACON_ACTIVATE,SoundSource.BLOCKS,.55F,1.5F);}
            revealAge+=2;drawConvergence(server);
            if(revealAge>=CHEST_TICK&&placeReward(server)){setChanged();return;}
        }
        setChanged();if(moving||mask==15)wake();
    }
    private void drawStream(ServerLevel server,int group,int age){
        if(group>=routes.size()||routes.get(group).isEmpty())return;
        var route=routes.get(group);double head=(route.size()-1)*Math.min(1,age/(double)STREAM_TICKS);
        // Vanilla luminous stone leaves a readable, persistent water pattern even across a wide pool.
        // Only the authored prismarine floor is changed; player blocks and unloaded chunks are left alone.
        for(int i=0;i<=Math.min(route.size()-1,(int)head);i++){
            var floor=route.get(i).below();
            if(server.hasChunkAt(floor)&&server.getBlockState(floor).is(Blocks.PRISMARINE_BRICKS))
                server.setBlock(floor,Blocks.SEA_LANTERN.defaultBlockState(),3);
        }
        for(int n=0;n<9;n++){
            double at=head-n*.22;if(at<0)break;int index=Math.min(route.size()-1,(int)at),next=Math.min(route.size()-1,index+1);
            var a=route.get(index);var b=route.get(next);double f=at-index;
            double x=a.getX()+.5+(b.getX()-a.getX())*f,z=a.getZ()+.5+(b.getZ()-a.getZ())*f,y=center.getY()+1.07;
            if(server.hasChunkAt(a))server.sendParticles(LIGHT,x,y,z,1,.035,.02,.035,0);
            if(n%3==0&&server.hasChunkAt(a))server.sendParticles(ParticleTypes.GLOW,x,y+.03,z,1,.04,.015,.04,.002);
        }
        if(age==STREAM_TICKS)server.sendParticles(ParticleTypes.GLOW,center.getX()+.5,center.getY()+1.15,center.getZ()+.5,10,.4,.08,.4,.01);
    }
    private void drawConvergence(ServerLevel server){
        if(revealAge>CHEST_TICK)return;
        double t=revealAge/(double)BURST_TICK,r=Math.max(.15,2.5*(1-Math.min(1,t)));
        for(int i=0;i<12;i++){
            double angle=revealAge*.18+i*Math.PI/6;
            server.sendParticles(LIGHT,center.getX()+.5+Math.cos(angle)*r,center.getY()+1.15+Math.min(1,t)*1.7,
                    center.getZ()+.5+Math.sin(angle)*r,1,.025,.025,.025,0);
        }
        if(revealAge==BURST_TICK){
            server.sendParticles(ParticleTypes.FLASH,center.getX()+.5,center.getY()+2.6,center.getZ()+.5,1,0,0,0,0);
            server.sendParticles(ParticleTypes.END_ROD,center.getX()+.5,center.getY()+2.6,center.getZ()+.5,55,.6,.7,.6,.07);
            server.playSound(null,center,SoundEvents.AMETHYST_BLOCK_RESONATE,SoundSource.BLOCKS,.9F,.85F);
        }
    }
    private boolean placeReward(ServerLevel server){
        AvianSpringLayout.restoreLoot(server,center,this);
        // Unloaded or player-built cells are never force-loaded or overwritten.
        BlockPos target=null;
        for(int dy=3;dy<=5;dy++){var p=center.above(dy);if(!server.hasChunkAt(p))return false;
            if(server.getBlockEntity(p) instanceof ChestBlockEntity chest&&chest.getPersistentData().contains("GuaniaoSpring")
                    &&chest.getPersistentData().getLong("GuaniaoSpring")==center.asLong()){
                AvianSpringLayout.claimReward(server,center);finishRemembered();return true;
            }
            if(server.getBlockState(p).isAir()&&server.getBlockState(p.above()).isAir()){target=p;break;}
        }
        if(target==null)return false;
        server.setBlock(target,Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.SOUTH),3);
        if(!(server.getBlockEntity(target) instanceof ChestBlockEntity chest))return false;
        chest.setLootTable(loot,lootSeed==0?server.random.nextLong():lootSeed);
        chest.setCustomName(Component.translatable("container.guaniao.spring_reward"));
        chest.getPersistentData().putLong("GuaniaoSpring",center.asLong());chest.setChanged();
        AvianSpringLayout.claimReward(server,center);finishRemembered();
        server.sendParticles(ParticleTypes.GLOW,target.getX()+.5,target.getY()+.5,target.getZ()+.5,32,.7,.6,.7,.025);
        server.playSound(null,target,SoundEvents.PLAYER_LEVELUP,SoundSource.BLOCKS,.65F,1.3F);return true;
    }
    @Override protected void saveAdditional(CompoundTag tag){
        super.saveAdditional(tag);tag.putBoolean("Solved",solved);tag.putInt("Group",group);tag.putInt("InitialStep",initialStep);
        tag.putBoolean("Configured",configured);
        if(!configured)return;
        tag.putLong("Center",center.asLong());tag.putLong("Master",master.asLong());tag.putLongArray("Watchers",Arrays.stream(watchers).mapToLong(BlockPos::asLong).toArray());
        var paths=new ListTag();for(var route:routes)paths.add(new LongArrayTag(route.stream().mapToLong(BlockPos::asLong).toArray()));tag.put("Routes",paths);
        tag.putInt("Mask",mask);tag.putIntArray("StreamAge",streamAge);tag.putInt("RevealAge",revealAge);tag.putBoolean("RewardIssued",rewardIssued);
        tag.putString("RewardTable",loot.toString());tag.putLong("RewardSeed",lootSeed);
    }
    @Override public void load(CompoundTag tag){
        super.load(tag);mask=0;revealAge=-1;rewardIssued=false;Arrays.fill(streamAge,-1);
        center=BlockPos.ZERO;master=BlockPos.ZERO;watchers=new BlockPos[0];routes=List.of();lootSeed=0;
        loot=new ResourceLocation("guaniao","chests/avian_sanctuary");
        solved=tag.getBoolean("Solved");configured=tag.getBoolean("Configured");group=tag.contains("Group")?tag.getInt("Group"):-1;
        initialStep=tag.contains("InitialStep")?tag.getInt("InitialStep"):-1;
        if(!configured){initializeLayout();return;}
        center=BlockPos.of(tag.getLong("Center"));master=BlockPos.of(tag.getLong("Master"));watchers=Arrays.stream(tag.getLongArray("Watchers")).mapToObj(BlockPos::of).toArray(BlockPos[]::new);
        var paths=new ArrayList<List<BlockPos>>();for(var value:tag.getList("Routes",Tag.TAG_LONG_ARRAY))paths.add(Arrays.stream(((LongArrayTag)value).getAsLongArray()).mapToObj(BlockPos::of).toList());routes=List.copyOf(paths);
        mask=tag.getInt("Mask")&15;Arrays.fill(streamAge,-1);var ages=tag.getIntArray("StreamAge");System.arraycopy(ages,0,streamAge,0,Math.min(4,ages.length));
        revealAge=tag.contains("RevealAge")?tag.getInt("RevealAge"):-1;rewardIssued=tag.getBoolean("RewardIssued");
        var table=ResourceLocation.tryParse(tag.getString("RewardTable"));if(table!=null)loot=table;lootSeed=tag.getLong("RewardSeed");
    }
    @Override public CompoundTag getUpdateTag(){var tag=new CompoundTag();tag.putBoolean("Solved",solved);return tag;}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
