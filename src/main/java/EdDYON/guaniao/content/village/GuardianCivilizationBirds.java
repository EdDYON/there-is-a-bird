package EdDYON.guaniao.content.village;

import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.bird.*;
import EdDYON.guaniao.content.bird.command.*;
import EdDYON.guaniao.content.bird.ostrich.OstrichEntity;
import EdDYON.guaniao.content.bird.sparrow.SparrowEntity;
import EdDYON.guaniao.registry.GuaniaoItems;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

/** Village ownership supports all bird bodies, including the flightless species. */
public final class GuardianCivilizationBirds {
    private GuardianCivilizationBirds(){}
    public static boolean bird(Entity entity){var id=ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());return id!=null&&id.getNamespace().equals("guaniao")&&BirdSpecies.fromId(id.getPath())!=null;}
    public static boolean friendly(Entity source,Entity target){return source.getTags().contains("guaniao.village_bird")
            &&(target.getTags().contains("guaniao.village_bird")||target.getTags().contains("guaniao.guardian"));}
    public static Villager owner(Mob bird){
        var data=bird.getPersistentData();if(!(bird.level() instanceof ServerLevel server)||!data.hasUUID(GuardianBirdBehavior.OWNER))return null;
        var entity=server.getEntity(data.getUUID(GuardianBirdBehavior.OWNER));return entity instanceof Villager keeper&&keeper.isAlive()?keeper:null;
    }
    public static boolean bonded(Mob bird,Villager keeper){
        var tag=bird.getPersistentData();return keeper!=null&&tag.hasUUID(GuardianBirdBehavior.OWNER)&&tag.getUUID(GuardianBirdBehavior.OWNER).equals(keeper.getUUID())
                &&(!(bird instanceof TamableAnimal tame)||tame.isTame()&&keeper.getUUID().equals(tame.getOwnerUUID()));
    }
    public static void pair(Villager keeper,Mob bird){
        if(bird instanceof TamableAnimal tame){if(tame.isTame())throw new IllegalArgumentException("Cannot take a player-owned bird");tame.setOwnerUUID(keeper.getUUID());tame.setTame(true);tame.setOrderedToSit(false);}
        bird.getPersistentData().putUUID(GuardianBirdBehavior.OWNER,keeper.getUUID());keeper.getPersistentData().putUUID(GuardianBirdBehavior.BIRD,bird.getUUID());keeper.getPersistentData().putBoolean(GuardianBirdBehavior.CREATED,true);
        bird.addTag("guaniao.village_bird");bird.setPersistenceRequired();bird.restrictTo(keeper.blockPosition(),32);
        if(bird instanceof CommandableBird command)command.setBirdCommandMode(BirdCommandMode.FREE);
    }
    public static boolean small(Mob bird){return bird(bird)&&bird.getBbWidth()<=.85F&&bird.getBbHeight()<=1.1F&&!(bird instanceof OstrichEntity);}
    public static boolean headPassenger(Entity vehicle,Entity passenger){return vehicle instanceof Villager&&passenger instanceof Mob mob&&small(mob)&&passenger.getVehicle()==vehicle;}
    public static boolean headRoom(Villager keeper,Mob bird){
        if(keeper.isSleeping()||keeper.isPassenger())return false;
        var body=bird.getBoundingBox().move(keeper.getX()-bird.getX(),keeper.getBoundingBox().maxY+.09-bird.getY(),keeper.getZ()-bird.getZ()).inflate(.03);
        for(var box:java.util.List.of(body,body.move(keeper.getDeltaMovement().scale(6))))
            for(var collision:bird.level().getBlockCollisions(bird,box))if(!collision.isEmpty())return false;
        return true;
    }
    public static void leaveHead(Villager keeper,Mob bird){
        if(bird.getVehicle()!=keeper)return;
        var stand=BirdNaturalBehavior.findStand(bird,keeper.position(),1,4);bird.stopRiding();
        if(stand!=null){bird.moveTo(stand.x,stand.y,stand.z,bird.getYRot(),0);bird.setOnGround(true);bird.fallDistance=0;}
        bird.setDeltaMovement(Vec3.ZERO);BirdLifeSignals.clear(bird);bird.getPersistentData().putLong("GuardianNextPerch",bird.level().getGameTime()+600);
    }
    public static boolean ridingKeeper(Entity passenger,Mob bird){return passenger instanceof Villager keeper&&bonded(bird,keeper)&&keeper.getVehicle()!=bird;}
    public static int foodSlot(Villager keeper,Mob bird){
        var inv=keeper.getInventory();for(int i=0;i<inv.getContainerSize();i++){
            var stack=inv.getItem(i);if(stack.isEmpty())continue;
            if(bird instanceof net.minecraft.world.entity.animal.Animal animal?animal.isFood(stack)
                    :stack.is(GuaniaoItems.BLUEBERRY.get())||stack.is(GuaniaoItems.EARTHWORM.get())||stack.is(Items.WHEAT_SEEDS))return i;
        }return -1;
    }
    public static boolean feed(Villager keeper,Mob bird){
        if(!bonded(bird,keeper)||keeper.distanceToSqr(bird)>10)return false;int slot=foodSlot(keeper,bird);if(slot<0)return false;
        var food=keeper.getInventory().removeItem(slot,1);if(food.isEmpty())return false;bird.heal(1);keeper.swing(InteractionHand.MAIN_HAND);keeper.getLookControl().setLookAt(bird,30,25);BirdLifeSignals.play(bird,BirdLifeSignals.Phase.PECK);
        ((ServerLevel)bird.level()).sendParticles(new ItemParticleOption(ParticleTypes.ITEM,food),bird.getX(),bird.getEyeY(),bird.getZ(),3,.07,.04,.07,.01);
        keeper.getPersistentData().putInt("GuardianFeedActions",keeper.getPersistentData().getInt("GuardianFeedActions")+1);return true;
    }
    public static final class CompanionGoal extends Goal {
        private final Mob bird;private Villager keeper;private Vec3 target;private ItemEntity harvest;
        private long next,nextFeed,nextPerch,nextRide,nextHelp;private int mode,age;
        public CompanionGoal(Mob bird){this.bird=bird;next=bird.level().getGameTime()+Math.floorMod(bird.getUUID().hashCode(),80);
            var data=bird.getPersistentData();nextFeed=data.getLong("GuardianNextFeed");nextPerch=data.getLong("GuardianNextPerch");nextRide=data.getLong("GuardianNextRide");
            setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private long now(){return bird.level().getGameTime();}
        private boolean valid(){return !GuardianSocialScene.active(bird)&&!GuardianBirdLeading.busy(bird)&&bonded(bird,keeper)&&!bird.isNoAi()&&!bird.isLeashed()&&keeper.isAlive()&&!keeper.isBaby()&&!keeper.isSleeping()&&keeper.hurtTime==0
                &&!(bird.getControllingPassenger() instanceof net.minecraft.world.entity.player.Player)&&!BirdNaturalBehavior.urgent(bird);}
        @Override public boolean canUse(){
            if(now()<next)return false;next=now()+80+bird.getRandom().nextInt(81);keeper=owner(bird);if(!valid())return false;
            nextFeed=Math.max(nextFeed,bird.getPersistentData().getLong("GuardianNextFeed"));
            nextPerch=Math.max(nextPerch,bird.getPersistentData().getLong("GuardianNextPerch"));
            nextRide=Math.max(nextRide,bird.getPersistentData().getLong("GuardianNextRide"));
            age=0;mode=0;target=null;harvest=null;bird.restrictTo(keeper.blockPosition(),32);
            if(bird.isPassenger()){if(bird.getVehicle()!=keeper)return false;mode=3;return true;}
            if(keeper.getVehicle()==bird){mode=5;return true;}
            if(bird instanceof SparrowEntity && GuardianBirdBehavior.carrying(bird.getMainHandItem()))mode=6;
            else if(bird.distanceToSqr(keeper)>64)mode=1;
            else if(now()>=nextFeed&&foodSlot(keeper,bird)>=0&&bird.distanceToSqr(keeper)<36)mode=2;
            else if(bird instanceof OstrichEntity&&!keeper.isBaby()&&now()>=nextRide&&bird.distanceToSqr(keeper)<16&&!keeper.isPassenger()&&!bird.isVehicle())mode=5;
            else if(small(bird)&&bird.onGround()&&now()>=nextPerch&&bird.distanceToSqr(keeper)<25&&keeper.getDeltaMovement().horizontalDistance()<.06&&!keeper.isPassenger()&&!keeper.isVehicle())mode=3;
            else if(bird instanceof SparrowEntity&&now()>=nextHelp&&bird.getMainHandItem().isEmpty()){
                var items=bird.level().getEntitiesOfClass(ItemEntity.class,bird.getBoundingBox().inflate(6,2,6),GuardianBirdBehavior::looseHarvest);
                if(!items.isEmpty()){items.sort(Comparator.comparingDouble(bird::distanceToSqr));harvest=items.get(0);target=harvest.position();mode=7;}
            }
            if(mode==0){target=BirdNaturalBehavior.findStand(bird,keeper.position(),3,12);if(target!=null)mode=4;}
            return mode!=0;
        }
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void start(){age=0;}
        @Override public boolean canContinueToUse(){return mode!=0&&valid()&&age<(mode==5?360:220)
                &&(mode!=3||!bird.isPassenger()||bird.getVehicle()==keeper)&&(mode!=5||!keeper.isPassenger()||keeper.getVehicle()==bird);}
        @Override public void tick(){
            age++;if(age%40==0)bird.restrictTo(keeper.blockPosition(),32);
            if(mode==3&&bird.getVehicle()==keeper){BirdLifeSignals.play(bird,BirdLifeSignals.Phase.VILLAGER_PERCH);if(age>140||keeper.getDeltaMovement().horizontalDistance()>.15)mode=0;return;}
            if(mode==5&&keeper.getVehicle()==bird){
                if(age%70==1||target==null){target=BirdNaturalBehavior.findStand(bird,bird.position(),7,16);if(target!=null)bird.getNavigation().moveTo(target.x,target.y,target.z,.58);}
                if(age>300)mode=0;return;
            }
            Vec3 destination=target!=null?target:keeper.position();double distance=bird.position().distanceToSqr(destination);
            if(distance>(mode==4||mode==7?1.5:6.25)){
                if(age%20==1)bird.getNavigation().moveTo(destination.x,destination.y,destination.z,.68);return;
            }
            bird.getNavigation().stop();bird.getLookControl().setLookAt(keeper,30,25);
            if(mode==1){mode=0;return;}
            if(mode==2){keeper.getLookControl().setLookAt(bird,30,25);if(age>=20){feed(keeper,bird);nextFeed=now()+2400+bird.getRandom().nextInt(1601);mode=0;}}
            else if(mode==3){keeper.getLookControl().setLookAt(bird,30,25);if(age==12)keeper.swing(InteractionHand.MAIN_HAND);
                if(age>=24&&bird.distanceToSqr(keeper)<9){if(headRoom(keeper,bird)&&bird.startRiding(keeper,true)){keeper.getPersistentData().putInt("GuardianPerchActions",keeper.getPersistentData().getInt("GuardianPerchActions")+1);nextPerch=now()+1800+bird.getRandom().nextInt(1801);}else{mode=0;nextPerch=Math.max(nextPerch,now()+600);}}}
            else if(mode==5){if(age>=20&&keeper.startRiding(bird)){nextRide=now()+4800+bird.getRandom().nextInt(2401);target=null;keeper.getPersistentData().putInt("GuardianRideActions",keeper.getPersistentData().getInt("GuardianRideActions")+1);}else if(age>35)mode=0;}
            else if(mode==6){GuardianBirdBehavior.deliver((SparrowEntity)bird,keeper);mode=0;nextHelp=now()+500;}
            else if(mode==7){BirdLifeSignals.play(bird,BirdLifeSignals.Phase.PECK);if(age>24){if(harvest!=null)GuardianBirdBehavior.take((SparrowEntity)bird,harvest);mode=0;nextHelp=now()+300;}}
            else {if(age%70==0)BirdLifeSignals.play(bird,BirdLifeSignals.Phase.PREEN);if(age>100)mode=0;}
        }
        @Override public void stop(){
            if(keeper!=null&&bird.getVehicle()==keeper){leaveHead(keeper,bird);nextPerch=Math.max(nextPerch,now()+1800);}
            if(keeper!=null&&keeper.getVehicle()==bird){keeper.stopRiding();nextRide=Math.max(nextRide,now()+4800);}
            bird.getNavigation().stop();BirdLifeSignals.clear(bird);next=now()+100+bird.getRandom().nextInt(121);mode=0;target=null;harvest=null;
            var data=bird.getPersistentData();data.putLong("GuardianNextFeed",nextFeed);data.putLong("GuardianNextPerch",nextPerch);data.putLong("GuardianNextRide",nextRide);
        }
    }
    public static final class HabitatReturnGoal extends Goal {
        private final Mob bird;private final BlockPos home;
        public HabitatReturnGoal(Mob bird,BlockPos home){this.bird=bird;this.home=home;setFlags(EnumSet.of(Flag.MOVE));}
        @Override public boolean canUse(){return !bird.isNoAi()&&!bird.isLeashed()&&!bird.isPassenger()&&!BirdNaturalBehavior.urgent(bird)&&bird.distanceToSqr(home.getCenter())>28*28;}
        @Override public boolean canContinueToUse(){return !bird.isNoAi()&&!bird.isLeashed()&&!bird.isPassenger()&&!BirdNaturalBehavior.urgent(bird)&&!bird.getNavigation().isDone()&&bird.distanceToSqr(home.getCenter())>16*16;}
        @Override public void start(){var target=BirdNaturalBehavior.findStand(bird,home.getCenter(),1,5);if(target!=null)bird.getNavigation().moveTo(target.x,target.y,target.z,.65);}
        @Override public void stop(){bird.getNavigation().stop();}
    }
}
