package net.createaerospace.assembly;

import com.mojang.serialization.MapCodec;
import net.createaerospace.Spacecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SatelliteBlock extends BaseEntityBlock {
    private static final int PANEL_TICKS = 30;
    public static final BooleanProperty FULL_SIZE = BooleanProperty.create("full_size");
    private static final VoxelShape BODY = Block.box(1, 0, 1, 15, 15, 15);
    private final boolean relay;

    public SatelliteBlock(Properties properties, boolean relay) {
        super(properties);
        this.relay = relay;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
            .setValue(BlockStateProperties.OPEN, false).setValue(FULL_SIZE, false));
    }

    @Override
    protected MapCodec<SatelliteBlock> codec() {
        return simpleCodec(properties -> new SatelliteBlock(properties, relay));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.OPEN, FULL_SIZE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!AerospaceMemberBlock.fits(context.getLevel(), context.getClickedPos(), false, SpacecraftDimensions.of(relay))) {
            return null;
        }
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Entity satellite) {
            satellite.upgrade();
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!level.isClientSide && !next.is(this)) {
            AerospaceMemberBlock.clear(level, pos, false);
        }
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || state.getValue(FULL_SIZE) ? null : createTickerHelper(type, Spacecraft.SATELLITE_ENTITY.get(),
            (world, pos, ignored, satellite) -> {
                if ((world.getGameTime() + pos.asLong()) % 20 == 0) {
                    satellite.upgrade();
                }
            });
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FULL_SIZE) ? AerospaceMemberBlock.bodyShape(SpacecraftDimensions.of(relay), 0, 0, 0) : BODY;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSpectator() || !player.getAbilities().mayBuild || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Entity satellite) {
            if (!satellite.toggle()) {
                player.displayClientMessage(Component.translatable("satellite.create_aerospace_engineering.panels_obstructed"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static final class Entity extends BlockEntity {
        private float from;
        private long started = Long.MIN_VALUE;

        public Entity(BlockPos pos, BlockState state) {
            super(Spacecraft.SATELLITE_ENTITY.get(), pos, state);
        }

        public boolean relay() {
            return ((SatelliteBlock) getBlockState().getBlock()).relay;
        }

        private boolean upgrade() {
            var state = getBlockState();
            if (state.getValue(FULL_SIZE)) {
                return true;
            }
            var dimensions = SpacecraftDimensions.of(relay());
            if (!AerospaceMemberBlock.fits(level, worldPosition, false, dimensions)) {
                return false;
            }
            AerospaceMemberBlock.form(level, worldPosition, false, dimensions);
            if (state.getValue(BlockStateProperties.OPEN) && !clear(state.getValue(BlockStateProperties.HORIZONTAL_FACING))) {
                from = 0;
                started = Long.MIN_VALUE;
                state = state.setValue(BlockStateProperties.OPEN, false);
            }
            level.setBlock(worldPosition, state.setValue(FULL_SIZE, true), Block.UPDATE_ALL);
            setChanged();
            return true;
        }

        public float panels(float partialTick) {
            return panels(partialTick, level == null ? 0 : level.getGameTime());
        }

        public float panels(float partialTick, long tick) {
            float target = getBlockState().getValue(BlockStateProperties.OPEN) ? 1 : 0;
            if (started == Long.MIN_VALUE || level == null) {
                return target;
            }
            return Mth.lerp(Mth.clamp((tick - started + partialTick) / PANEL_TICKS, 0, 1), from, target);
        }

        public boolean toggle() {
            if (level == null || level.isClientSide) {
                return false;
            }
            if (!upgrade()) {
                return false;
            }
            var state = getBlockState();
            boolean deployed = state.getValue(BlockStateProperties.OPEN);
            if (!deployed && !clear(state.getValue(BlockStateProperties.HORIZONTAL_FACING))) {
                return false;
            }
            from = panels(0);
            started = level.getGameTime();
            level.setBlock(worldPosition, state.setValue(BlockStateProperties.OPEN, !deployed), Block.UPDATE_ALL);
            setChanged();
            level.sendBlockUpdated(worldPosition, state, getBlockState(), Block.UPDATE_CLIENTS);
            level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, .4f, deployed ? .8f : 1.15f);
            return true;
        }

        public void previewMotion(float previous, long sceneTick) {
            from = previous;
            started = sceneTick;
        }

        private boolean clear(Direction facing) {
            var dimensions = SpacecraftDimensions.of(relay());
            int wing = (int) Math.ceil(dimensions.span() / 2 - .5);
            int wingDepth = (int) Math.ceil(dimensions.panelDepth() / 2 - .5);
            int low = (int) Math.floor(dimensions.hingeHeight() - .24);
            int high = (int) Math.floor(dimensions.stowedHeight());
            if (!clearVolume(facing, -wing, wing, -wingDepth, wingDepth, low, high)) {
                return false;
            }
            if (dimensions.relay()) {
                int dish = (int) Math.ceil(dimensions.reflectorDiameter() / 2 - .5);
                int reach = (int) Math.ceil(dimensions.reflectorOffset() + dimensions.reflectorDiameter() / 2 - .5);
                int inner = (int) Math.floor(dimensions.reflectorOffset() - dimensions.reflectorDiameter() / 2);
                return clearVolume(facing, -dish, dish, inner, reach, 1, 4)
                    && clearVolume(facing, -dish, dish, -reach, -inner, 1, 4);
            }
            return true;
        }

        private boolean clearVolume(Direction facing, int left, int right, int front, int back, int low, int high) {
            var side = facing.getClockWise();
            for (int x = left; x <= right; x++) {
                for (int z = front; z <= back; z++) {
                    for (int y = low; y <= high; y++) {
                        var pos = worldPosition.relative(side, x).relative(facing, z).above(y);
                        if (pos.equals(worldPosition)) {
                            continue;
                        }
                        if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
                            return false;
                        }
                        var state = level.getBlockState(pos);
                        if (!AerospaceMemberBlock.owned(pos, state, worldPosition, false)
                                && !state.getCollisionShape(level, pos).isEmpty()) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            var tag = new CompoundTag();
            saveAdditional(tag, registries);
            return tag;
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putFloat("PanelsFrom", from);
            tag.putLong("PanelsStarted", started);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            from = Mth.clamp(tag.getFloat("PanelsFrom"), 0, 1);
            started = tag.contains("PanelsStarted") ? tag.getLong("PanelsStarted") : Long.MIN_VALUE;
        }
    }
}
