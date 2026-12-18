package ru.voltusv.golempets.golem.farmer.domain;

import ru.voltusv.golempets.storage.BlockCoords;

/**
 * Решение планировщика {@link FarmPlanner} о следующем шаге голема-фермера.
 *
 * @param type      тип выбранного действия
 * @param targetPos целевая клетка грядки/земли (либо {@code null} для действий с сундуком и отдыха)
 * @param crop      выбранная культура
 */
public record FarmAction(FarmActionType type, BlockCoords targetPos, CropType crop) {
    /**
     * Создаёт действие выгрузки излишков урожая в привязанное хранилище.
     *
     * @return действие {@link FarmActionType#DEPOSIT}
     */
    public static FarmAction deposit() {
        return new FarmAction(FarmActionType.DEPOSIT, null, null);
    }

    /**
     * Создаёт действие пополнения семян указанной культуры из хранилища.
     *
     * @param crop культура, семена которой нужно забрать
     * @return действие {@link FarmActionType#RESTOCK_SEEDS}
     */
    public static FarmAction restockSeeds(CropType crop) {
        return new FarmAction(FarmActionType.RESTOCK_SEEDS, null, crop);
    }

    /**
     * Создаёт действие сбора спелого урожая на указанной клетке.
     *
     * @param pos координаты грядки под спелым растением
     * @return действие {@link FarmActionType#HARVEST}
     */
    public static FarmAction harvest(BlockCoords pos) {
        return new FarmAction(FarmActionType.HARVEST, pos, null);
    }

    /**
     * Создаёт действие посадки указанной культуры на пустую грядку.
     *
     * @param pos  координаты пустой грядки
     * @param crop культура для посадки
     * @return действие {@link FarmActionType#PLANT}
     */
    public static FarmAction plant(BlockCoords pos, CropType crop) {
        return new FarmAction(FarmActionType.PLANT, pos, crop);
    }

    /**
     * Создаёт действие вспахивания подходящего блока земли.
     *
     * @param pos координаты блока земли/дёрна/тропинки
     * @return действие {@link FarmActionType#TILL}
     */
    public static FarmAction till(BlockCoords pos) {
        return new FarmAction(FarmActionType.TILL, pos, null);
    }

    /**
     * Создаёт сигнал об отсутствии семян для разрешённых культур.
     *
     * @return действие {@link FarmActionType#NO_SEEDS}
     */
    public static FarmAction noSeeds() {
        return new FarmAction(FarmActionType.NO_SEEDS, null, null);
    }

    /**
     * Создаёт действие перехода в режим отдыха у хранилища.
     *
     * @return действие {@link FarmActionType#REST}
     */
    public static FarmAction rest() {
        return new FarmAction(FarmActionType.REST, null, null);
    }
}
