package EdDYON.guaniao.content.figurine;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class AvianSculptureBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty WATERLOGGED=BlockStateProperties.WATERLOGGED;
    public AvianSculptureBlock(Properties properties){super(properties);registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH).setValue(WATERLOGGED,false));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(FACING,WATERLOGGED);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){
        var data=AvianSculptureItem.data(context.getItemInHand());
        var tag=context.getItemInHand().getTagElement("BlockEntityTag");boolean relief=tag!=null&&tag.getBoolean("CliffRelief")&&context.getClickedFace().getAxis().isHorizontal();
        boolean mounted=relief&&context.getLevel().getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite())).isFaceSturdy(context.getLevel(),context.getClickedPos().relative(context.getClickedFace().getOpposite()),context.getClickedFace());
        if(!mounted&&!AvianSculptureBlockEntity.hasSupport(context.getLevel(),context.getClickedPos())&&!AvianSculptureData.canFly(data.species())){
            if(!context.getLevel().isClientSide&&context.getPlayer()!=null)context.getPlayer().displayClientMessage(Component.translatable("message.guaniao.sculpture.flightless"),true);
            return null;
        }
        return defaultBlockState().setValue(FACING,relief?context.getClickedFace():context.getHorizontalDirection().getOpposite())
                .setValue(WATERLOGGED,context.getLevel().getFluidState(context.getClickedPos()).getType()==Fluids.WATER);
    }
    @Override public FluidState getFluidState(BlockState state){return state.getValue(WATERLOGGED)?Fluids.WATER.getSource(false):super.getFluidState(state);}
    @Override public BlockState updateShape(BlockState state,Direction direction,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos from){
        if(state.getValue(WATERLOGGED))level.scheduleTick(pos,Fluids.WATER,Fluids.WATER.getTickDelay(level));
        return super.updateShape(state,direction,neighbor,level,pos,from);
    }
    @Override public void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moved){
        super.onPlace(state,level,pos,old,moved);if(!level.isClientSide)level.scheduleTick(pos,this,1);
    }
    @Override public void neighborChanged(BlockState state,Level level,BlockPos pos,Block block,BlockPos from,boolean moved){
        if(!level.isClientSide&&(from.equals(pos.below())||level.getBlockEntity(pos) instanceof AvianSculptureBlockEntity bird&&bird.cliffRelief()))level.scheduleTick(pos,this,1);
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(level.getBlockEntity(pos) instanceof AvianSculptureBlockEntity bird)bird.validatePlacement();
    }
    @Override public BlockState rotate(BlockState state,Rotation rotation){return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));}
    @Override public BlockState mirror(BlockState state,Mirror mirror){return state.rotate(mirror.getRotation(state.getValue(FACING)));}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new AvianSculptureBlockEntity(pos,state);}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){return Shapes.block();}
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){return level.getBlockEntity(pos) instanceof AvianSculptureBlockEntity bird?AvianSculptureCollisions.anchorShape(bird):Shapes.empty();}
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos){return true;}
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack){
        if(!level.isClientSide&&level.getBlockEntity(pos) instanceof AvianSculptureBlockEntity sculpture)
            sculpture.setData(AvianSculptureData.read(stack.getTagElement("BlockEntityTag")==null?new net.minecraft.nbt.CompoundTag():stack.getTagElement("BlockEntityTag")));
    }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!(level.getBlockEntity(pos) instanceof AvianSculptureBlockEntity sculpture))return InteractionResult.PASS;
        var held=player.getItemInHand(hand);String material=null;
        for(String id:AvianSculptureData.MATERIALS)if(held.is(BuiltInRegistries.BLOCK.get(new ResourceLocation("minecraft",id)).asItem()))material=id;
        if(!held.isEmpty()&&material==null)return InteractionResult.PASS;
        if(!level.isClientSide&&!player.isSpectator()&&player.mayBuild()&&level.mayInteract(player,pos)&&player.distanceToSqr(pos.getCenter())<=64){
            sculpture.validatePlacement();if(sculpture.isRemoved())return InteractionResult.CONSUME;
            var data=sculpture.data();
            sculpture.setData(new AvianSculptureData(material==null?data.material():material,
                    held.isEmpty()&&player.isShiftKeyDown()?sculpture.nextPose():data.pose(),data.size(),
                    held.isEmpty()&&!player.isShiftKeyDown()?data.rotation()+1:data.rotation(),data.variation(),data.species()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder builder){
        var be=builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);return List.of(be instanceof AvianSculptureBlockEntity sculpture?sculpture.toItem():new ItemStack(this));
    }
    @Override public ItemStack getCloneItemStack(BlockGetter level,BlockPos pos,BlockState state){
        return level.getBlockEntity(pos) instanceof AvianSculptureBlockEntity sculpture?sculpture.toItem():new ItemStack(this);
    }
}
