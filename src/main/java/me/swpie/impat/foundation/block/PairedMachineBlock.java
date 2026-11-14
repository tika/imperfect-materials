package me.swpie.impat.foundation.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

abstract class PairedMachineBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty EXTENSION = BooleanProperty.create("extension");

    PairedMachineBlock(Properties properties) {
        super(properties);
    }

    abstract @Nullable Direction extensionDirection(BlockState state);

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        Direction direction = extensionDirection(state);
        if (direction != null) {
            BlockPos extension = context.getClickedPos().relative(direction);
            Level level = context.getLevel();
            if (level.isOutsideBuildHeight(extension) || !level.getWorldBorder().isWithinBounds(extension)
                    || !level.getBlockState(extension).canBeReplaced(context)) {
                return null;
            }
        }
        return state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        Direction direction = extensionDirection(state);
        if (direction != null && !level.isClientSide()) {
            level.setBlockAndUpdate(pos.relative(direction), state.setValue(EXTENSION, true));
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        Direction direction = extensionDirection(state);
        if (direction != null) {
            boolean extension = state.getValue(EXTENSION);
            BlockPos otherPos = pos.relative(extension ? direction.getOpposite() : direction);
            BlockState other = level.getBlockState(otherPos);
            if (other.is(this) && other.getValue(EXTENSION) != extension && other.getValue(FACING) == state.getValue(FACING)) {
                level.setBlockAndUpdate(otherPos, Blocks.AIR.defaultBlockState());
            }
        }
    }

    boolean hasExtension(Level level, BlockPos pos, BlockState state) {
        Direction direction = extensionDirection(state);
        if (direction == null) return true;
        BlockState other = level.getBlockState(pos.relative(direction));
        return other.is(this) && other.getValue(EXTENSION) && other.getValue(FACING) == state.getValue(FACING);
    }

    BlockPos controllerPos(BlockPos pos, BlockState state) {
        return state.getValue(EXTENSION) ? pos.relative(extensionDirection(state).getOpposite()) : pos;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
}
