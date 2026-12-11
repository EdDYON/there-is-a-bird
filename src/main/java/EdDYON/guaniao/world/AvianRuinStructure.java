package EdDYON.guaniao.world;

import EdDYON.guaniao.registry.GuaniaoStructureTypes;
import EdDYON.guaniao.registry.GuaniaoBlocks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/** Native template pieces with local footings, leaving the surrounding terrain noise intact. */
public final class AvianRuinStructure extends Structure {
    public static final Codec<AvianRuinStructure> CODEC=RecordCodecBuilder.create(instance->instance.group(
            settingsCodec(instance),StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(value->value.pool)
    ).apply(instance,AvianRuinStructure::new));
    private final Holder<StructureTemplatePool> pool;
    public AvianRuinStructure(StructureSettings settings,Holder<StructureTemplatePool> pool){super(settings);this.pool=pool;}
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context){
        var basin=AvianBasinShape.sample(context.randomState().sampler(),context.chunkPos().getMiddleBlockX(),context.chunkPos().getMiddleBlockZ());
        if(basin!=null&&basin.radius()>.76)return Optional.empty();
        if(basin!=null){var village=AvianBasinTerrain.village(context.seed(),basin.basin());
            if(Math.hypot(context.chunkPos().getMiddleBlockX()-village.x(),context.chunkPos().getMiddleBlockZ()-village.z())<384)return Optional.empty();}
        return JigsawPlacement.addPieces(context,pool,Optional.empty(),1,
                new BlockPos(context.chunkPos().getMinBlockX(),0,context.chunkPos().getMinBlockZ()),false,
                Optional.of(Heightmap.Types.WORLD_SURFACE_WG),116).flatMap(stub->{
            var pieces=stub.getPiecesBuilder().build().pieces();var root=pieces.get(0).getBoundingBox();
            int x=context.chunkPos().getMiddleBlockX(),z=context.chunkPos().getMiddleBlockZ();
            int ground=context.chunkGenerator().getFirstFreeHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,context.heightAccessor(),context.randomState());
            int dx=x-(root.minX()+root.maxX())/2,dz=z-(root.minZ()+root.maxZ())/2;
            if(pieces.get(0) instanceof PoolElementStructurePiece spring&&spring.getElement().toString().contains("guaniao:avian/sanctuary]")){
                var heights=AvianSpringLayout.terrainSites(spring).stream().mapToInt(p->context.chunkGenerator().getFirstFreeHeight(
                        p.getX()+dx,p.getZ()+dz,Heightmap.Types.WORLD_SURFACE_WG,context.heightAccessor(),context.randomState())).sorted().toArray();
                // A broad pool cannot grade naturally into a cliff. Prefer gentle ground and fit its own shoreline.
                if(heights[heights.length-1]-heights[0]>5)return Optional.empty();
                ground=heights[heights.length/2];
            }
            int dy=ground-root.minY()-1;
            // Vanilla references starts within eight chunks. Keep every giant piece around its start chunk.
            for(var piece:pieces)piece.move(dx,dy,dz);
            return Optional.of(new GenerationStub(new BlockPos(x,ground,z),builder->pieces.forEach(builder::addPiece)));
        });
    }
    @Override public StructureType<?> type(){return GuaniaoStructureTypes.AVIAN_RUIN.get();}
    @Override public void afterPlace(WorldGenLevel level,StructureManager manager,ChunkGenerator generator,
                                     RandomSource random,BoundingBox chunkBox,ChunkPos chunk,PiecesContainer pieces){
        var bankHeights=new java.util.HashMap<Long,Integer>();
        for(var piece:pieces.pieces()){
            var box=piece.getBoundingBox();int base=box.minY();
            for(int x=Math.max(box.minX(),chunkBox.minX());x<=Math.min(box.maxX(),chunkBox.maxX());x++)
                for(int z=Math.max(box.minZ(),chunkBox.minZ());z<=Math.min(box.maxZ(),chunkBox.maxZ());z++){
                    for(int foot=base;foot<=base+2;foot++){
                    BlockPos pos=new BlockPos(x,foot,z);BlockState state=level.getBlockState(pos);
                    if(state.is(Blocks.CHEST)){AvianCachePlacement.settle(level,pos);continue;}
                    if(state.is(Blocks.WATER)){level.scheduleTick(pos,net.minecraft.world.level.material.Fluids.WATER,5);continue;}
                    if(state.is(GuaniaoBlocks.BIRD_SCULPTURE.get())){seatSculpture(level,generator,pos,state);continue;}
                    boolean fallen=state.is(BlockTags.LOGS)&&state.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)
                            &&state.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)!=net.minecraft.core.Direction.Axis.Y;
                    if(state.is(Blocks.FERN)||state.is(Blocks.GRASS)||state.is(Blocks.MOSS_CARPET)||state.is(Blocks.BROWN_MUSHROOM)
                            ||state.is(Blocks.AZALEA_LEAVES)||state.is(GuaniaoBlocks.BLUEBERRY_BUSH.get())||fallen){
                        seatDecoration(level,generator,pos,state,base);continue;
                    }
                    if(path(state)){
                        if(foot==base)drapePath(level,generator,pos,state);
                        else if(state.is(Blocks.MOSS_BLOCK)||state.is(Blocks.ROOTED_DIRT))blendSpringBank(level,generator,pos,chunkBox,bankHeights);
                        continue;
                    }
                    if(springStone(state)&&nearWater(level,pos))blendSpringBank(level,generator,pos,chunkBox,bankHeights);
                    if(!state.is(BlockTags.LOGS)&&!springStone(state)
                            &&!state.is(Blocks.ANDESITE)&&!state.is(Blocks.STONE)&&!state.is(GuaniaoBlocks.AVIAN_WING_RUNE.get()))continue;
                    BlockState footing=state.is(BlockTags.LOGS)?state:Blocks.ANDESITE.defaultBlockState();
                    for(int y=foot-1;y>=Math.max(level.getMinBuildHeight(),foot-48);y--){
                        BlockPos support=new BlockPos(x,y,z);var below=level.getBlockState(support);
                        if(!below.isAir()&&below.getFluidState().isEmpty()&&!below.canBeReplaced())break;
                        level.setBlock(support,footing,2);
                    }
                    }
                }
        }
    }
    /** Earthen aprons join the raised ancient spring to the existing river bank. */
    static void blendSpringBank(WorldGenLevel level,ChunkGenerator generator,BlockPos rim,BoundingBox chunkBox,java.util.Map<Long,Integer> heights){
        for(int dx=-6;dx<=6;dx++)for(int dz=-6;dz<=6;dz++){
            double distance=Math.hypot(dx,dz);if(distance>6)continue;
            int x=rim.getX()+dx,z=rim.getZ()+dz;if(x<chunkBox.minX()||x>chunkBox.maxX()||z<chunkBox.minZ()||z>chunkBox.maxZ())continue;
            var plane=new BlockPos(x,rim.getY(),z);var at=level.getBlockState(plane);
            if(!at.getFluidState().isEmpty()||!at.isAir()&&!at.canBeReplaced())continue;
            int top=rim.getY()-(int)Math.ceil(distance*.8);long key=BlockPos.asLong(x,0,z);
            int natural=heights.computeIfAbsent(key,ignored->generator.getFirstOccupiedHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,level,level.getLevel().getChunkSource().randomState()));
            if(top<=natural||top-natural>16)continue;
            var above=level.getBlockState(new BlockPos(x,top+1,z));if(!above.isAir()&&!above.canBeReplaced())continue;
            boolean clear=true;
            for(int y=natural+1;y<=top;y++){
                var state=level.getBlockState(new BlockPos(x,y,z));if(!state.getFluidState().isEmpty()||!state.isAir()&&!state.canBeReplaced()&&!state.is(BlockTags.DIRT)){clear=false;break;}
            }
            if(!clear)continue;
            for(int y=natural+1;y<=top;y++)level.setBlock(new BlockPos(x,y,z),(y==top?Blocks.GRASS_BLOCK:Blocks.DIRT).defaultBlockState(),2);
        }
    }
    private static boolean springStone(BlockState state){return state.is(Blocks.MOSSY_COBBLESTONE)||state.is(Blocks.COBBLESTONE)
            ||state.is(Blocks.MOSSY_STONE_BRICKS)||state.is(Blocks.STONE_BRICKS)||state.is(Blocks.CHISELED_STONE_BRICKS)||state.is(Blocks.ANDESITE);}
    private static boolean nearWater(WorldGenLevel level,BlockPos pos){
        for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL)for(int n=1;n<=2;n++)if(level.getBlockState(pos.relative(direction,n)).is(Blocks.WATER))return true;
        return false;
    }
    private static void seatDecoration(WorldGenLevel level,ChunkGenerator generator,BlockPos pos,BlockState state,int base){
        int ground=generator.getFirstOccupiedHeight(pos.getX(),pos.getZ(),Heightmap.Types.WORLD_SURFACE_WG,level,level.getLevel().getChunkSource().randomState());
        int offset=Math.max(1,pos.getY()-base);var target=new BlockPos(pos.getX(),ground+offset,pos.getZ());
        if(!target.equals(pos)){
            var fill=pos.getY()<=ground?Blocks.DIRT.defaultBlockState():Blocks.AIR.defaultBlockState();level.setBlock(pos,fill,2);
        }
        if(Math.abs(target.getY()-pos.getY())>20||target.getY()>=level.getMaxBuildHeight())return;
        var previous=level.getBlockState(target);
        if(!target.equals(pos)&&!previous.isAir()&&!previous.canBeReplaced())return;
        if(!previous.getFluidState().isEmpty())return;
        if(state.is(Blocks.AZALEA_LEAVES)&&offset>1&&!level.getBlockState(target.below()).is(BlockTags.LEAVES))return;
        if(state.canSurvive(level,target))level.setBlock(target,state,2);
        else if(target.equals(pos))level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
    }
    private static void seatSculpture(WorldGenLevel level,ChunkGenerator generator,BlockPos pos,BlockState state){
        var sculpture=level.getBlockEntity(pos);
        if(!(sculpture instanceof EdDYON.guaniao.content.figurine.AvianSculptureBlockEntity bird)||bird.data().flying())return;
        int y=generator.getFirstOccupiedHeight(pos.getX(),pos.getZ(),Heightmap.Types.OCEAN_FLOOR_WG,level,level.getLevel().getChunkSource().randomState())+1;
        if(Math.abs(y-pos.getY())>48||y<level.getMinBuildHeight()||y>=level.getMaxBuildHeight())return;
        BlockPos target=new BlockPos(pos.getX(),y,pos.getZ());var previous=level.getBlockState(target);
        boolean wet=previous.getFluidState().is(net.minecraft.tags.FluidTags.WATER)||level.getFluidState(target.above()).is(net.minecraft.tags.FluidTags.WATER);
        state=state.setValue(EdDYON.guaniao.content.figurine.AvianSculptureBlock.WATERLOGGED,wet);
        if(y==pos.getY()){level.setBlock(pos,state,2);return;}
        if(!previous.isAir()&&!previous.canBeReplaced())return;
        var fill=Blocks.AIR.defaultBlockState();
        if(pos.getY()<y){
            var below=level.getBlockState(pos.below());
            fill=below.is(BlockTags.DIRT)||below.is(BlockTags.BASE_STONE_OVERWORLD)||below.is(Blocks.GRAVEL)||below.is(Blocks.SAND)?below:Blocks.DIRT.defaultBlockState();
        }
        var tag=bird.saveWithoutMetadata();level.setBlock(pos,fill,2);level.setBlock(target,state,2);
        var moved=level.getBlockEntity(target);if(moved!=null){moved.load(tag);moved.setChanged();}
    }
    private static boolean path(BlockState state){return state.is(Blocks.COARSE_DIRT)||state.is(Blocks.ROOTED_DIRT)||state.is(Blocks.GRAVEL)||state.is(Blocks.MOSS_BLOCK);}
    private static void drapePath(WorldGenLevel level,ChunkGenerator generator,BlockPos pos,BlockState state){
        int y=generator.getFirstOccupiedHeight(pos.getX(),pos.getZ(),Heightmap.Types.WORLD_SURFACE_WG,level,level.getLevel().getChunkSource().randomState());
        if(y==pos.getY())return;
        // Sample native terrain noise rather than a heightmap containing the statues themselves.
        level.setBlock(pos,y<pos.getY()?Blocks.AIR.defaultBlockState():Blocks.DIRT.defaultBlockState(),2);
        if(Math.abs(y-pos.getY())>48)return;
        BlockPos ground=new BlockPos(pos.getX(),y,pos.getZ());var candidate=level.getBlockState(ground);
        if(candidate.is(BlockTags.DIRT)||candidate.is(Blocks.STONE)||candidate.is(Blocks.SAND)||candidate.is(Blocks.GRAVEL))level.setBlock(ground,state,2);
    }
}
