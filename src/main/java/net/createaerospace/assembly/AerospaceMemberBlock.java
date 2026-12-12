package net.createaerospace.assembly;

import net.createaerospace.Spacecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public final class AerospaceMemberBlock extends Block {
    private static final IntegerProperty X = IntegerProperty.create("member_x", 0, 2);
    private static final IntegerProperty Y = IntegerProperty.create("member_y", 0, 2);
    private static final IntegerProperty Z = IntegerProperty.create("member_z", 0, 2);
    private static final BooleanProperty TABLE = BooleanProperty.create("table");
    private static final BooleanProperty RELAY = BooleanProperty.create("relay");

    public AerospaceMemberBlock(Properties properties) {
        super(properties);
    }

    public static void register(IEventBus bus) {
        bus.addListener((RegisterCapabilitiesEvent event) ->
            event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, face) -> {
                if (!state.getValue(TABLE) || face == null || face == Direction.DOWN) {
                    return null;
                }
                var anchor = anchor(pos, state);
                if (!level.hasChunkAt(anchor) || face.getAxis().isHorizontal() && !pos.subtract(anchor).equals(
                        BlockPos.ZERO.relative(face))) {
                    return null;
                }
                return level.getBlockEntity(anchor) instanceof SatelliteAssemblyTable.Entity table ? table.port(face) : null;
            }, Spacecraft.AEROSPACE_MEMBER.get()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(X, Y, Z, TABLE, RELAY);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(TABLE)) {
            return Block.box(0, 0, 0, 16, 13, 16);
        }
        return bodyShape(SpacecraftDimensions.of(state.getValue(RELAY)), state.getValue(X) - 1,
            state.getValue(Y), state.getValue(Z) - 1);
    }

    static VoxelShape bodyShape(SpacecraftDimensions dimensions, int x, int y, int z) {
        double halfX = dimensions.width() / 2;
        double halfZ = dimensions.depth() / 2;
        return Shapes.create(Math.max(0, .5 - halfX - x), 0, Math.max(0, .5 - halfZ - z),
            Math.min(1, .5 + halfX - x), Math.min(1, dimensions.height() - y), Math.min(1, .5 + halfZ - z));
    }

    private static BlockPos anchor(BlockPos pos, BlockState state) {
        return pos.offset(1 - state.getValue(X), -state.getValue(Y), 1 - state.getValue(Z));
    }

    static boolean owned(BlockPos member, BlockState state, BlockPos anchor, boolean table) {
        return state.is(Spacecraft.AEROSPACE_MEMBER.get()) && state.getValue(TABLE) == table && anchor(member, state).equals(anchor);
    }

    static boolean fits(Level level, BlockPos anchor, boolean table, SpacecraftDimensions dimensions) {
        int levels = table ? 1 : dimensions.bodyLevels();
        for (var pos : BlockPos.betweenClosed(anchor.offset(-1, 0, -1), anchor.offset(1, levels - 1, 1))) {
            if (!pos.equals(anchor) && (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos)
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || !owned(pos, level.getBlockState(pos), anchor, table)
                        && (!level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()))) {
                return false;
            }
        }
        return true;
    }

    static void form(Level level, BlockPos anchor, boolean table, SpacecraftDimensions dimensions) {
        int levels = table ? 1 : dimensions.bodyLevels();
        var state = Spacecraft.AEROSPACE_MEMBER.get().defaultBlockState().setValue(TABLE, table)
            .setValue(RELAY, !table && dimensions.relay());
        for (var pos : BlockPos.betweenClosed(anchor.offset(-1, 0, -1), anchor.offset(1, levels - 1, 1))) {
            if (!pos.equals(anchor) && !owned(pos, level.getBlockState(pos), anchor, table)) {
                var offset = pos.subtract(anchor);
                level.setBlock(pos, state.setValue(X, offset.getX() + 1).setValue(Y, offset.getY())
                    .setValue(Z, offset.getZ() + 1), Block.UPDATE_ALL);
            }
        }
    }

    static void clear(Level level, BlockPos anchor, boolean table) {
        for (var pos : BlockPos.betweenClosed(anchor.offset(-1, 0, -1), anchor.offset(1, table ? 0 : 2, 1))) {
            if (!pos.equals(anchor) && owned(pos, level.getBlockState(pos), anchor, table)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!level.isClientSide && !state.is(next.getBlock())) {
            var anchor = anchor(pos, state);
            var owner = level.getBlockState(anchor);
            if (state.getValue(TABLE) ? owner.is(Spacecraft.SATELLITE_ASSEMBLY_TABLE.get()) : owner.getBlock() instanceof SatelliteBlock) {
                level.destroyBlock(anchor, true);
            }
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(level.getBlockState(anchor(pos, state)).getBlock());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        var anchor = anchor(pos, state);
        return level.mayInteract(player, anchor)
            ? level.getBlockState(anchor).useItemOn(held, level, player, hand, hit.withPosition(anchor))
            : ItemInteractionResult.FAIL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var anchor = anchor(pos, state);
        return level.mayInteract(player, anchor) ? level.getBlockState(anchor).useWithoutItem(level, player, hit.withPosition(anchor))
            : InteractionResult.FAIL;
    }
}
