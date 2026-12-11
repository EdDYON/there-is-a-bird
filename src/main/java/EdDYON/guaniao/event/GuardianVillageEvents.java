package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.village.GuardianBirdBehavior;
import EdDYON.guaniao.content.village.GuardianCivilizationBirds;
import EdDYON.guaniao.content.village.GuardianSocialScene;
import EdDYON.guaniao.content.village.GuardianBirdLeading;
import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.config.BirdConfigManager;
import EdDYON.guaniao.content.bird.sparrow.SparrowEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID)
public final class GuardianVillageEvents {
    private GuardianVillageEvents(){}
    @SubscribeEvent public static void headSafety(LivingEvent.LivingTickEvent event){
        if(event.getEntity() instanceof Mob bird&&!bird.level().isClientSide&&bird.getVehicle() instanceof Villager keeper
                &&!GuardianSocialScene.active(bird)&&GuardianCivilizationBirds.headPassenger(keeper,bird)&&!GuardianCivilizationBirds.headRoom(keeper,bird))GuardianCivilizationBirds.leaveHead(keeper,bird);
    }
    @SubscribeEvent public static void join(EntityJoinLevelEvent event){
        if(event.getLevel().isClientSide||!(event.getEntity() instanceof Mob bird)||!GuardianCivilizationBirds.bird(bird))return;
        if(bird.goalSelector.getAvailableGoals().stream().noneMatch(goal->goal.getGoal() instanceof GuardianCivilizationBirds.CompanionGoal))
            bird.goalSelector.addGoal(4,new GuardianCivilizationBirds.CompanionGoal(bird));
        if(GuardianSocialScene.supported(bird)&&bird.goalSelector.getAvailableGoals().stream().noneMatch(goal->goal.getGoal() instanceof GuardianSocialScene.SocialGoal))
            bird.goalSelector.addGoal(3,new GuardianSocialScene.SocialGoal(bird));
        if(GuardianSocialScene.large(bird)&&bird.goalSelector.getAvailableGoals().stream().noneMatch(goal->goal.getGoal() instanceof GuardianBirdLeading.FollowGoal))
            bird.goalSelector.addGoal(2,new GuardianBirdLeading.FollowGoal(bird));
        var data=bird.getPersistentData();
        if(data.getBoolean("GuaniaoVillageHabitat")){
            if(!data.contains("GuardianHabitatHome"))data.putLong("GuardianHabitatHome",bird.blockPosition().asLong());
            BlockPos home=BlockPos.of(data.getLong("GuardianHabitatHome"));bird.restrictTo(home,32);
            if(bird.goalSelector.getAvailableGoals().stream().noneMatch(goal->goal.getGoal() instanceof GuardianCivilizationBirds.HabitatReturnGoal))
                bird.goalSelector.addGoal(4,new GuardianCivilizationBirds.HabitatReturnGoal(bird,home));
        }
    }
    @SubscribeEvent public static void resident(LivingEvent.LivingTickEvent event){
        if(!(event.getEntity() instanceof Villager villager)||!(villager.level() instanceof ServerLevel server)||villager.tickCount%40!=0||!villager.getTags().contains("guaniao.guardian"))return;
        if(villager.tickCount%200==0&&!villager.isBaby()&&!villager.getBrain().hasMemoryValue(MemoryModuleType.JOB_SITE)){
            var profession=villager.getVillagerData().getProfession();
            server.getPoiManager().take(profession.heldJobSite(),(type,pos)->true,villager.blockPosition(),48)
                    .ifPresent(pos->villager.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(server.dimension(),pos)));
        }
        if(villager.getPersistentData().getBoolean(GuardianBirdBehavior.CREATED))return;
        BirdSpecies kind=villager.getTags().stream().filter(tag->tag.startsWith("guaniao.companion_"))
                .map(tag->BirdSpecies.fromId(tag.substring("guaniao.companion_".length()))).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        if(kind==null||!BirdConfigManager.isEnabled(kind)||kind.entityType()==null||!(kind.entityType().create(server) instanceof Mob bird))return;
        var stand=EdDYON.guaniao.content.bird.BirdNaturalBehavior.findStand(bird,villager.position(),1,GuardianCivilizationBirds.small(bird)?4:9);
        // The temporary entity has not been added; postpone if this household has no safe place yet.
        if(stand==null)return;
        bird.moveTo(stand.x,stand.y,stand.z,villager.getYRot(),0);GuardianCivilizationBirds.pair(villager,bird);
        if(!server.addFreshEntity(bird)){villager.getPersistentData().remove(GuardianBirdBehavior.CREATED);villager.getPersistentData().remove(GuardianBirdBehavior.BIRD);}
    }
    @SubscribeEvent public static void leave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event){if(!event.getLevel().isClientSide&&event.getEntity() instanceof SparrowEntity bird)GuardianBirdBehavior.forget(bird);}
    @SubscribeEvent public static void friendly(LivingChangeTargetEvent event){
        if(event.getEntity().getTags().contains("guaniao.village_bird")&&event.getNewTarget()!=null
                &&(event.getNewTarget().getTags().contains("guaniao.village_bird")||event.getNewTarget().getTags().contains("guaniao.guardian")))event.setNewTarget(null);
    }
    @SubscribeEvent public static void friendlyDamage(LivingAttackEvent event){
        var source=event.getSource().getEntity();if(source!=null&&GuardianCivilizationBirds.friendly(source,event.getEntity()))event.setCanceled(true);
    }
    @SubscribeEvent public static void child(net.minecraftforge.event.entity.living.BabyEntitySpawnEvent event){
        if(!(event.getChild() instanceof Villager child)||!event.getParentA().getTags().contains("guaniao.guardian"))return;
        child.addTag("guaniao.guardian");child.addTag("guaniao.civilization");
        if(child.getRandom().nextInt(3)!=0)child.addTag("guaniao.companion_"+BirdSpecies.values()[child.getRandom().nextInt(BirdSpecies.values().length)].id());
        if(child.getRandom().nextInt(4)==0)child.addTag("guaniao.gardener");
    }
    @SubscribeEvent public static void keeperDeath(LivingDeathEvent event){
        if(!(event.getEntity() instanceof Villager villager)||!(villager.level() instanceof ServerLevel server)||!villager.getPersistentData().hasUUID(GuardianBirdBehavior.BIRD))return;
        if(server.getEntity(villager.getPersistentData().getUUID(GuardianBirdBehavior.BIRD)) instanceof Mob bird&&GuardianCivilizationBirds.bonded(bird,villager)){
            bird.getPersistentData().remove(GuardianBirdBehavior.OWNER);bird.clearRestriction();
            if(bird instanceof TamableAnimal tame){tame.setOwnerUUID(null);tame.setTame(false);}
        }
    }
}
