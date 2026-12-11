package EdDYON.guaniao.content.village;

import EdDYON.guaniao.content.bath.*;
import EdDYON.guaniao.content.crop.BlueberryBushBlock;
import EdDYON.guaniao.registry.GuaniaoBlocks;
import EdDYON.guaniao.registry.GuaniaoItems;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.behavior.*;
import net.minecraft.world.entity.ai.memory.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraftforge.event.ForgeEventFactory;

/** Short household chores within the native villager schedule and walking system. */
public final class GuardianResidentRoutine extends Behavior<Villager> {
    private enum Kind { CLEAN, REFILL, FETCH, RESTOCK, HARVEST, PLANT, STORE }
    private record Chore(Kind kind, BlockPos pos, @Nullable Item item){}
    private final float speed;
    private BirdBathBlockEntity bath;
    private Chore chore;
    private WalkTarget walk;
    private long next,started;
    private boolean finished;

    public GuardianResidentRoutine(float speed){
        super(Map.of(MemoryModuleType.WALK_TARGET,MemoryStatus.REGISTERED,MemoryModuleType.LOOK_TARGET,MemoryStatus.REGISTERED),600);
        this.speed=speed;
    }
    @Override protected boolean checkExtraStartConditions(ServerLevel level,Villager keeper){
        if(GuardianSocialScene.active(keeper)||GuardianBirdLeading.busy(keeper)||!keeper.getTags().contains("guaniao.guardian")||keeper.isBaby()||keeper.isSleeping()||keeper.isTrading()
                ||keeper.isPassenger()||keeper.hurtTime>0||keeper.getBrain().hasMemoryValue(MemoryModuleType.BREED_TARGET)
                ||level.getGameTime()<Math.max(next,keeper.getPersistentData().getLong("GuardianNextChore")))return false;
        next=level.getGameTime()+160+Math.floorMod(keeper.getUUID().hashCode(),121);
        if(!ForgeEventFactory.getMobGriefingEvent(level,keeper))return false;
        bath=BirdBathAttraction.findNearbyUsableBath(level,keeper.blockPosition(),96,24,b->
                b.getPersistentData().getBoolean("GuaniaoVillageCare")&&b.getPersistentData().getBoolean("CareResolved")&&!b.isOccupied()&&choose(level,keeper,b)!=null).orElse(null);
        if(bath==null)return false;
        chore=choose(level,keeper,bath);
        return chore!=null&&(!usesBath()||bath.tryClaimUse(keeper.getUUID(),640));
    }
    @Nullable private static Chore choose(ServerLevel level,Villager keeper,BirdBathBlockEntity bath){
        if(bath.isDirty()||bath.isSpoiled())return new Chore(Kind.CLEAN,bath.getBlockPos(),null);
        String role=bath.getPersistentData().getString("CareRole");
        if(bath.getContentLevel()<2){
            if(role.equals("water")||role.equals("sugar_water")){
                if(slot(keeper,Items.WATER_BUCKET)>=0&&(role.equals("water")||slot(keeper,Items.SUGAR)>=0))return new Chore(Kind.REFILL,bath.getBlockPos(),null);
                if(slot(keeper,Items.BUCKET)>=0&&bath.getPersistentData().contains("CareWater"))return new Chore(Kind.FETCH,BlockPos.of(bath.getPersistentData().getLong("CareWater")),null);
                if(role.equals("sugar_water")&&slot(keeper,Items.SUGAR)<0)return stock(level,bath,Items.SUGAR);
            }else{
                Item food=role.equals("fish")?Items.COD:Items.BREAD;
                if(slot(keeper,food)>=0)return new Chore(Kind.REFILL,bath.getBlockPos(),food);
                Chore stock=stock(level,bath,food);if(stock!=null)return stock;
            }
        }
        if(keeper.getVillagerData().getProfession()==VillagerProfession.FARMER||keeper.getVillagerData().getProfession()==VillagerProfession.NONE||keeper.getTags().contains("guaniao.gardener")){
            Chore garden=null;double nearest=48*48;
            for(long packed:bath.getPersistentData().getLongArray("CareGarden")){
                BlockPos pos=BlockPos.of(packed);if(!level.hasChunkAt(pos))continue;
                double distance=keeper.distanceToSqr(pos.getCenter());if(distance>nearest)continue;
                var state=level.getBlockState(pos);
                if(state.getBlock() instanceof BlueberryBushBlock&&state.getValue(BlueberryBushBlock.AGE)==BlueberryBushBlock.MAX_AGE)
                    {garden=new Chore(Kind.HARVEST,pos,null);nearest=distance;}
                if(state.isAir()&&slot(keeper,GuaniaoItems.BLUEBERRY.get())>=0&&GuaniaoBlocks.BLUEBERRY_BUSH.get().defaultBlockState().canSurvive(level,pos)){garden=new Chore(Kind.PLANT,pos,null);nearest=distance;}
            }
            if(garden!=null)return garden;
        }
        if(keeper.getInventory().countItem(GuaniaoItems.BLUEBERRY.get())>24&&supply(level,bath)!=null)
            return new Chore(Kind.STORE,BlockPos.of(bath.getPersistentData().getLong("CareSupply")),GuaniaoItems.BLUEBERRY.get());
        if(keeper.getInventory().countItem(GuaniaoItems.EARTHWORM.get())<4){Chore stock=stock(level,bath,GuaniaoItems.EARTHWORM.get());if(stock!=null)return stock;}
        return null;
    }
    @Nullable private static Chore stock(ServerLevel level,BirdBathBlockEntity bath,Item item){
        Container supplies=supply(level,bath);
        if(supplies!=null&&supplies.countItem(item)>0)return new Chore(Kind.RESTOCK,BlockPos.of(bath.getPersistentData().getLong("CareSupply")),item);
        return null;
    }
    @Nullable private static Container supply(ServerLevel level,BirdBathBlockEntity bath){
        var data=bath.getPersistentData();if(!data.contains("CareSupply"))return null;
        BlockPos pos=BlockPos.of(data.getLong("CareSupply"));if(!level.hasChunkAt(pos))return null;
        var entity=level.getBlockEntity(pos);
        return entity instanceof Container inventory&&entity.getPersistentData().getBoolean("GuaniaoVillageSupplies")?inventory:null;
    }
    private static int slot(Villager keeper,Item item){
        for(int i=0;i<keeper.getInventory().getContainerSize();i++)if(keeper.getInventory().getItem(i).is(item))return i;
        return -1;
    }
    private static boolean consume(Villager keeper,Item item,int count){
        if(keeper.getInventory().countItem(item)<count)return false;
        for(int i=0;i<keeper.getInventory().getContainerSize()&&count>0;i++)if(keeper.getInventory().getItem(i).is(item))count-=keeper.getInventory().removeItem(i,count).getCount();
        return true;
    }
    private static void give(ServerLevel level,Villager keeper,ItemStack stack){
        ItemStack remainder=keeper.getInventory().addItem(stack);if(!remainder.isEmpty())keeper.spawnAtLocation(remainder);
    }
    @Override protected void start(ServerLevel level,Villager keeper,long time){
        started=time;finished=false;walk=new WalkTarget(approach(level,keeper,chore.pos),speed,0);
        keeper.getBrain().setMemory(MemoryModuleType.WALK_TARGET,walk);
        keeper.getBrain().setMemory(MemoryModuleType.LOOK_TARGET,new BlockPosTracker(chore.pos));
    }
    @Override protected boolean canStillUse(ServerLevel level,Villager keeper,long time){
        return !GuardianBirdLeading.busy(keeper)&&!finished&&bath!=null&&!bath.isRemoved()&&(!usesBath()||bath.isOccupiedBy(keeper.getUUID()))&&!keeper.isSleeping()&&!keeper.isTrading()
                &&!keeper.isPassenger()&&keeper.hurtTime==0&&level.hasChunkAt(chore.pos)&&ForgeEventFactory.getMobGriefingEvent(level,keeper);
    }
    private boolean usesBath(){return chore!=null&&(chore.kind==Kind.CLEAN||chore.kind==Kind.REFILL);}
    private static BlockPos approach(ServerLevel level,Villager keeper,BlockPos target){
        BlockPos best=null;double score=Double.MAX_VALUE;
        for(int radius=1;radius<=2&&best==null;radius++)for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=radius)continue;
            for(int y=-1;y<=1;y++){
                var pos=target.offset(x,y,z);if(!level.hasChunkAt(pos)||!level.getFluidState(pos).isEmpty()||level.getBlockState(pos).getBlock() instanceof BlueberryBushBlock)continue;
                if(level.getBlockState(pos.below()).getCollisionShape(level,pos.below()).isEmpty())continue;
                var body=keeper.getBoundingBox().move(pos.getX()+.5-keeper.getX(),pos.getY()-keeper.getY(),pos.getZ()+.5-keeper.getZ());
                if(!level.noCollision(keeper,body))continue;double distance=keeper.distanceToSqr(pos.getCenter());
                if(distance<score){score=distance;best=pos;}
            }
        }
        return best==null?target:best;
    }
    @Override protected void tick(ServerLevel level,Villager keeper,long time){
        // Native work and stroll behaviors can replace WALK_TARGET. Keep this
        // short errand's destination until it completes, then release the memory.
        keeper.getBrain().setMemory(MemoryModuleType.WALK_TARGET,walk);
        keeper.getBrain().setMemory(MemoryModuleType.LOOK_TARGET,new BlockPosTracker(chore.pos));
        if(keeper.distanceToSqr(chore.pos.getCenter())>8)return;
        if(time-started<25)return;
        if((time-started)%20!=0)return;
        keeper.getLookControl().setLookAt(chore.pos.getX()+.5,chore.pos.getY()+.5,chore.pos.getZ()+.5);
        keeper.swing(InteractionHand.MAIN_HAND);
        switch(chore.kind){
            case CLEAN -> {
                if(bath.cleanByHand()){
                    mark(keeper,"Clean");level.sendParticles(ParticleTypes.SPLASH,bath.getBlockPos().getX()+.5,bath.getBlockPos().getY()+1,bath.getBlockPos().getZ()+.5,5,.25,.1,.25,.01);
                    level.playSound(null,chore.pos,SoundEvents.GENERIC_SPLASH,SoundSource.NEUTRAL,.3F,1.2F);
                }
                finished=!bath.isDirty()&&!bath.isSpoiled();
            }
            case REFILL -> {
                String role=bath.getPersistentData().getString("CareRole");
                if(role.equals("water")||role.equals("sugar_water")){
                    if((bath.isEmpty()||bath.getContentType()==BirdBathContentType.WATER||bath.containsSugarWater())&&slot(keeper,Items.WATER_BUCKET)>=0
                            &&(role.equals("water")||slot(keeper,Items.SUGAR)>=0)){
                        consume(keeper,Items.WATER_BUCKET,1);give(level,keeper,new ItemStack(Items.BUCKET));
                        if(role.equals("sugar_water"))consume(keeper,Items.SUGAR,1);
                        bath.setContent(role.equals("water")?BirdBathContentType.WATER:BirdBathContentType.SUGAR_WATER,3);
                        level.playSound(null,chore.pos,SoundEvents.BUCKET_EMPTY,SoundSource.NEUTRAL,.5F,1);mark(keeper,"Refill");
                    }
                }else{
                    BirdBathContentType content=role.equals("fish")?BirdBathContentType.FISH:BirdBathContentType.BREAD;
                    int count=Math.min(3-bath.getContentLevel(),keeper.getInventory().countItem(chore.item));
                    if(count>0&&bath.canAccept(content)&&consume(keeper,chore.item,count)){bath.addContent(content,count);mark(keeper,"Refill");}
                }
                finished=true;
            }
            case FETCH -> {
                var state=level.getBlockState(chore.pos);
                if(slot(keeper,Items.BUCKET)>=0&&state.getBlock() instanceof BucketPickup pickup){
                    ItemStack water=pickup.pickupBlock(level,chore.pos,state);
                    if(water.is(Items.WATER_BUCKET)){consume(keeper,Items.BUCKET,1);give(level,keeper,water);mark(keeper,"Fetch");level.playSound(null,chore.pos,SoundEvents.BUCKET_FILL,SoundSource.NEUTRAL,.5F,1);}
                }
                finished=true;
            }
            case HARVEST -> {
                ItemStack fruit=BlueberryBushBlock.harvest(level,chore.pos,keeper);
                if(!fruit.isEmpty()){give(level,keeper,fruit);mark(keeper,"Harvest");}finished=true;
            }
            case PLANT -> {
                var plant=GuaniaoBlocks.BLUEBERRY_BUSH.get().defaultBlockState();
                if(level.getBlockState(chore.pos).isAir()&&plant.canSurvive(level,chore.pos)&&slot(keeper,GuaniaoItems.BLUEBERRY.get())>=0
                        &&level.setBlock(chore.pos,plant,Block.UPDATE_ALL)){consume(keeper,GuaniaoItems.BLUEBERRY.get(),1);mark(keeper,"Plant");
                    level.playSound(null,chore.pos,SoundEvents.CROP_PLANTED,SoundSource.NEUTRAL,.5F,1);}
                finished=true;
            }
            case RESTOCK -> {
                Container supplies=supply(level,bath);
                if(supplies!=null)for(int i=0;i<supplies.getContainerSize();i++)if(supplies.getItem(i).is(chore.item)){
                    ItemStack moved=supplies.removeItem(i,Math.min(12,supplies.getItem(i).getCount()));int count=moved.getCount();
                    ItemStack rest=keeper.getInventory().addItem(moved);
                    if(!rest.isEmpty()){if(supplies.getItem(i).isEmpty())supplies.setItem(i,rest);else supplies.getItem(i).grow(rest.getCount());}
                    supplies.setChanged();if(rest.getCount()<count)mark(keeper,"Restock");break;
                }
                finished=true;
            }
            case STORE -> {
                Container supplies=supply(level,bath);
                if(supplies!=null){
                    ItemStack fruit=keeper.getInventory().removeItem(slot(keeper,chore.item),8);
                    for(int i=0;i<supplies.getContainerSize()&&!fruit.isEmpty();i++){
                        ItemStack existing=supplies.getItem(i);
                        if(existing.isEmpty()){supplies.setItem(i,fruit.copy());fruit=ItemStack.EMPTY;}
                        else if(ItemStack.isSameItemSameTags(existing,fruit)){int count=Math.min(existing.getMaxStackSize()-existing.getCount(),fruit.getCount());existing.grow(count);fruit.shrink(count);}
                    }
                    if(!fruit.isEmpty())give(level,keeper,fruit);supplies.setChanged();mark(keeper,"Store");
                }
                finished=true;
            }
        }
    }
    private static void mark(Villager keeper,String action){String key="Guardian"+action+"Actions";keeper.getPersistentData().putInt(key,keeper.getPersistentData().getInt(key)+1);}
    @Override protected void stop(ServerLevel level,Villager keeper,long time){
        if(bath!=null)bath.releaseUse(keeper.getUUID());
        if(keeper.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null)==walk)keeper.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        keeper.getPersistentData().putLong("GuardianNextChore",time+120+keeper.getRandom().nextInt(121));
        bath=null;chore=null;walk=null;
    }
}
