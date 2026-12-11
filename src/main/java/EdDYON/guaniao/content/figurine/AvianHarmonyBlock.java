package EdDYON.guaniao.content.figurine;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** A grounded, static composition. The stone figures have no living entities or server ticker. */
public final class AvianHarmonyBlock extends BaseEntityBlock {
    public static final float MONUMENT_SCALE=2.75F;
    public static final float MODEL_SCALE=1.6F;
    public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty POSE=IntegerProperty.create("pose",0,3);
    public AvianHarmonyBlock(Properties properties){super(properties);registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH).setValue(POSE,0));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(FACING,POSE);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){return defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite());}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new AvianHarmonyBlockEntity(pos,state);}
    @Override public BlockState rotate(BlockState state,Rotation rotation){return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));}
    @Override public BlockState mirror(BlockState state,Mirror mirror){return state.rotate(mirror.getRotation(state.getValue(FACING)));}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){return level.getBlockEntity(pos) instanceof AvianHarmonyBlockEntity sculpture?AvianSculptureCollisions.anchorShape(sculpture):Shapes.empty();}
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){return getShape(state,level,pos,context);}
    @Override public net.minecraft.world.level.pathfinder.BlockPathTypes getBlockPathType(BlockState state,BlockGetter level,BlockPos pos,net.minecraft.world.entity.Mob mob){return net.minecraft.world.level.pathfinder.BlockPathTypes.FENCE;}
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos){return Block.canSupportCenter(level,pos.below(),Direction.UP);}
    @Override public BlockState updateShape(BlockState state,Direction direction,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos from){return direction==Direction.DOWN&&!canSurvive(state,level,pos)?Blocks.AIR.defaultBlockState():super.updateShape(state,direction,neighbor,level,pos,from);}
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!level.isClientSide&&player.mayBuild()&&!player.isSpectator()&&level.mayInteract(player,pos)&&player.distanceToSqr(pos.getCenter())<=64)
            level.setBlock(pos,player.isShiftKeyDown()?state.cycle(POSE):state.setValue(FACING,state.getValue(FACING).getClockWise()),3);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder builder){return List.of(AvianHarmonyItem.create(state.getValue(POSE)));}
    @Override public ItemStack getCloneItemStack(BlockGetter level,BlockPos pos,BlockState state){return AvianHarmonyItem.create(state.getValue(POSE));}
}
