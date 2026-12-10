package ru.voltusv.golempets.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

public class CanonicalBlockPos {
    
    public static BlockPos of(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);

        if (state.getBlock() instanceof ChestBlock 
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos otherPos = pos.relative(ChestBlock.getConnectedDirection(state));
            return pos.compareTo(otherPos) < 0 ? pos : otherPos;
        }
        return pos;
    }

    public static BlockCoords toBlockCoords(BlockPos pos) {
        return new BlockCoords(pos.getX(), pos.getY(), pos.getZ());
    }

    public static BlockPos toBlockPos(BlockCoords coords) {
        return new BlockPos(coords.x(), coords.y(), coords.z());
    }
}
