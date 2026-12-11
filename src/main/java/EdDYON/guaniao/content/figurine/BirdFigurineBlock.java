package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.network.GuaniaoNetwork;
import EdDYON.guaniao.network.OpenBirdFigurinePacket;
import EdDYON.guaniao.config.BirdSpecies;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BirdFigurineBlock extends BaseEntityBlock {
    public static final BooleanProperty STONE = BooleanProperty.create("stone");
    public static final BooleanProperty ANCIENT = BooleanProperty.create("ancient");
    private static final VoxelShape DISPLAY = Block.box(2.5, 0, 2.5, 13.5, 10.6, 13.5);

    public BirdFigurineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STONE, false).setValue(ANCIENT, false));
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BirdFigurineBlockEntity(pos, state); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(STONE, ANCIENT); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!(level.getBlockEntity(pos) instanceof BirdFigurineBlockEntity bird)) return DISPLAY;
        return net.minecraft.world.phys.shapes.Shapes.create(bodyBounds(bird.data()));
    }
    public static net.minecraft.world.phys.AABB bodyBounds(BirdFigurineData data){
        var species=BirdSpecies.fromId(data.blank()?"sparrow":data.species());
        var dimensions=species.entityType().getDimensions();float ratio=data.size().ratio();
        double half=Math.max(.04,dimensions.width*ratio/2),height=Math.max(.06,dimensions.height*ratio);
        return new net.minecraft.world.phys.AABB(.5-half,0,.5-half,.5+half,height,.5+half);
    }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return getShape(state, level, pos, context); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(STONE, BirdFigurineData.fromItem(context.getItemInHand()).stone())
                .setValue(ANCIENT, BirdFigurineData.fromItem(context.getItemInHand()).ancient());
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                           LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState() : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof BirdFigurineBlockEntity bird)) return;
        BirdFigurineData data = BirdFigurineData.BLANK;
        if (placer != null)
            data = data.withPlacement(placer.getYRot()+180,data.pitch(),data.roll(),data.small());
        if (stack.hasCustomHoverName())
            data = data.withName(stack.getHoverName().getString());
        bird.setData(data);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                           InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(level.getBlockEntity(pos) instanceof BirdFigurineBlockEntity bird))
            return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean naming = held.is(Items.NAME_TAG) && held.hasCustomHoverName();
        boolean settings=player.isShiftKeyDown();
        if (!held.isEmpty() && !naming && !settings && !(held.getItem() instanceof EdDYON.guaniao.content.fan.FeatherFanItem)) return InteractionResult.PASS;
        if (!level.isClientSide && bird.canEdit(player)) {
            if (bird.data().blank()) {
                player.displayClientMessage(Component.translatable("message.guaniao.figurine.needs_carving"),true);
            } else if (settings && player instanceof ServerPlayer serverPlayer) {
                GuaniaoNetwork.sendToPlayer(new OpenBirdFigurinePacket(pos, List.of()), serverPlayer);
            } else if(naming){
                if(bird.rename(player,held.getHoverName().getString())&&!player.getAbilities().instabuild)held.shrink(1);
            } else bird.touch();
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        BlockEntity blockEntity = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        return List.of(blockEntity instanceof BirdFigurineBlockEntity bird ? bird.toItem() : new ItemStack(this));
    }

    @Override public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof BirdFigurineBlockEntity bird ? bird.toItem() : new ItemStack(this);
    }

    @Override public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.getAbilities().instabuild
                && level.getBlockEntity(pos) instanceof BirdFigurineBlockEntity bird && !bird.data().blank())
            popResource(level, pos, bird.toItem());
        super.playerWillDestroy(level, pos, state, player);
    }
}
