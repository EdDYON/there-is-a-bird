package EdDYON.guaniao.world;

import EdDYON.guaniao.registry.GuaniaoStructureTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.*;

/** Native village jigsaws, with a walkable transition from the rigid tree square to sloping paths. */
public final class GuardianVillageStructure extends Structure {
    public static final Codec<GuardianVillageStructure> CODEC=RecordCodecBuilder.create(instance->instance.group(settingsCodec(instance),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(value->value.pool)).apply(instance,GuardianVillageStructure::new));
    private final Holder<StructureTemplatePool> pool;
    private record Plan(BlockPos position,StructurePiece center,Map<Direction,List<StructurePiece>> streets){}
    private static final Map<net.minecraft.world.level.levelgen.RandomState,Map<Long,Optional<Plan>>> PLANS=Collections.synchronizedMap(new WeakHashMap<>());
    public GuardianVillageStructure(StructureSettings settings,Holder<StructureTemplatePool> pool){super(settings);this.pool=pool;}
    @Override public StructureType<?> type(){return GuaniaoStructureTypes.GUARDIAN_VILLAGE.get();}
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context){
        var basin=AvianBasinShape.basin(context.randomState().sampler(),Math.floorDiv(context.chunkPos().x,AvianBasinShape.CELL/16),Math.floorDiv(context.chunkPos().z,AvianBasinShape.CELL/16));
        if(!basin.selected())return Optional.empty();
        var site=AvianBasinTerrain.village(context.seed(),basin);var center=new ChunkPos(site.x()>>4,site.z()>>4);
        int dx=context.chunkPos().x-center.x,dz=context.chunkPos().z-center.z;
        if(dx!=0&&dz!=0||Math.abs(dx)+Math.abs(dz)!=0&&Math.abs(dx)+Math.abs(dz)!=AvianVillagePlacement.DISTRICT_OFFSET)return Optional.empty();
        Map<Long,Optional<Plan>> plans;
        synchronized(PLANS){plans=PLANS.computeIfAbsent(context.randomState(),key->Collections.synchronizedMap(new LinkedHashMap<>(32,.75F,true){
            @Override protected boolean removeEldestEntry(Map.Entry<Long,Optional<Plan>> entry){return size()>64;}
        }));}
        var canonical=new GenerationContext(context.registryAccess(),context.chunkGenerator(),context.biomeSource(),context.randomState(),context.structureTemplateManager(),context.seed(),center,context.heightAccessor(),context.validBiome());
        return plans.computeIfAbsent(center.toLong(),key->plan(canonical)).map(plan->{
            Direction direction=dx==0?(dz<0?Direction.NORTH:Direction.SOUTH):(dx<0?Direction.WEST:Direction.EAST);
            var pieces=dx==0&&dz==0?List.of(plan.center()):plan.streets().get(direction);
            if(pieces==null)throw new IllegalStateException("Guardian village is missing street "+direction);
            return new GenerationStub(new BlockPos(context.chunkPos().getMiddleBlockX(),plan.position().getY(),context.chunkPos().getMiddleBlockZ()),builder->pieces.forEach(builder::addPiece));
        });
    }
    private Optional<Plan> plan(GenerationContext context){
        var basin=AvianBasinShape.basin(context.randomState().sampler(),Math.floorDiv(context.chunkPos().x,AvianBasinShape.CELL/16),Math.floorDiv(context.chunkPos().z,AvianBasinShape.CELL/16));
        if(!basin.selected())return Optional.empty();
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
        for(int dx=-224;dx<=224;dx+=28)for(int dz=-224;dz<=224;dz+=28){
            if(Math.min(Math.abs(dx),Math.abs(dz))>96)continue;
            int x=context.chunkPos().getMiddleBlockX()+dx,z=context.chunkPos().getMiddleBlockZ()+dz;
            int top=context.chunkGenerator().getFirstOccupiedHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,context.heightAccessor(),context.randomState());
            int floor=context.chunkGenerator().getFirstOccupiedHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,context.heightAccessor(),context.randomState());
            if(top!=floor||top>=context.heightAccessor().getMaxBuildHeight()-70)return Optional.empty();low=Math.min(low,top);high=Math.max(high,top);if(high-low>12)return Optional.empty();
        }
        if(high-low>12)return Optional.empty();
        return JigsawPlacement.addPieces(context,pool,Optional.empty(),1,new BlockPos(context.chunkPos().getMiddleBlockX(),0,context.chunkPos().getMiddleBlockZ()),false,Optional.of(Heightmap.Types.WORLD_SURFACE_WG),256).map(stub->{
            var pieces=new java.util.ArrayList<StructurePiece>();pieces.add(stub.getPiecesBuilder().build().pieces().get(0));
            var streets=new EnumMap<Direction,List<StructurePiece>>(Direction.class);var square=pieces.get(0).getBoundingBox().getCenter();
            var pools=context.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.TEMPLATE_POOL);
            // Sparse winding lanes have overlapping bounding rectangles, while
            // their actual blocks meet only at authored junctions.
            var centerPiece=(PoolElementStructurePiece)pieces.get(0);
            for(var port:centerPiece.getElement().getShuffledJigsawBlocks(context.structureTemplateManager(),centerPiece.getPosition(),centerPiece.getRotation(),context.random())){
                String id=port.nbt().getString("pool");if(!id.startsWith("guaniao:guardian/vanilla/road_"))continue;
                var element=pools.get(new net.minecraft.resources.ResourceLocation(id)).getRandomTemplate(context.random());boolean joined=false;
                for(var rotation:Rotation.values()){
                    for(var entry:element.getShuffledJigsawBlocks(context.structureTemplateManager(),BlockPos.ZERO,rotation,context.random())){
                        if(!entry.nbt().getString("name").equals("guaniao:road")||JigsawBlock.getFrontFacing(entry.state())!=JigsawBlock.getFrontFacing(port.state()).getOpposite())continue;
                        var origin=port.pos().relative(JigsawBlock.getFrontFacing(port.state())).subtract(entry.pos());
                        pieces.add(new PoolElementStructurePiece(context.structureTemplateManager(),element,origin,element.getGroundLevelDelta(),rotation,element.getBoundingBox(context.structureTemplateManager(),origin,rotation)));joined=true;break;
                    }
                    if(joined)break;
                }
                if(!joined)throw new IllegalStateException("Guardian lane is missing its central entrance: "+id);
            }
            // Place each original house by its authored entrance, including templates whose
            // bounding boxes contain a one-block porch margin inside the path's box.
            for(var piece:java.util.List.copyOf(pieces))if(piece instanceof PoolElementStructurePiece road&&road.getElement().toString().contains("/road_")){
                var middle=road.getBoundingBox().getCenter();int dx=middle.getX()-square.getX(),dz=middle.getZ()-square.getZ();
                Direction direction=Math.abs(dx)>Math.abs(dz)?(dx<0?Direction.WEST:Direction.EAST):(dz<0?Direction.NORTH:Direction.SOUTH);
                var street=new ArrayList<StructurePiece>();street.add(road);streets.put(direction,street);
                for(var port:road.getElement().getShuffledJigsawBlocks(context.structureTemplateManager(),road.getPosition(),road.getRotation(),context.random())){
                    String id=port.nbt().getString("pool");if(!id.startsWith("guaniao:guardian/"))continue;
                    var housePool=pools.get(new net.minecraft.resources.ResourceLocation(id));if(housePool==null||housePool.size()==0)continue;
                    var element=housePool.getRandomTemplate(context.random());boolean placed=false;
                    for(var rotation:Rotation.values()){
                        for(var entry:element.getShuffledJigsawBlocks(context.structureTemplateManager(),BlockPos.ZERO,rotation,context.random())){
                            if(!entry.nbt().getString("name").equals("guaniao:house")||JigsawBlock.getFrontFacing(entry.state())!=JigsawBlock.getFrontFacing(port.state()).getOpposite())continue;
                            var origin=port.pos().relative(JigsawBlock.getFrontFacing(port.state())).subtract(entry.pos());
                            int ground=context.chunkGenerator().getFirstFreeHeight(port.pos().getX(),port.pos().getZ(),Heightmap.Types.WORLD_SURFACE_WG,context.heightAccessor(),context.randomState());
                            var template=context.structureTemplateManager().getOrCreate(new net.minecraft.resources.ResourceLocation(id));
                            var settings=new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setRotation(rotation);
                            int lowestDoor=template.filterBlocks(BlockPos.ZERO,settings,Blocks.SPRUCE_DOOR).stream()
                                    .filter(door->door.state().getValue(DoorBlock.HALF)==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                                    .mapToInt(door->door.pos().getY()).min().orElse(entry.pos().getY());
                            // Some original split-level houses connect halfway up an exterior stair.
                            // Seat the lower doorway above terrain rather than burying that room.
                            origin=new BlockPos(origin.getX(),ground-Math.min(entry.pos().getY(),lowestDoor),origin.getZ());
                            var house=new PoolElementStructurePiece(context.structureTemplateManager(),element,origin,element.getGroundLevelDelta(),rotation,element.getBoundingBox(context.structureTemplateManager(),origin,rotation));
                            pieces.add(house);street.add(house);placed=true;break;
                        }
                        if(placed)break;
                    }
                    if(!placed)throw new IllegalStateException("Guardian house is missing its original entrance: "+id);
                }
            }
            if(streets.size()!=4||pieces.size()!=61)throw new IllegalStateException("Guardian village plan must have four complete streets: "+pieces.size());
            streets.replaceAll((direction,street)->List.copyOf(street));return new Plan(stub.position(),pieces.get(0),Map.copyOf(streets));
        });
    }
    @Override public void afterPlace(WorldGenLevel level,StructureManager manager,ChunkGenerator generator,RandomSource random,BoundingBox chunkBox,ChunkPos chunk,PiecesContainer pieces){
        var houses=pieces.pieces().stream().filter(piece->piece instanceof PoolElementStructurePiece p&&!p.getElement().toString().contains("/center]")&&!p.getElement().toString().contains("/road_")).map(StructurePiece::getBoundingBox).toList();
        // Local footings support raised floors. No village-wide beard-density plateau is needed.
        for(var piece:pieces.pieces()){
            if(piece instanceof PoolElementStructurePiece p&&p.getElement().toString().contains("/road_"))continue;
            var box=piece.getBoundingBox();int base=box.minY();
            for(int x=Math.max(box.minX(),chunkBox.minX());x<=Math.min(box.maxX(),chunkBox.maxX());x++)for(int z=Math.max(box.minZ(),chunkBox.minZ());z<=Math.min(box.maxZ(),chunkBox.maxZ());z++){
                var at=new BlockPos(x,base,z);var state=level.getBlockState(at);if(state.isAir())continue;
                if(!(state.is(net.minecraft.tags.BlockTags.LOGS)||state.is(net.minecraft.tags.BlockTags.PLANKS)||state.is(Blocks.GRASS_BLOCK)||state.is(Blocks.COARSE_DIRT)||state.is(Blocks.FARMLAND)||state.is(Blocks.WATER)))continue;
                int natural=ground(level,generator,x,z);if(base-natural>14)continue;
                for(int y=base-1;y>natural;y--)level.setBlock(new BlockPos(x,y,z),(state.is(net.minecraft.tags.BlockTags.LOGS)?state:Blocks.DIRT.defaultBlockState()),2);
                if(!inside(houses,x,z)&&(state.is(Blocks.GRASS_BLOCK)||state.is(Blocks.FARMLAND)||state.is(Blocks.COARSE_DIRT)))for(int y=base+1;y<=Math.min(base+4,natural+1);y++){
                    var p=new BlockPos(x,y,z);var terrain=level.getBlockState(p);if(terrain.is(Blocks.GRASS_BLOCK)||terrain.is(Blocks.DIRT)||terrain.is(Blocks.STONE))level.setBlock(p,Blocks.AIR.defaultBlockState(),2);
                }
            }
        }
        // Grade only authored lane cells; the rectangle also contains meadows.
        for(var piece:pieces.pieces()){
            var road=piece.getBoundingBox();if(!(piece instanceof PoolElementStructurePiece poolPiece)||!poolPiece.getElement().toString().contains("/road_"))continue;
            GuardianVillageLanes.grade(level,generator,chunkBox,poolPiece,houses);
        }
        for(var centerPiece:pieces.pieces())if(centerPiece instanceof PoolElementStructurePiece centerPool&&centerPool.getElement().toString().contains("/center]")){
        var square=centerPiece.getBoundingBox();int base=square.minY(),cx=(square.minX()+square.maxX())/2,cz=(square.minZ()+square.maxZ())/2;
        for(int x=Math.max(square.minX(),chunkBox.minX());x<=Math.min(square.maxX(),chunkBox.maxX());x++)for(int z=Math.max(square.minZ(),chunkBox.minZ());z<=Math.min(square.maxZ(),chunkBox.maxZ());z++){
            var old=new BlockPos(x,base,z);var state=level.getBlockState(old);if(!path(state.getBlock()))continue;
            if(!level.getBlockState(old.above()).isAir()&&!level.getBlockState(old.above()).canBeReplaced())continue;
            double radius=Math.hypot(x-cx,z-cz);if(radius<6)continue;
            int nativeY=generator.getFirstOccupiedHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,level,level.getLevel().getChunkSource().randomState());
            double blend=Math.min(1,Math.max(0,(radius-6)/7));int target=base+(int)Math.round((nativeY-base)*blend);if(Math.abs(target-base)>10)continue;
            for(int y=Math.min(base,target)-1;y<=Math.max(base,target);y++)level.setBlock(new BlockPos(x,y,z),(y==target?Blocks.COARSE_DIRT:y<target?Blocks.DIRT:Blocks.AIR).defaultBlockState(),2);
            for(int y=target+1;y<=Math.max(base+3,target+3);y++){
                var p=new BlockPos(x,y,z);var at=level.getBlockState(p);if(at.isAir()||at.canBeReplaced()||at.is(Blocks.DIRT)||at.is(Blocks.GRASS_BLOCK)||at.is(Blocks.COARSE_DIRT))level.setBlock(p,Blocks.AIR.defaultBlockState(),2);
            }
        }
        }
        var entries=new java.util.ArrayList<BlockPos>();
        for(var piece:pieces.pieces())if(piece instanceof PoolElementStructurePiece poolPiece){
            String name=poolPiece.getElement().toString();if(name.contains("/center]")||name.contains("/road_"))continue;
            for(var entry:poolPiece.getElement().getShuffledJigsawBlocks(level.getLevel().getServer().getStructureManager(),poolPiece.getPosition(),poolPiece.getRotation(),random))
                if(entry.nbt().getString("name").equals("guaniao:house"))entries.add(entry.pos().below());
        }
        // The two porches across each path form a small graded crossing, never a vertical lip.
        for(int i=0;i<entries.size();i++)for(int j=i+1;j<entries.size();j++){
            var a=entries.get(i);var b=entries.get(j);int dx=b.getX()-a.getX(),dz=b.getZ()-a.getZ(),length=Math.abs(dx)+Math.abs(dz);
            if(length!=6||dx!=0&&dz!=0)continue;int sx=Integer.signum(dx),sz=Integer.signum(dz);
            for(int along=0;along<=length;along++)for(int side=-5;side<=5;side++){
                int x=a.getX()+sx*along-sz*side,z=a.getZ()+sz*along+sx*side;if(x<chunkBox.minX()||x>chunkBox.maxX()||z<chunkBox.minZ()||z>chunkBox.maxZ()||inside(houses,x,z))continue;
                int nativeY=ground(level,generator,x,z);double grade=a.getY()+(b.getY()-a.getY())*along/(double)length,blend=Math.max(0,(Math.abs(side)-1)/5.0);
                int target=(int)Math.round(grade*(1-blend)+nativeY*blend);walkway(level,x,z,target,nativeY,false);
            }
        }
        for(var piece:pieces.pieces())if(piece instanceof PoolElementStructurePiece plot&&plot.getElement().toString().contains("guardian/civilization/habitat_")){
            GuardianVillageLanes.seatPlot(level,generator,chunkBox,plot);
            var box=plot.getBoundingBox();
            for(int x=Math.max(box.minX(),chunkBox.minX());x<=Math.min(box.maxX(),chunkBox.maxX());x++)for(int z=Math.max(box.minZ(),chunkBox.minZ());z<=Math.min(box.maxZ(),chunkBox.maxZ());z++)
                for(int y=box.minY();y<=Math.min(box.maxY(),box.minY()+4);y++){
                    var at=new BlockPos(x,y,z);if(level.getBlockEntity(at) instanceof EdDYON.guaniao.content.bath.BirdBathBlockEntity bath)
                        EdDYON.guaniao.content.village.GuardianCareSites.resolve(bath,plot.getRotation());
                }
        }
    }
    private static boolean inside(java.util.List<BoundingBox> boxes,int x,int z){return boxes.stream().anyMatch(b->x>=b.minX()&&x<=b.maxX()&&z>=b.minZ()&&z<=b.maxZ());}
    private static int ground(WorldGenLevel level,ChunkGenerator generator,int x,int z){return generator.getFirstOccupiedHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,level,level.getLevel().getChunkSource().randomState());}
    private static void walkway(WorldGenLevel level,int x,int z,int target,int reference,boolean seatBird){
        if(Math.abs(target-reference)>12)return;
        if(seatBird)for(int y=target-8;y<=target+8;y++){
            var p=new BlockPos(x,y,z);if(level.getBlockEntity(p) instanceof EdDYON.guaniao.content.figurine.AvianSculptureBlockEntity bird){
                var data=bird.saveWithoutMetadata();var state=bird.getBlockState();if(y!=target+1){level.removeBlock(p,false);var destination=new BlockPos(x,target+1,z);level.setBlock(destination,state,2);if(level.getBlockEntity(destination) instanceof EdDYON.guaniao.content.figurine.AvianSculptureBlockEntity moved)moved.load(data);}
                break;
            }
        }
        for(int y=Math.min(target,reference)-3;y<=Math.max(target,reference)+5;y++){
            var p=new BlockPos(x,y,z);var current=level.getBlockState(p);
            if(current.getBlock() instanceof BaseEntityBlock||current.is(Blocks.BELL)||current.is(Blocks.LADDER))continue;
            if(y<=target){
                // A firm full block remains under ornaments. The clear walking lanes use
                // vanilla paths, where later grass decoration cannot fill the route again.
                var above=level.getBlockState(p.above());
                boolean support=!above.isAir()&&!above.canBeReplaced()&&!above.is(Blocks.DIRT)&&!above.is(Blocks.GRASS_BLOCK)&&!path(above.getBlock());
                level.setBlock(p,(y==target?(support?Blocks.COARSE_DIRT:Blocks.DIRT_PATH):Blocks.DIRT).defaultBlockState(),2);
            }
            else if(current.isAir()||current.canBeReplaced()||current.is(Blocks.DIRT)||current.is(Blocks.GRASS_BLOCK)||path(current.getBlock()))level.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
    }
    private static boolean path(Block block){return block==Blocks.DIRT_PATH||block==Blocks.COARSE_DIRT||block==Blocks.GRAVEL||block==Blocks.MOSSY_COBBLESTONE;}
}
