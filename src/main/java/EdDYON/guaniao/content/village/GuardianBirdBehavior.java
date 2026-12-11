package EdDYON.guaniao.content.village;

import EdDYON.guaniao.content.bird.*;
import EdDYON.guaniao.content.bird.command.BirdCommandMode;
import EdDYON.guaniao.content.bird.flight.*;
import EdDYON.guaniao.content.bird.sparrow.SparrowEntity;
import EdDYON.guaniao.registry.GuaniaoItems;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;

/** One modest companion per household. A goal owns intent; the existing sparrow motor owns flight. */
public final class GuardianBirdBehavior {
    public static final String OWNER="GuaniaoVillageKeeper",BIRD="GuaniaoVillageBird",CREATED="GuaniaoVillageBirdCreated";
    public static final String CARRY="GuaniaoVillageHarvest";
    private static final Map<SparrowEntity,CompanionGoal> ACTIVE=Collections.synchronizedMap(new WeakHashMap<>());
    private GuardianBirdBehavior(){}
    public static Villager owner(SparrowEntity bird){
        var tag=bird.getPersistentData();if(!tag.hasUUID(OWNER)||!(bird.level() instanceof ServerLevel server))return null;
        var entity=server.getEntity(tag.getUUID(OWNER));return entity instanceof Villager villager&&villager.isAlive()?villager:null;
    }
    public static boolean bonded(SparrowEntity bird){return bird.getPersistentData().hasUUID(OWNER)&&bird.isTame()
            &&bird.getPersistentData().getUUID(OWNER).equals(bird.getOwnerUUID())&&bird.isBirdCommandMode(BirdCommandMode.FREE);}
    public static void forget(SparrowEntity bird){ACTIVE.remove(bird);}
    public static boolean perched(SparrowEntity bird){if(GuardianCivilizationBirds.headPassenger(bird.getVehicle(),bird))return true;var goal=ACTIVE.get(bird);return goal!=null&&goal.mode==4&&goal.settled>0;}
    public static void pair(Villager keeper,SparrowEntity bird){
        if(bird.isTame())throw new IllegalArgumentException("A player-owned bird cannot become a village companion");
        bird.getPersistentData().putUUID(OWNER,keeper.getUUID());keeper.getPersistentData().putUUID(BIRD,bird.getUUID());
        keeper.getPersistentData().putBoolean(CREATED,true);bird.setOwnerUUID(keeper.getUUID());bird.setTame(true);bird.setOrderedToSit(false);
        bird.setBirdCommandMode(BirdCommandMode.FREE);bird.setPersistenceRequired();bird.restrictTo(keeper.blockPosition(),24);
    }
    public static boolean carrying(ItemStack stack){return !stack.isEmpty()&&stack.getTag()!=null&&stack.getTag().getBoolean(CARRY);}
    public static boolean produce(ItemStack stack){return stack.is(Items.WHEAT)||stack.is(Items.CARROT)||stack.is(Items.POTATO)||stack.is(Items.BEETROOT)||stack.is(GuaniaoItems.BLUEBERRY.get());}
    public static boolean looseHarvest(ItemEntity item){
        if(!item.isAlive()||item.hasPickUpDelay()||!produce(item.getItem()))return false;
        var saved=item.saveWithoutId(new CompoundTag());return !saved.hasUUID("Thrower")&&!saved.hasUUID("Owner");
    }
    public static int seedSlot(Villager keeper){
        var inventory=keeper.getInventory();for(int i=0;i<inventory.getContainerSize();i++)if(seed(inventory.getItem(i)))return i;return -1;
    }
    public static boolean seed(ItemStack stack){return stack.is(Items.WHEAT_SEEDS)||stack.is(Items.BEETROOT_SEEDS)||stack.is(Items.MELON_SEEDS)||stack.is(Items.PUMPKIN_SEEDS);}
    public static boolean feed(Villager keeper,SparrowEntity bird){
        int slot=seedSlot(keeper);if(slot<0||keeper.distanceToSqr(bird)>9||!bonded(bird))return false;
        ItemStack seed=keeper.getInventory().removeItem(slot,1);if(seed.isEmpty())return false;
        bird.heal(1);keeper.swing(InteractionHand.MAIN_HAND);keeper.getLookControl().setLookAt(bird,30,25);
        BirdLifeSignals.play(bird,BirdLifeSignals.Phase.PECK);
        ((ServerLevel)bird.level()).sendParticles(new ItemParticleOption(ParticleTypes.ITEM,seed),bird.getX(),bird.getEyeY(),bird.getZ(),3,.07,.04,.07,.01);
        return true;
    }
    public static boolean tend(ServerLevel level,SparrowEntity bird,BlockPos crop){
        if(!bonded(bird)||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||!level.hasChunkAt(crop)||bird.distanceToSqr(crop.getCenter())>6)return false;
        var state=level.getBlockState(crop);if(!(state.getBlock() instanceof CropBlock plant)||plant.isMaxAge(state))return false;
        level.setBlock(crop,plant.getStateForAge(plant.getAge(state)+1),3);level.sendParticles(ParticleTypes.HAPPY_VILLAGER,crop.getX()+.5,crop.getY()+.6,crop.getZ()+.5,2,.12,.05,.12,0);return true;
    }
    public static boolean take(SparrowEntity bird,ItemEntity item){
        if(!bonded(bird)||!bird.getMainHandItem().isEmpty()||!looseHarvest(item)||bird.distanceToSqr(item)>2.25)return false;
        ItemStack held=item.getItem().split(1);held.getOrCreateTag().putBoolean(CARRY,true);bird.setItemSlot(EquipmentSlot.MAINHAND,held);bird.setDropChance(EquipmentSlot.MAINHAND,1);
        if(item.getItem().isEmpty())item.discard();return true;
    }
    public static boolean deliver(SparrowEntity bird,Villager keeper){
        var held=bird.getMainHandItem();if(!bonded(bird)||!carrying(held)||bird.distanceToSqr(keeper)>6.25)return false;
        var real=held.copy();real.removeTagKey(CARRY);if(!keeper.getInventory().canAddItem(real))return false;
        var remaining=keeper.getInventory().addItem(real);if(!remaining.isEmpty())return false;
        bird.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);BirdLifeSignals.play(bird,BirdLifeSignals.Phase.HANDLE_FOOD);keeper.getLookControl().setLookAt(bird,30,25);return true;
    }
    /** Invoked after vanilla travel, in the existing single-writer controlled-flight branch. */
    public static boolean tickFlight(SparrowEntity bird){
        var goal=ACTIVE.get(bird);if(goal==null||goal.mode!=4||!goal.valid())return false;
        var keeper=goal.keeper;Vec3 perch=new Vec3(keeper.getX(),Math.max(keeper.getBoundingBox().maxY+.035,keeper.getY()+(keeper.isBaby()?1.025:2.04)),keeper.getZ());
        Vec3 velocity=BirdLandingApproach.movingPerchVelocity(bird,keeper);
        // Rise beside the keeper before crossing over their head. A ground-to-head
        // diagonal clips the villager's shoulder and makes vanilla entity pushing visible.
        if(bird.getY()>=perch.y+.35)goal.overhead=true;
        Vec3 move=goal.settled>0?perch.subtract(bird.position()).scale(.6).add(velocity)
                :!goal.overhead?BirdFlightMotion.advance(bird.getDeltaMovement(),new Vec3(0,.19,0),.075,16,bird.getYRot())
                :BirdLandingApproach.stepMoving(bird,perch,velocity,.26).movement();
        if(!BirdFlightMotion.clear(bird,move,2,.02))return false;
        if(goal.settled>0&&move.lengthSqr()>.12)return false;
        bird.setNoGravity(true);bird.setOnGround(false);bird.fallDistance=0;bird.setDeltaMovement(move);bird.hasImpulse=true;
        if(goal.settled==0){BirdFlightController.faceMovement(bird,move,bird.birdFlightProfile().maxPitchDegrees());if(bird.position().distanceToSqr(perch)<.045&&move.subtract(velocity).lengthSqr()<.02){goal.settled=1;BirdLandingApproach.clear(bird);}}
        else {BirdLifeSignals.play(bird,BirdLifeSignals.Phase.VILLAGER_PERCH);bird.setYRot(keeper.yBodyRot);bird.setYHeadRot(keeper.getYHeadRot());goal.settled++;}
        return true;
    }
    public static final class CompanionGoal extends Goal {
        private final SparrowEntity bird;private Villager keeper;private int mode,age,settled;private boolean overhead;private long next,nextFeed,nextHelp,nextPerch;private BlockPos crop;private ItemEntity harvest;private Vec3 stand;
        public CompanionGoal(SparrowEntity bird){this.bird=bird;nextFeed=bird.getPersistentData().getLong("GuardianNextFeed");nextHelp=bird.getPersistentData().getLong("GuardianNextHelp");nextPerch=bird.getPersistentData().getLong("GuardianNextPerch");setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        private long now(){return bird.level().getGameTime();}
        private boolean valid(){return bonded(bird)&&keeper!=null&&keeper.isAlive()&&!keeper.isSleeping()&&!keeper.isInWaterOrBubble()&&keeper.hurtTime==0&&!bird.isNoAi()&&!bird.isLeashed()&&!bird.isPassenger()&&!BirdNaturalBehavior.urgent(bird)&&bird.distanceToSqr(keeper)<32*32;}
        @Override public boolean canUse(){
            if(now()<next||!bonded(bird)||!bird.onGround()||bird.isBirdFlightActive()||bird.getBehaviorState()==EdDYON.guaniao.content.bird.sparrow.SparrowBehaviorState.ROOSTING||BirdLifeSignals.phase(bird)!=BirdLifeSignals.Phase.NONE)return false;next=now()+60+bird.getRandom().nextInt(81);keeper=owner(bird);if(!valid())return false;
            stand=null;crop=null;harvest=null;mode=0;
            if(carrying(bird.getMainHandItem()))mode=3;
            else if(now()>=nextFeed&&seedSlot(keeper)>=0&&bird.distanceToSqr(keeper)<36)mode=1;
            else if(bird.distanceToSqr(keeper)>8*8)mode=5;
            else if(now()>=nextHelp&&bird.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)){
                var drops=bird.level().getEntitiesOfClass(ItemEntity.class,bird.getBoundingBox().inflate(7,2,7),GuardianBirdBehavior::looseHarvest);drops.sort(Comparator.comparingDouble(bird::distanceToSqr));
                if(!drops.isEmpty()&&bird.getMainHandItem().isEmpty()){harvest=drops.get(0);stand=BirdNaturalBehavior.findStand(bird,harvest.position(),0,1.5);if(stand!=null)mode=2;}
                if(mode==0)for(int n=0;n<32;n++){
                    var p=bird.blockPosition().offset(bird.getRandom().nextInt(11)-5,bird.getRandom().nextInt(3)-1,bird.getRandom().nextInt(11)-5);if(!bird.level().hasChunkAt(p))continue;
                    var state=bird.level().getBlockState(p);if(state.getBlock() instanceof CropBlock plant&&!plant.isMaxAge(state)){
                        var at=BirdNaturalBehavior.findStand(bird,p.getCenter(),1,2);if(at!=null){crop=p;stand=at;mode=6;break;}
                    }
                }
            }
            if(mode==0&&now()>=nextPerch&&bird.distanceToSqr(keeper)>2.25&&bird.distanceToSqr(keeper)<6*6&&keeper.getDeltaMovement().horizontalDistance()<.025&&!BirdFlightLock.isFlightDisabled(bird))mode=4;
            if(mode==0)return false;
            if(stand!=null){var path=bird.getNavigation().createPath(BlockPos.containing(stand),0);if(path==null||!path.canReach())return false;}
            return true;
        }
        @Override public void start(){age=0;settled=0;overhead=false;ACTIVE.put(bird,this);if(mode==4&&!bird.startLifeFlight(keeper.position().add(0,keeper.getBbHeight()+.035,0)))mode=0;}
        @Override public boolean canContinueToUse(){return mode!=0&&valid()&&age<200&&(mode!=4||settled<80)&&!(mode==4&&keeper.getDeltaMovement().horizontalDistance()>.10);}
        @Override public void tick(){
            age++;bird.getLookControl().setLookAt(keeper,30,25);if(mode==4)return;
            Vec3 target=stand==null?keeper.position():stand;double distance=bird.position().distanceToSqr(target);
            if(distance>(stand==null?3.8:1.0)){if(age%12==1)bird.getNavigation().moveTo(target.x,target.y,target.z,.72);return;}
            bird.getNavigation().stop();
            if(mode==1){if(age<30){BirdLifeSignals.play(bird,BirdLifeSignals.Phase.PHOTO_LOOK);keeper.getLookControl().setLookAt(bird,30,25);}else{feed(keeper,bird);nextFeed=now()+3000+bird.getRandom().nextInt(1801);mode=0;}}
            else if(mode==2){BirdLifeSignals.play(bird,BirdLifeSignals.Phase.PECK);if(age>25){if(harvest!=null)take(bird,harvest);mode=carrying(bird.getMainHandItem())?3:0;stand=null;}}
            else if(mode==3){deliver(bird,keeper);nextHelp=now()+1200;mode=0;}
            else if(mode==6){BirdLifeSignals.play(bird,BirdLifeSignals.Phase.PECK);if(age>35){tend((ServerLevel)bird.level(),bird,crop);nextHelp=now()+1800+bird.getRandom().nextInt(1201);mode=0;}}
            else mode=0;
        }
        @Override public void stop(){
            ACTIVE.remove(bird);bird.getNavigation().stop();BirdLifeSignals.clear(bird);next=now()+120+bird.getRandom().nextInt(161);
            if(mode==4||settled>0){nextPerch=now()+1600+bird.getRandom().nextInt(1601);BirdLandingApproach.clear(bird);Vec3 landing=BirdNaturalBehavior.findStand(bird,bird.position(),2,6);bird.finishLifeFlight(landing);}
            bird.getPersistentData().putLong("GuardianNextFeed",nextFeed);bird.getPersistentData().putLong("GuardianNextHelp",nextHelp);bird.getPersistentData().putLong("GuardianNextPerch",nextPerch);
            mode=0;keeper=null;
        }
    }
}
