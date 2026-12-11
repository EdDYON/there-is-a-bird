package EdDYON.guaniao.world;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;

/** Ordinary ruin caches rest on terrain. The puzzle's deliberately revealed cache is excluded. */
public final class AvianCachePlacement {
    private AvianCachePlacement(){}
    private static final java.util.Map<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate,java.util.List<BlockPos>> CACHES=java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    /** Old opened caches have no loot-table tag, so identify their authored positions instead. */
    public static void settleAuthoredCaches(net.minecraft.server.level.ServerLevel level,net.minecraft.world.level.chunk.LevelChunk chunk,
            net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece piece){
        for(String id:java.util.List.of("avian/gateway","avian/dwelling","avian/sanctuary")){
            if(!piece.getElement().toString().contains("guaniao:"+id+"]"))continue;
            var template=level.getServer().getStructureManager().getOrCreate(new net.minecraft.resources.ResourceLocation("guaniao",id));
            var positions=CACHES.computeIfAbsent(template,key->key.filterBlocks(BlockPos.ZERO,new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),Blocks.CHEST).stream().map(info->info.pos().immutable()).toList());
            for(var local:positions){
                var pos=net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(local,net.minecraft.world.level.block.Mirror.NONE,piece.getRotation(),BlockPos.ZERO).offset(piece.getPosition());
                if((pos.getX()>>4)!=chunk.getPos().x||(pos.getZ()>>4)!=chunk.getPos().z)continue;
                if(level.getBlockEntity(pos) instanceof ChestBlockEntity chest&&!chest.saveWithoutMetadata().getString("Lock").equals("遗羽封印"))settle(level,pos);
            }
        }
    }
    public static boolean settle(WorldGenLevel level,BlockPos from){
        if(!(level.getBlockEntity(from) instanceof ChestBlockEntity chest))return false;
        var state=level.getBlockState(from);
        if(!state.is(Blocks.CHEST)||state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE
                ||chest.getPersistentData().contains("GuaniaoSpring")||!level.getBlockState(from.below()).getCollisionShape(level,from.below()).isEmpty())return false;
        BlockPos target=null;
        for(int dy=1;dy<=48&&from.getY()-dy>level.getMinBuildHeight();dy++){
            var floor=from.below(dy);
            if(!level.getFluidState(floor).isEmpty()){
                if(!level.getFluidState(floor).is(net.minecraft.tags.FluidTags.WATER))return false;
                BlockPos bottom=floor;int depth=0;
                while(depth++<32&&bottom.getY()>level.getMinBuildHeight()&&level.getFluidState(bottom).is(net.minecraft.tags.FluidTags.WATER))bottom=bottom.below();
                if(level.getBlockState(bottom).getCollisionShape(level,bottom).isEmpty())return false;
                for(int y=bottom.getY()+1;y<=floor.getY();y++)level.setBlock(new BlockPos(floor.getX(),y,floor.getZ()),Blocks.MOSSY_COBBLESTONE.defaultBlockState(),2);
                target=floor.above();break;
            }
            var ground=level.getBlockState(floor);
            if(ground.isAir()||ground.canBeReplaced())continue;
            if(ground.is(BlockTags.LEAVES)||ground.getCollisionShape(level,floor).isEmpty())return false;
            var candidate=floor.above();if(candidate.equals(from))return false;
            var old=level.getBlockState(candidate);if(!old.isAir()&&!old.canBeReplaced())return false;target=candidate;break;
        }
        if(target==null)return false;
        if(target.equals(from))return true;
        var saved=chest.saveWithoutMetadata();
        // Removing a chest otherwise unpacks and drops its deferred loot.
        chest.setLootTable(null,0);chest.clearContent();level.removeBlock(from,false);
        level.setBlock(target,state,3);
        if(level.getBlockEntity(target) instanceof ChestBlockEntity moved){moved.load(saved);moved.setChanged();return true;}
        throw new IllegalStateException("Ruin cache placement did not create its block entity");
    }
}
