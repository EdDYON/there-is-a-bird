package EdDYON.guaniao.event;

import EdDYON.guaniao.content.bird.budgerigar.BudgerigarEntity;
import EdDYON.guaniao.content.bird.columbid.PigeonEntity;
import EdDYON.guaniao.content.bird.columbid.SpottedDoveEntity;
import EdDYON.guaniao.content.bird.crow.CrowEntity;
import EdDYON.guaniao.content.bird.nightheron.NightHeronEntity;
import EdDYON.guaniao.content.bird.seagull.SeagullEntity;
import EdDYON.guaniao.content.bird.kiwi.KiwiEntity;
import EdDYON.guaniao.content.bird.myna.MynaEntity;
import EdDYON.guaniao.content.bird.woodcock.WoodcockEntity;
import EdDYON.guaniao.content.bird.kestrel.KestrelEntity;
import EdDYON.guaniao.content.bird.cassowary.CassowaryEntity;
import EdDYON.guaniao.content.bird.ostrich.OstrichEntity;
import EdDYON.guaniao.content.bird.javasparrow.JavaSparrowEntity;
import EdDYON.guaniao.content.bird.redstart.RedstartEntity;
import EdDYON.guaniao.content.bird.sparrow.SparrowEntity;
import EdDYON.guaniao.content.bird.longtailedtit.LongTailedTitEntity;
import EdDYON.guaniao.content.bird.cockatiel.CockatielEntity;
import EdDYON.guaniao.content.bird.macaw.MacawEntity;
import EdDYON.guaniao.content.bird.umbrellacockatoo.UmbrellaCockatooEntity;
import EdDYON.guaniao.content.bird.cockatoo.CockatooEntity;
import EdDYON.guaniao.content.bird.hummingbird.HummingbirdEntity;
import EdDYON.guaniao.content.bird.kingfisher.KingfisherEntity;
import EdDYON.guaniao.content.dropping.BirdDroppingUtil;
import EdDYON.guaniao.registry.GuaniaoEntityTypes;
import EdDYON.guaniao.registry.GuaniaoItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod.EventBusSubscriber(modid="guaniao", bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GuaniaoModEvents {
    private GuaniaoModEvents() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(BirdDroppingUtil::registerCompostables);
    }

    @SubscribeEvent
    public static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put((EntityType)GuaniaoEntityTypes.NIGHT_HERON.get(), NightHeronEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.SPARROW.get(), SparrowEntity.createAttributes().build());
        event.put(GuaniaoEntityTypes.JAVA_SPARROW.get(), JavaSparrowEntity.createAttributes().build());
        event.put(GuaniaoEntityTypes.PLUMBEOUS_WATER_REDSTART.get(), RedstartEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.LONG_TAILED_TIT.get(), SparrowEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.COCKATIEL.get(), CockatielEntity.createCockatielAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.MACAW.get(), MacawEntity.createMacawAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.BUDGERIGAR.get(), BudgerigarEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.SPOTTED_DOVE.get(), SpottedDoveEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.PIGEON.get(), PigeonEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.CROW.get(), CrowEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.SEAGULL.get(), SeagullEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.KIWI.get(), KiwiEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.MYNA.get(), MynaEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.WOODCOCK.get(), WoodcockEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.KESTREL.get(), KestrelEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.CASSOWARY.get(), CassowaryEntity.createAttributes().build());
        event.put(GuaniaoEntityTypes.OSTRICH.get(), OstrichEntity.createAttributes().build());
        event.put((EntityType)GuaniaoEntityTypes.UMBRELLA_COCKATOO.get(), UmbrellaCockatooEntity.createUmbrellaCockatooAttributes().build());
        event.put(GuaniaoEntityTypes.HUMMINGBIRD.get(), HummingbirdEntity.createAttributes().build());
        event.put(GuaniaoEntityTypes.COCKATOO.get(), CockatooEntity.createCockatooAttributes().build());
        event.put(GuaniaoEntityTypes.KINGFISHER.get(), KingfisherEntity.createAttributes().build());
    }

    @SubscribeEvent
    public static void onRegisterSpawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register((EntityType)GuaniaoEntityTypes.NIGHT_HERON.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(NightHeronEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register((EntityType)GuaniaoEntityTypes.SPARROW.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(SparrowEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.JAVA_SPARROW.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(JavaSparrowEntity::canJavaSparrowSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.PLUMBEOUS_WATER_REDSTART.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(RedstartEntity::canRedstartSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.LONG_TAILED_TIT.get(), BirdSpawnPlacements.ON_GROUND_OR_LEAVES, Heightmap.Types.MOTION_BLOCKING, withoutChunkGeneration(LongTailedTitEntity::canLongTailedTitSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.COCKATIEL.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(CockatielEntity::canCockatielSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.MACAW.get(), BirdSpawnPlacements.ON_GROUND_OR_LEAVES, Heightmap.Types.MOTION_BLOCKING, withoutChunkGeneration(MacawEntity::canMacawSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register((EntityType)GuaniaoEntityTypes.BUDGERIGAR.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(BudgerigarEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register((EntityType)GuaniaoEntityTypes.SPOTTED_DOVE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(SpottedDoveEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register((EntityType)GuaniaoEntityTypes.PIGEON.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(PigeonEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register((EntityType)GuaniaoEntityTypes.CROW.get(), BirdSpawnPlacements.ON_GROUND_OR_LEAVES, Heightmap.Types.MOTION_BLOCKING, withoutChunkGeneration(CrowEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register((EntityType)GuaniaoEntityTypes.SEAGULL.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(SeagullEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register((EntityType)GuaniaoEntityTypes.KIWI.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(KiwiEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.MYNA.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(MynaEntity::canMynaSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.WOODCOCK.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(WoodcockEntity::canWoodcockSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.KESTREL.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING, withoutChunkGeneration(KestrelEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.CASSOWARY.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(CassowaryEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.OSTRICH.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(OstrichEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.UMBRELLA_COCKATOO.get(), BirdSpawnPlacements.ON_GROUND_OR_LEAVES, Heightmap.Types.MOTION_BLOCKING, withoutChunkGeneration(UmbrellaCockatooEntity::canUmbrellaCockatooSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.COCKATOO.get(), BirdSpawnPlacements.ON_GROUND_OR_LEAVES, Heightmap.Types.MOTION_BLOCKING, withoutChunkGeneration(CockatooEntity::canCockatooSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.HUMMINGBIRD.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, withoutChunkGeneration(HummingbirdEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(GuaniaoEntityTypes.KINGFISHER.get(), BirdSpawnPlacements.ON_GROUND_OR_LEAVES, Heightmap.Types.MOTION_BLOCKING, withoutChunkGeneration(KingfisherEntity::canSpawn), SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static <T extends Entity> SpawnPlacements.SpawnPredicate<T> withoutChunkGeneration(
            SpawnPlacements.SpawnPredicate<T> predicate) {
        // Forge evaluates this predicate before firing SpawnPlacementCheck.
        return (type, level, spawnType, pos, random) -> spawnType != MobSpawnType.CHUNK_GENERATION
                && predicate.test(type, level, spawnType, pos, random);
    }

    @SubscribeEvent
    public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept((ItemLike)GuaniaoItems.EARTHWORM.get());
        }
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept((ItemLike)GuaniaoItems.NIGHT_HERON_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.SPARROW_SPAWN_EGG.get());
            event.accept(GuaniaoItems.JAVA_SPARROW_SPAWN_EGG.get());
            event.accept(GuaniaoItems.PLUMBEOUS_WATER_REDSTART_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.LONG_TAILED_TIT_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.COCKATIEL_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.MACAW_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.BUDGERIGAR_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.SPOTTED_DOVE_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.PIGEON_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.CROW_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.SEAGULL_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.KIWI_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.MYNA_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.WOODCOCK_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.KESTREL_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.CASSOWARY_SPAWN_EGG.get());
            event.accept(GuaniaoItems.OSTRICH_SPAWN_EGG.get());
            event.accept((ItemLike)GuaniaoItems.UMBRELLA_COCKATOO_SPAWN_EGG.get());
            event.accept(GuaniaoItems.HUMMINGBIRD_SPAWN_EGG.get());
            event.accept(GuaniaoItems.COCKATOO_SPAWN_EGG.get());
            event.accept(GuaniaoItems.KINGFISHER_SPAWN_EGG.get());
        }
    }
}
