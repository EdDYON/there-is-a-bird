package EdDYON.guaniao.registry;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.world.AvianRuinStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class GuaniaoStructureTypes {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,GuaniaoMod.MOD_ID);
    public static final RegistryObject<StructureType<AvianRuinStructure>> AVIAN_RUIN=STRUCTURE_TYPES.register("avian_ruin",()->()->AvianRuinStructure.CODEC);
    public static final RegistryObject<StructureType<EdDYON.guaniao.world.GuardianVillageStructure>> GUARDIAN_VILLAGE=STRUCTURE_TYPES.register("guardian_village",()->()->EdDYON.guaniao.world.GuardianVillageStructure.CODEC);
    public static final DeferredRegister<net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType<?>> STRUCTURE_PLACEMENTS=DeferredRegister.create(Registries.STRUCTURE_PLACEMENT,GuaniaoMod.MOD_ID);
    public static final RegistryObject<net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType<EdDYON.guaniao.world.AvianVillagePlacement>> BASIN_VILLAGE=STRUCTURE_PLACEMENTS.register("basin_village",()->()->EdDYON.guaniao.world.AvianVillagePlacement.CODEC);
    private GuaniaoStructureTypes(){}
}
