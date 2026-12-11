package EdDYON.guaniao.world;

import EdDYON.guaniao.GuaniaoMod;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.*;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Bounded upgrades for generated settlements; opened chests and player-edited blocks are retained. */
@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID)
public final class AvianSettlementMaintenance {
    public static final ResourceLocation LOOT=new ResourceLocation(GuaniaoMod.MOD_ID,"chests/guardian_village");
    private static final Map<ServerLevel,LinkedHashSet<ChunkPos>> PENDING=new WeakHashMap<>();
    private static Map<String,List<Edit>> patches;
    private record Edit(BlockPos pos,BlockState before,BlockState after){}
    private AvianSettlementMaintenance(){}

    @SubscribeEvent public static void loaded(ChunkEvent.Load event){
        if(event.getLevel() instanceof ServerLevel level&&event.getChunk() instanceof LevelChunk chunk)
            level.getServer().execute(()->{var queue=PENDING.computeIfAbsent(level,l->new LinkedHashSet<>());if(queue.size()<1024)queue.add(chunk.getPos());});
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||PENDING.isEmpty())return;
        for(var entry:new ArrayList<>(PENDING.entrySet()))for(int n=0;n<2&&!entry.getValue().isEmpty();n++){
            var iterator=entry.getValue().iterator();var pos=iterator.next();iterator.remove();
            var chunk=entry.getKey().getChunkSource().getChunkNow(pos.x,pos.z);if(chunk!=null)upgradeChunk(entry.getKey(),chunk);
        }
        PENDING.entrySet().removeIf(entry->entry.getValue().isEmpty());
    }
    @SubscribeEvent public static void unloaded(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)PENDING.remove(level);}
    private static boolean explanation(SignText text){
        for(int line=0;line<4;line++)if(text.getMessage(line,false).getContents() instanceof TranslatableContents t
                &&t.getKey().startsWith("sign.guaniao.village."))return true;
        return false;
    }
    public static void upgradeChunk(ServerLevel level,LevelChunk chunk){
        var starts=level.structureManager().startsForStructure(chunk.getPos(),structure->{
            var id=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(structure);
            return id!=null&&id.getNamespace().equals(GuaniaoMod.MOD_ID)&&id.getPath().startsWith("avian_");
        });
        for(var pos:new ArrayList<>(chunk.getBlockEntitiesPos())){
            var entity=chunk.getBlockEntity(pos);
            if(entity instanceof SignBlockEntity sign&&(explanation(sign.getFrontText())||explanation(sign.getBackText())))level.removeBlock(pos,false);
            else if(entity instanceof ChestBlockEntity chest){
                var tag=chest.saveWithoutMetadata();String table=tag.getString("LootTable");
                if(table.startsWith("guaniao:chests/avian_")&&!tag.getString("Lock").equals("遗羽封印"))AvianCachePlacement.settle(level,pos);
                if(!table.startsWith("minecraft:chests/village/"))continue;
                boolean village=starts.stream().anyMatch(start->{var id=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(start.getStructure());return id!=null&&id.getPath().equals("avian_village")&&start.getBoundingBox().isInside(pos);});
                if(village){chest.setLootTable(LOOT,tag.getLong("LootTableSeed"));chest.setChanged();}
            }
        }
        var middle=new BlockPos(chunk.getPos().getMiddleBlockX(),128,chunk.getPos().getMiddleBlockZ());
        if(!starts.isEmpty()||level.getBiome(middle).is(AvianForestClimate.BIOME))AvianFenceConnections.repairChunk(level,chunk);
        if(starts.isEmpty()){replaceLegacyRunes(level,chunk);return;}
        var markers=level.getDataStorage().computeIfAbsent(Markers::load,Markers::new,"guaniao_settlement_upgrade_20261204");
        for(var start:starts)for(var part:start.getPieces())if(part instanceof PoolElementStructurePiece piece){
            AvianCachePlacement.settleAuthoredCaches(level,chunk,piece);
            String name=piece.getElement().toString();
            if(name.contains("guaniao:avian/sanctuary]")){
                String key="spring-v2@"+piece.getPosition().asLong()+":"+piece.getRotation()+":"+chunk.getPos().toLong();
                if(!markers.finished.contains(key)){AvianSpringLayout.upgradeChunk(level,chunk,piece);markers.finished.add(key);markers.setDirty();}
            }
            for(var patch:patches().entrySet()){
                if(!name.contains("guaniao:"+patch.getKey()+"]"))continue;
                String key=patch.getKey()+"@"+piece.getPosition().asLong()+":"+piece.getRotation()+":"+chunk.getPos().toLong();
                if(markers.finished.contains(key))continue;
                for(var edit:patch.getValue()){
                    var at=StructureTemplate.transform(edit.pos,Mirror.NONE,piece.getRotation(),BlockPos.ZERO).offset(piece.getPosition());
                    if((at.getX()>>4)!=chunk.getPos().x||(at.getZ()>>4)!=chunk.getPos().z)continue;
                    if(level.getBlockState(at).equals(edit.before.rotate(piece.getRotation())))
                        level.setBlock(at,edit.after.rotate(piece.getRotation()),3);
                }
                markers.finished.add(key);markers.setDirty();
            }
        }
        replaceLegacyRunes(level,chunk);
    }
    private static void replaceLegacyRunes(ServerLevel level,LevelChunk chunk){
        var rune=EdDYON.guaniao.registry.GuaniaoBlocks.AVIAN_WING_RUNE.get();
        var sections=chunk.getSections();
        for(int section=0;section<sections.length;section++){
            if(!sections[section].maybeHas(state->state.is(rune)))continue;
            int bottom=level.getSectionYFromSectionIndex(section)<<4;
            for(int x=0;x<16;x++)for(int y=0;y<16;y++)for(int z=0;z<16;z++)
                if(sections[section].getBlockState(x,y,z).is(rune))level.setBlock(new BlockPos(chunk.getPos().getMinBlockX()+x,bottom+y,chunk.getPos().getMinBlockZ()+z),Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),3);
        }
    }
    private static Map<String,List<Edit>> patches(){
        if(patches!=null)return patches;
        try(var input=GuaniaoMod.class.getResourceAsStream("/data/guaniao/village/settlement_upgrade.json")){
            if(input==null)throw new IllegalStateException("Missing settlement upgrade data");
            var json=JsonParser.parseReader(new InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonObject();var result=new LinkedHashMap<String,List<Edit>>();
            for(var entry:json.entrySet()){var edits=new ArrayList<Edit>();for(var value:entry.getValue().getAsJsonArray()){
                var item=value.getAsJsonObject();var p=item.getAsJsonArray("pos");edits.add(new Edit(new BlockPos(p.get(0).getAsInt(),p.get(1).getAsInt(),p.get(2).getAsInt()),state(item.getAsJsonObject("before")),state(item.getAsJsonObject("after"))));
            }result.put(entry.getKey(),List.copyOf(edits));}return patches=Map.copyOf(result);
        }catch(IOException error){throw new IllegalStateException("Cannot load settlement upgrade data",error);}
    }
    static BlockState state(JsonObject data){
        var state=BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(data.get("Name").getAsString())).orElseThrow().defaultBlockState();
        if(data.has("Properties"))for(var property:data.getAsJsonObject("Properties").entrySet())
            state=property(state,state.getBlock().getStateDefinition().getProperty(property.getKey()),property.getValue().getAsString());
        return state;
    }
    private static <T extends Comparable<T>> BlockState property(BlockState state,Property<T> property,String value){
        if(property==null)throw new IllegalArgumentException("Unknown settlement block property");
        return state.setValue(property,property.getValue(value).orElseThrow());
    }
    private static final class Markers extends SavedData {
        final Set<String> finished=new HashSet<>();
        static Markers load(CompoundTag tag){var markers=new Markers();for(var value:tag.getList("Chunks",Tag.TAG_STRING))markers.finished.add(value.getAsString());return markers;}
        @Override public CompoundTag save(CompoundTag tag){var list=new ListTag();finished.stream().sorted().forEach(key->list.add(StringTag.valueOf(key)));tag.put("Chunks",list);return tag;}
    }
}
