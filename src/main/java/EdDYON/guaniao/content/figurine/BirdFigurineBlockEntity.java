package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.content.camera.PhotographData;
import EdDYON.guaniao.registry.GuaniaoBlockEntityTypes;
import EdDYON.guaniao.registry.GuaniaoItems;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Persistent display data only. There is deliberately no block-entity ticker. */
public final class BirdFigurineBlockEntity extends BlockEntity {
    public static final int TOUCH_TICKS = 32;
    private BirdFigurineData data = BirdFigurineData.BLANK;
    private long touchStart = -1;
    private long displayStart = -1;

    public BirdFigurineBlockEntity(BlockPos pos, BlockState state) {
        super(GuaniaoBlockEntityTypes.BIRD_FIGURINE.get(), pos, state);
    }

    public BirdFigurineData data() { return data; }
    public long touchStart() { return touchStart; }
    public long displayStart(){return displayStart;}

    @Override public void onLoad(){super.onLoad();AvianSculptureCollisions.update(this);}
    @Override public void setChanged(){super.setChanged();AvianSculptureCollisions.update(this);}
    @Override public void setRemoved(){AvianSculptureCollisions.remove(this);super.setRemoved();}
    @Override public void onChunkUnloaded(){AvianSculptureCollisions.remove(this);super.onChunkUnloaded();}

    public boolean canEdit(Player player) {
        return level != null && !level.isClientSide && player.level() == level && player.isAlive()
                && !player.isSpectator() && player.mayBuild()
                && player.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64
                && level.getBlockEntity(worldPosition) == this
                && level.mayInteract(player, worldPosition);
    }

    public static List<String> photoChoices(ItemStack photo) {
        if (!photo.is(GuaniaoItems.PHOTOGRAPH.get()) || !PhotographData.hasImage(photo)) return List.of();
        return Arrays.stream(BirdSpecies.values())
                .filter(bird -> bird.entityType() != null && PhotographData.containsBird(photo, bird.entityType()))
                .limit(6).map(BirdSpecies::id).toList();
    }

    public boolean configure(Player player, BirdFigurineData requested) {
        if (!canEdit(player) || data.blank() || requested == null || requested.blank()) return false;
        // A settings packet cannot bypass a name tag.
        if (!requested.name().equals(data.name())) return false;
        requested = new BirdFigurineData(requested.species(),requested.pose(),requested.rotation(),requested.small(),
                data.stone(),requested.animated(),data.ancient(),requested.name(),requested.displayAnimation(),requested.touchAnimation(),
                requested.yawOffset(),requested.pitch(),requested.roll(),requested.speed(),requested.loopDisplay(),requested.size());
        setData(requested);
        return true;
    }

    public void setData(BirdFigurineData value) {
        data = value == null ? BirdFigurineData.BLANK : value;
        touchStart = -1;
        displayStart = level==null?-1:level.getGameTime();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            if (state.getValue(BirdFigurineBlock.STONE) != data.stone() || state.getValue(BirdFigurineBlock.ANCIENT) != data.ancient())
                level.setBlock(worldPosition, state.setValue(BirdFigurineBlock.STONE, data.stone()).setValue(BirdFigurineBlock.ANCIENT,data.ancient()), 3);
            sync();
        } else setChanged();
    }

    public boolean rename(Player player, String name) {
        if (!canEdit(player) || data.blank()) return false;
        BirdFigurineData renamed = data.withName(name);
        if (renamed.name().isEmpty() || renamed.name().equals(data.name())) return false;
        setData(renamed);
        return true;
    }

    public boolean touch() {
        if (level == null || level.isClientSide || data.blank() || !data.animated() || data.touchAnimation().isEmpty()) return false;
        long now = level.getGameTime();
        if (touchStart >= 0 && now - touchStart < touchTicks()) return false;
        touchStart = now;
        sync();
        return true;
    }

    public int touchTicks(){return Math.max(1,(int)Math.ceil(((data.touchAnimation().equals("gesture")?TOUCH_TICKS:
            BirdFigurineAnimations.ticks(data.species(),data.touchAnimation()))+8)/data.speed()));}

    public boolean carve(Player player) {
        if(!data.blank()||!canEdit(player)||!(player.getMainHandItem().getItem() instanceof EdDYON.guaniao.content.fan.FeatherFanItem))return false;
        var birds=BirdSpecies.values();setData(data.withSpecies(birds[level.random.nextInt(birds.length)].id()));
        level.playSound(null,worldPosition,net.minecraft.sounds.SoundEvents.UI_STONECUTTER_TAKE_RESULT,net.minecraft.sounds.SoundSource.BLOCKS,.65F,1.2F);
        if(level instanceof net.minecraft.server.level.ServerLevel server)
            server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.CLAY.defaultBlockState()),worldPosition.getX()+.5,worldPosition.getY()+.3,worldPosition.getZ()+.5,14,.15,.15,.15,.04);
        return true;
    }

    public ItemStack toItem() {
        // Carving belongs to the placed model; harvesting always returns a reusable blank.
        return new ItemStack(GuaniaoItems.BIRD_FIGURINE.get());
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Figurine", data.write());
        tag.putLong("DisplayStart",displayStart);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        data = BirdFigurineData.read(tag.getCompound("Figurine"));
        displayStart=tag.contains("DisplayStart")?tag.getLong("DisplayStart"):-1;
        // Touch is a transient network state, not a saved animation that replays on placement.
        touchStart = tag.contains("TouchStart") ? tag.getLong("TouchStart") : -1;
        AvianSculptureCollisions.update(this);
    }

    @Override public CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata();
        tag.putLong("TouchStart", touchStart);
        return tag;
    }

    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        // Life-size ostriches and spread wings extend beyond the block containing their feet.
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(4 * data.size().ratio());
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) load(packet.getTag());
    }

}
