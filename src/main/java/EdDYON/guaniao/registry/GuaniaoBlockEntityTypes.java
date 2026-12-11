package EdDYON.guaniao.registry;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.bath.BirdBathBlockEntity;
import EdDYON.guaniao.content.cage.BirdCageBlockEntity;
import EdDYON.guaniao.content.nest.CrowNestBlockEntity;
import EdDYON.guaniao.content.food.BaggedFriesBlockEntity;
import EdDYON.guaniao.content.camera.frame.FrameWorkbenchBlockEntity;
import EdDYON.guaniao.content.figurine.BirdFigurineBlockEntity;
import EdDYON.guaniao.content.figurine.AvianAltarBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class GuaniaoBlockEntityTypes {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, GuaniaoMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<EdDYON.guaniao.content.figurine.AvianSculptureBlockEntity>> NIGHT_HERON_SCULPTURE=
            BLOCK_ENTITY_TYPES.register("night_heron_sculpture",()->BlockEntityType.Builder.of(
                    EdDYON.guaniao.content.figurine.AvianSculptureBlockEntity::new,GuaniaoBlocks.NIGHT_HERON_SCULPTURE.get(),GuaniaoBlocks.BIRD_SCULPTURE.get()).build(null));
    public static final RegistryObject<BlockEntityType<EdDYON.guaniao.content.figurine.AvianHarmonyBlockEntity>> AVIAN_HARMONY=
            BLOCK_ENTITY_TYPES.register("avian_harmony",()->BlockEntityType.Builder.of(EdDYON.guaniao.content.figurine.AvianHarmonyBlockEntity::new,GuaniaoBlocks.AVIAN_HARMONY.get()).build(null));
    public static final RegistryObject<BlockEntityType<AvianAltarBlockEntity>> AVIAN_ALTAR =
            BLOCK_ENTITY_TYPES.register("avian_altar", () -> BlockEntityType.Builder.of(
                    AvianAltarBlockEntity::new, GuaniaoBlocks.AVIAN_ALTAR.get()).build(null));
    public static final RegistryObject<BlockEntityType<BirdFigurineBlockEntity>> BIRD_FIGURINE =
            BLOCK_ENTITY_TYPES.register("bird_figurine", () -> BlockEntityType.Builder.of(
                    BirdFigurineBlockEntity::new, GuaniaoBlocks.BIRD_FIGURINE.get()).build(null));

    public static final RegistryObject<BlockEntityType<BirdCageBlockEntity>> BIRD_CAGE = BLOCK_ENTITY_TYPES.register("bird_cage", () ->
            BlockEntityType.Builder.of(BirdCageBlockEntity::new,
                    GuaniaoBlocks.SMALL_BIRD_CAGE.get(),
                    GuaniaoBlocks.MEDIUM_BIRD_CAGE.get(),
                    GuaniaoBlocks.LARGE_BIRD_CAGE.get()).build(null));

    public static final RegistryObject<BlockEntityType<BirdBathBlockEntity>> BIRD_BATH = BLOCK_ENTITY_TYPES.register("bird_bath", () ->
            BlockEntityType.Builder.of(BirdBathBlockEntity::new,
                    GuaniaoBlocks.WOODEN_BIRD_BATH.get(),
                    GuaniaoBlocks.STONE_BIRD_BATH.get(),
                    GuaniaoBlocks.BIRD_BATH.get(),
                    GuaniaoBlocks.WOODEN_BIRD_BATH_2.get(),
                    GuaniaoBlocks.STONE_BIRD_BATH_2.get(),
                    GuaniaoBlocks.BIRD_BATH_2.get()).build(null));

    public static final RegistryObject<BlockEntityType<CrowNestBlockEntity>> CROW_NEST = BLOCK_ENTITY_TYPES.register("crow_nest", () ->
            BlockEntityType.Builder.of(CrowNestBlockEntity::new, GuaniaoBlocks.CROW_NEST.get()).build(null));

    public static final RegistryObject<BlockEntityType<BaggedFriesBlockEntity>> BAGGED_FRIES = BLOCK_ENTITY_TYPES.register("bagged_fries", () ->
            BlockEntityType.Builder.of(BaggedFriesBlockEntity::new, GuaniaoBlocks.BAGGED_FRIES.get()).build(null));

    public static final RegistryObject<BlockEntityType<FrameWorkbenchBlockEntity>> FRAME_WORKBENCH = BLOCK_ENTITY_TYPES.register("frame_workbench", () ->
            BlockEntityType.Builder.of(FrameWorkbenchBlockEntity::new, GuaniaoBlocks.FRAME_WORKBENCH.get()).build(null));

    private GuaniaoBlockEntityTypes() {
    }
}
