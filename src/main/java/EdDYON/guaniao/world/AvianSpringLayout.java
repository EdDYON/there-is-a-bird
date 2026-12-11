package EdDYON.guaniao.world;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.figurine.AvianAltarBlockEntity;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;

/** One canonical layout shared by native template rotation and the bounded old-save upgrade. */
public final class AvianSpringLayout {
    private record Edit(BlockPos pos,BlockState before,BlockState after,CompoundTag nbt){}
    private record Layout(BlockPos center,List<BlockPos> watchers,List<List<BlockPos>> routes,BlockPos legacyCache,List<Edit> edits,List<BlockPos> banks){}
    private record Cache(ResourceLocation table,long seed){}
    private static Layout data;
    private AvianSpringLayout(){}
    private static BlockPos pos(JsonArray array){return new BlockPos(array.get(0).getAsInt(),array.get(1).getAsInt(),array.get(2).getAsInt());}
    private static List<BlockPos> positions(JsonArray array){var result=new ArrayList<BlockPos>();for(var value:array)result.add(pos(value.getAsJsonArray()));return List.copyOf(result);}
    private static Layout layout(){
        if(data!=null)return data;
        try(var input=GuaniaoMod.class.getResourceAsStream("/data/guaniao/village/spring_layout.json")){
            if(input==null)throw new IllegalStateException("Missing spring layout");
            var json=JsonParser.parseReader(new InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonObject();
            var routes=new ArrayList<List<BlockPos>>();for(var route:json.getAsJsonArray("routes"))routes.add(positions(route.getAsJsonArray()));
            var edits=new ArrayList<Edit>();for(var entry:json.getAsJsonArray("edits")){
                var edit=entry.getAsJsonObject();edits.add(new Edit(pos(edit.getAsJsonArray("pos")),
                        AvianSettlementMaintenance.state(edit.getAsJsonObject("before")),AvianSettlementMaintenance.state(edit.getAsJsonObject("after")),
                        edit.has("nbt")?TagParser.parseTag(edit.getAsJsonObject("nbt").toString()):null));
            }
            return data=new Layout(pos(json.getAsJsonArray("center")),positions(json.getAsJsonArray("watchers")),List.copyOf(routes),
                    pos(json.getAsJsonArray("legacy_cache")),List.copyOf(edits),positions(json.getAsJsonArray("banks")));
        }catch(IOException|com.mojang.brigadier.exceptions.CommandSyntaxException error){throw new IllegalStateException("Cannot load spring layout",error);}
    }
    private static Rotation rotation(int quarter){return switch(quarter&3){case 1->Rotation.CLOCKWISE_90;case 2->Rotation.CLOCKWISE_180;case 3->Rotation.COUNTERCLOCKWISE_90;default->Rotation.NONE;};}
    private static BlockPos relative(BlockPos point,BlockPos origin,Rotation rotation,BlockPos anchor){
        return StructureTemplate.transform(point.subtract(origin),Mirror.NONE,rotation,BlockPos.ZERO).offset(anchor);
    }
    public static void configure(AvianAltarBlockEntity altar,int group,int quarter){
        var data=layout();if(group<0||group>=data.watchers.size())return;
        var origin=data.watchers.get(group);var anchor=altar.getBlockPos();var rotation=rotation(quarter);
        var center=relative(data.center,origin,rotation,anchor);
        var watchers=data.watchers.stream().map(p->relative(p,origin,rotation,anchor)).toArray(BlockPos[]::new);
        var routes=data.routes.stream().map(route->route.stream().map(p->relative(p,origin,rotation,anchor)).toList()).toList();
        altar.configure(group,center,watchers[0],watchers,routes);
        if(altar.getLevel() instanceof ServerLevel server){restoreLoot(server,center,altar);if(rewardClaimed(server,center))altar.finishRemembered();}
    }
    private static Rewards rewards(ServerLevel level){return level.getDataStorage().computeIfAbsent(Rewards::load,Rewards::new,"guaniao_spring_rewards_v2");}
    public static boolean rewardClaimed(ServerLevel level,BlockPos center){return rewards(level).claimed.contains(center.asLong());}
    public static void claimReward(ServerLevel level,BlockPos center){var saved=rewards(level);saved.claimed.add(center.asLong());saved.caches.remove(center.asLong());saved.setDirty();}
    public static void restoreLoot(ServerLevel level,BlockPos center,AvianAltarBlockEntity altar){var cache=rewards(level).caches.get(center.asLong());if(cache!=null)altar.rememberLoot(cache.table,cache.seed);}
    private static boolean inChunk(BlockPos pos,LevelChunk chunk){return(pos.getX()>>4)==chunk.getPos().x&&(pos.getZ()>>4)==chunk.getPos().z;}
    private static BlockPos world(BlockPos pos,PoolElementStructurePiece piece){return StructureTemplate.transform(pos,Mirror.NONE,piece.getRotation(),BlockPos.ZERO).offset(piece.getPosition());}
    static List<BlockPos> terrainSites(PoolElementStructurePiece piece){
        var data=layout();var sites=new ArrayList<BlockPos>();sites.add(world(data.center,piece));
        for(var watcher:data.watchers)sites.add(world(watcher,piece));
        for(int dx:new int[]{-20,20})for(int dz:new int[]{-11,11})sites.add(world(data.center.offset(dx,0,dz),piece));
        return List.copyOf(sites);
    }
    public static void upgradeChunk(ServerLevel level,LevelChunk chunk,PoolElementStructurePiece piece){
        var data=layout();var center=world(data.center,piece);var oldCache=world(data.legacyCache,piece);
        if(inChunk(oldCache,chunk)&&level.getBlockEntity(oldCache) instanceof ChestBlockEntity chest){
            var tag=chest.saveWithoutMetadata();
            if("遗羽封印".equals(tag.getString("Lock"))&&tag.contains("LootTable")){
                var table=ResourceLocation.tryParse(tag.getString("LootTable"));
                if(table!=null){
                    var saved=rewards(level);saved.caches.put(center.asLong(),new Cache(table,tag.getLong("LootTableSeed")));saved.setDirty();
                    // Chest removal otherwise rolls and spills its deferred loot before the puzzle is solved.
                    chest.setLootTable(null,0);chest.clearContent();level.removeBlock(oldCache,false);
                }
            }else claimReward(level,center); // An opened cache, including its contents, stays where it is.
        }
        for(var edit:data.edits){
            var at=world(edit.pos,piece);if(!inChunk(at,chunk))continue;
            if(level.getBlockEntity(at) instanceof AvianAltarBlockEntity old&&old.solved()&&!old.moonSpring())claimReward(level,center);
            if(!level.getBlockState(at).equals(edit.before.rotate(piece.getRotation())))continue;
            level.setBlock(at,edit.after.rotate(piece.getRotation()),3);
            if(edit.nbt!=null&&level.getBlockEntity(at) instanceof AvianAltarBlockEntity altar){
                altar.load(edit.nbt.copy());configure(altar,edit.nbt.getInt("Group"),piece.getRotation().ordinal());altar.setChanged();
            }
        }
        // The original stone rim had no earthen transition. Repair only untouched, empty bank cells.
        var heights=new HashMap<Long,Integer>();var box=new BoundingBox(chunk.getPos().getMinBlockX(),level.getMinBuildHeight(),chunk.getPos().getMinBlockZ(),
                chunk.getPos().getMaxBlockX(),level.getMaxBuildHeight()-1,chunk.getPos().getMaxBlockZ());
        for(var bank:data.banks){var at=world(bank,piece);
            if(at.getX()<box.minX()-6||at.getX()>box.maxX()+6||at.getZ()<box.minZ()-6||at.getZ()>box.maxZ()+6)continue;
            AvianRuinStructure.blendSpringBank(level,level.getChunkSource().getGenerator(),at,box,heights);
        }
    }
    private static final class Rewards extends SavedData {
        final Set<Long> claimed=new HashSet<>();final Map<Long,Cache> caches=new HashMap<>();
        static Rewards load(CompoundTag tag){
            var saved=new Rewards();for(long value:tag.getLongArray("Claimed"))saved.claimed.add(value);
            for(var value:tag.getList("Caches",Tag.TAG_COMPOUND)){
                var entry=(CompoundTag)value;var table=ResourceLocation.tryParse(entry.getString("Table"));
                if(table!=null)saved.caches.put(entry.getLong("Center"),new Cache(table,entry.getLong("Seed")));
            }return saved;
        }
        @Override public CompoundTag save(CompoundTag tag){
            tag.putLongArray("Claimed",claimed.stream().mapToLong(Long::longValue).sorted().toArray());
            var list=new ListTag();caches.forEach((center,cache)->{var entry=new CompoundTag();entry.putLong("Center",center);entry.putString("Table",cache.table.toString());entry.putLong("Seed",cache.seed);list.add(entry);});tag.put("Caches",list);return tag;
        }
    }
}
