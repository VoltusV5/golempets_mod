package ru.voltusv.golempets.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/**
 * Утилита канонизации координат хранилищ и конвертации между {@link BlockPos} и {@link BlockCoords}.
 * Гарантирует, что обе половины двойного сундука всегда приводятся к единой координате.
 */
public class CanonicalBlockPos {
    
    /**
     * Возвращает каноническую позицию контейнера: для двойного сундука — минимальную из координат двух половин,
     * для одиночного сундука или бочки — исходную позицию.
     *
     * @param level мир, в котором расположен блок
     * @param pos   исходные координаты блока
     * @return канонические координаты хранилища
     */
    public static BlockPos of(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);

        if (state.getBlock() instanceof ChestBlock 
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos otherPos = pos.relative(ChestBlock.getConnectedDirection(state));
            return pos.compareTo(otherPos) < 0 ? pos : otherPos;
        }
        return pos;
    }

    /**
     * Преобразует {@link BlockPos} Minecraft в чистый доменный тип {@link BlockCoords}.
     *
     * @param pos координаты блока Minecraft
     * @return доменные координаты блока
     */
    public static BlockCoords toBlockCoords(BlockPos pos) {
        return new BlockCoords(pos.getX(), pos.getY(), pos.getZ());
    }

    /**
     * Преобразует доменный тип {@link BlockCoords} в {@link BlockPos} Minecraft.
     *
     * @param coords доменные координаты блока
     * @return координаты блока Minecraft
     */
    public static BlockPos toBlockPos(BlockCoords coords) {
        return new BlockPos(coords.x(), coords.y(), coords.z());
    }
}
