package EdDYON.guaniao.content.figurine;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Kept only so older saves resolve their registry ID; placed copies become vanilla stone. */
public final class AvianWingRuneBlock extends Block {
    public static final BooleanProperty LIT=BlockStateProperties.LIT;
    public static final IntegerProperty CHANNEL=IntegerProperty.create("channel",0,2);
    public AvianWingRuneBlock(Properties properties){
        super(properties);registerDefaultState(stateDefinition.any().setValue(LIT,false).setValue(CHANNEL,0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(LIT,CHANNEL);}
    @Override public void onPlace(BlockState state,net.minecraft.world.level.Level level,net.minecraft.core.BlockPos pos,BlockState previous,boolean moving){
        super.onPlace(state,level,pos,previous,moving);
        if(!level.isClientSide)level.scheduleTick(pos,this,1);
    }
    @Override public void tick(BlockState state,net.minecraft.server.level.ServerLevel level,net.minecraft.core.BlockPos pos,net.minecraft.util.RandomSource random){
        level.setBlock(pos,net.minecraft.world.level.block.Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),3);
    }
}
