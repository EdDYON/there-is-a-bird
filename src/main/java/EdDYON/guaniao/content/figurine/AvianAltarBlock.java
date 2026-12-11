package EdDYON.guaniao.content.figurine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Facing stays compatible with existing structure rotations and saves. */
public final class AvianAltarBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty TURN=IntegerProperty.create("turn",0,3);
    public static final BooleanProperty LIT=BlockStateProperties.LIT;
    public AvianAltarBlock(Properties properties){super(properties);registerDefaultState(stateDefinition.any()
            .setValue(FACING,Direction.NORTH).setValue(TURN,0).setValue(LIT,false));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(FACING,TURN,LIT);}
    public static int step(BlockState state){return switch(state.getValue(FACING)){
        case EAST->4;case SOUTH->8;case WEST->12;default->0;
    }+state.getValue(TURN);}
    public static BlockState atStep(BlockState state,int step){
        step=Math.floorMod(step,16);
        Direction facing=switch(step/4){case 1->Direction.EAST;case 2->Direction.SOUTH;case 3->Direction.WEST;default->Direction.NORTH;};
        return state.setValue(FACING,facing).setValue(TURN,step%4);
    }
    @Override public BlockState rotate(BlockState state,Rotation rotation){return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));}
    @Override public BlockState mirror(BlockState state,Mirror mirror){return switch(mirror){
        case LEFT_RIGHT->atStep(state,8-step(state));case FRONT_BACK->atStep(state,-step(state));default->state;
    };}
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.ENTITYBLOCK_ANIMATED;}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){return Block.box(0,0,0,16,7,16);}
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){return Block.box(0,0,0,16,5,16);}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new AvianAltarBlockEntity(pos,state);}
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(level.getBlockEntity(pos) instanceof AvianAltarBlockEntity altar)altar.advance();
    }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!level.isClientSide&&player.mayBuild()&&!player.isSpectator()&&level.mayInteract(player,pos)
                &&level.getBlockEntity(pos) instanceof AvianAltarBlockEntity altar){
            if(altar.solved())return InteractionResult.CONSUME;
            level.setBlock(pos,atStep(state,step(state)+(player.isShiftKeyDown()?-1:1)),3);
            level.playSound(null,pos,SoundEvents.STONE_BUTTON_CLICK_ON,SoundSource.BLOCKS,.55F,.8F);
            altar.acceptAlignment();
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public ItemStack getCloneItemStack(BlockGetter level,BlockPos pos,BlockState state){
        ItemStack result=new ItemStack(EdDYON.guaniao.registry.GuaniaoItems.BIRD_FIGURINE.get());
        var tag=new net.minecraft.nbt.CompoundTag();tag.put("Figurine",new BirdFigurineData("night_heron",0,0,false,true,false,"").write());result.addTagElement("BlockEntityTag",tag);return result;
    }
}
