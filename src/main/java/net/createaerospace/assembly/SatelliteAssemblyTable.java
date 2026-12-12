package net.createaerospace.assembly;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;
import net.createaerospace.CreateAerospace;
import net.createaerospace.Spacecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;

public final class SatelliteAssemblyTable extends KineticBlock implements IBE<SatelliteAssemblyTable.Entity> {
    public static final BooleanProperty ASSEMBLED = BooleanProperty.create("assembled");
    private static final VoxelShape BENCH = Block.box(0, 0, 0, 16, 13, 16);

    public SatelliteAssemblyTable(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(ASSEMBLED, false));
    }

    public static void register(IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) ->
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Spacecraft.SATELLITE_ASSEMBLY_ENTITY.get(),
                (table, side) -> side != null && side.getAxis().isHorizontal() && table.getBlockState().getValue(ASSEMBLED)
                    ? null : table.port(side)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, ASSEMBLED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!AerospaceMemberBlock.fits(context.getLevel(), context.getClickedPos(), true, null)) {
            return null;
        }
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Entity table) {
            table.form();
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!level.isClientSide && !next.is(this)) {
            AerospaceMemberBlock.clear(level, pos, true);
        }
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
        return BENCH;
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.DOWN;
    }

    @Override
    public Class<Entity> getBlockEntityClass() {
        return Entity.class;
    }

    @Override
    public BlockEntityType<Entity> getBlockEntityType() {
        return Spacecraft.SATELLITE_ASSEMBLY_ENTITY.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        var table = getBlockEntity(level, pos);
        if (table == null || !table.accepts(held)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            table.input.insertItem(0, held, false);
            if (!player.hasInfiniteMaterials()) {
                held.shrink(1);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && getBlockEntity(level, pos) instanceof Entity table && !player.isSpectator()) {
            if (player.isShiftKeyDown() && player.getAbilities().mayBuild) {
                table.recover();
            } else if (!table.output.getStackInSlot(0).isEmpty()) {
                player.getInventory().placeItemBackInInventory(table.output.extractItem(0, 1, false));
            } else {
                String status = !state.getValue(ASSEMBLED) ? "assembly_footprint" : !table.clean() ? "assembly_dirty" : Math.abs(table.getSpeed()) < 16
                    ? "assembly_power" : "assembly_progress";
                player.displayClientMessage(Component.translatable("satellite." + CreateAerospace.MOD_ID + "." + status,
                    table.installed.size()), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static final class Entity extends KineticBlockEntity {
        private static final int PART_TICKS = 36;
        private final List<ItemStack> installed = new ArrayList<>();
        private int work;
        private int rate;
        private long syncedAt;

        private final ItemStackHandler input = new ItemStackHandler(1) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return accepts(stack);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return ItemStack.EMPTY;
            }

            @Override
            protected void onContentsChanged(int slot) {
                changed();
            }
        };

        private final ItemStackHandler output = new ItemStackHandler(1) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return false;
            }

            @Override
            protected void onContentsChanged(int slot) {
                changed();
            }
        };

        public Entity(BlockPos pos, BlockState state) {
            super(Spacecraft.SATELLITE_ASSEMBLY_ENTITY.get(), pos, state);
        }

        boolean accepts(ItemStack stack) {
            return !stack.isEmpty() && !isRemoved() && level != null
                && input.getStackInSlot(0).isEmpty() && output.getStackInSlot(0).isEmpty() && !recipes(stack).isEmpty();
        }

        private List<RecipeHolder<SatelliteAssemblyRecipe>> recipes(ItemStack next) {
            var type = Spacecraft.SATELLITE_ASSEMBLY.<RecipeWrapper, SatelliteAssemblyRecipe>getType();
            return level.getRecipeManager().getAllRecipesFor(type).stream()
                .filter(entry -> entry.value().accepts(installed, next)).toList();
        }

        private void form() {
            var state = getBlockState();
            if (!state.getValue(ASSEMBLED) && AerospaceMemberBlock.fits(level, worldPosition, true, null)) {
                AerospaceMemberBlock.form(level, worldPosition, true, null);
                level.setBlock(worldPosition, state.setValue(ASSEMBLED, true), Block.UPDATE_ALL);
                level.invalidateCapabilities(worldPosition);
            }
        }

        net.neoforged.neoforge.items.IItemHandler port(Direction face) {
            return face == Direction.DOWN ? null
                : face == getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) ? output : input;
        }

        private boolean clean() {
            if (!getBlockState().getValue(ASSEMBLED)) {
                return false;
            }
            var workArea = new BlockPos[45];
            int index = 0;
            for (var pos : BlockPos.betweenClosed(worldPosition.offset(-1, 0, -1), worldPosition.offset(1, 4, 1))) {
                if (pos.getY() > worldPosition.getY() && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                    return false;
                }
                workArea[index++] = pos.immutable();
            }
            return !Spacecraft.frontierScience() || net.createaerospace.compat.cfs.CfsCleanroom.isClean(level, workArea);
        }

        @Override
        public float calculateStressApplied() {
            return lastStressApplied = 12;
        }

        @Override
        public void tick() {
            super.tick();
            if (level.isClientSide) {
                return;
            }
            if (!getBlockState().getValue(ASSEMBLED) && (level.getGameTime() + worldPosition.asLong()) % 20 == 0) {
                form();
            }
            var pending = input.getStackInSlot(0);
            float rpm = Math.abs(getSpeed());
            int nextRate = !pending.isEmpty() && rpm >= 16 && clean()
                ? Mth.clamp((int) rpm / 16, 1, 4) : 0;
            if (rate != nextRate) {
                rate = nextRate;
                changed();
            }
            if (rate == 0) {
                return;
            }
            work = Math.min(PART_TICKS, work + rate);
            setChanged();
            if (work == PART_TICKS) {
                install(pending);
            }
        }

        private void install(ItemStack part) {
            var candidates = recipes(part);
            var complete = candidates.stream().filter(entry -> entry.value().getIngredients().size() == installed.size() + 1)
                .min(Comparator.comparing(RecipeHolder::id));
            var result = complete.map(entry -> entry.value().getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY);
            work = 0;
            rate = 0;
            if (candidates.isEmpty() || complete.isPresent() && result.isEmpty()) {
                drop(part);
            } else if (!result.isEmpty()) {
                installed.clear();
                output.setStackInSlot(0, result.copy());
            } else {
                installed.add(part.copy());
            }
            input.setStackInSlot(0, ItemStack.EMPTY);
        }

        void recover() {
            for (var item : installed) {
                drop(item);
            }
            installed.clear();
            drop(input.getStackInSlot(0));
            work = 0;
            rate = 0;
            input.setStackInSlot(0, ItemStack.EMPTY);
        }

        @Override
        public void destroy() {
            if (level != null && !level.isClientSide) {
                recover();
                drop(output.extractItem(0, 1, false));
            }
            super.destroy();
        }

        private void drop(ItemStack item) {
            if (!item.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), item);
            }
        }

        private void changed() {
            setChanged();
            if (level != null && !level.isClientSide) {
                sendData();
            }
        }

        public ItemStack display() {
            return output.getStackInSlot(0);
        }

        public ItemStack part() {
            return input.getStackInSlot(0);
        }

        public ItemStack electronics() {
            return installed.size() > 1 ? installed.get(1) : ItemStack.EMPTY;
        }

        public int stage() {
            return installed.size();
        }

        public float work(float partialTick, long tick) {
            long delta = Math.max(0, tick - syncedAt);
            return Mth.clamp((work + (delta + partialTick) * rate) / PART_TICKS, 0, 1);
        }

        public void ponderStep(ItemStack pending, int completed, int speed, long sceneTick) {
            installed.clear();
            output.setStackInSlot(0, completed == 5 ? Spacecraft.GPS_SATELLITE.toStack() : ItemStack.EMPTY);
            for (int i = 0; i < completed; i++) {
                installed.add(new ItemStack(net.minecraft.world.item.Items.COMPARATOR));
            }
            input.setStackInSlot(0, pending);
            work = 0;
            rate = speed;
            syncedAt = sceneTick;
        }

        @Override
        protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
            super.write(tag, registries, clientPacket);
            var parts = new ListTag();
            for (var item : installed) {
                parts.add(item.save(registries));
            }
            tag.put("Installed", parts);
            tag.put("Input", input.serializeNBT(registries));
            tag.put("Output", output.serializeNBT(registries));
            tag.putInt("Work", work);
            if (clientPacket) {
                tag.putInt("Rate", rate);
                tag.putLong("WorkTick", level.getGameTime());
            }
        }

        @Override
        protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
            super.read(tag, registries, clientPacket);
            installed.clear();
            for (var part : tag.getList("Installed", Tag.TAG_COMPOUND)) {
                ItemStack.parse(registries, part).ifPresent(installed::add);
            }
            if (tag.contains("Input", Tag.TAG_COMPOUND)) {
                input.deserializeNBT(registries, tag.getCompound("Input"));
            }
            if (tag.contains("Output", Tag.TAG_COMPOUND)) {
                output.deserializeNBT(registries, tag.getCompound("Output"));
            }
            work = Mth.clamp(tag.getInt("Work"), 0, PART_TICKS);
            rate = clientPacket ? tag.getInt("Rate") : 0;
            syncedAt = tag.getLong("WorkTick");
        }
    }
}
