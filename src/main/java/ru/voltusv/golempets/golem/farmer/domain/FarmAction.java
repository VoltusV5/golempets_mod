package ru.voltusv.golempets.golem.farmer.domain;

import ru.voltusv.golempets.storage.BlockCoords;

/**
 * Решение планировщика {@link FarmPlanner} о следующем шаге голема-фермера (чистый доменный слой).
 *
 * @param type      тип выбранного действия
 * @param targetPos целевая клетка грядки/земли (либо {@code null} для действий с сундуком и отдыха)
 * @param crop      выбранная культура (для посадки и пополнения семян, иначе {@code null})
 */
public record FarmAction(
    FarmActionType type,
    BlockCoords targetPos,
    CropType crop
) {
    public static FarmAction deposit() {
        return new FarmAction(FarmActionType.DEPOSIT, null, null);
    }

    public static FarmAction restockSeeds(CropType crop) {
        return new FarmAction(FarmActionType.RESTOCK_SEEDS, null, crop);
    }

    public static FarmAction harvest(BlockCoords pos) {
        return new FarmAction(FarmActionType.HARVEST, pos, null);
    }

    public static FarmAction plant(BlockCoords pos, CropType crop) {
        return new FarmAction(FarmActionType.PLANT, pos, crop);
    }

    public static FarmAction till(BlockCoords pos) {
        return new FarmAction(FarmActionType.TILL, pos, null);
    }

    public static FarmAction noSeeds() {
        return new FarmAction(FarmActionType.NO_SEEDS, null, null);
    }

    public static FarmAction rest() {
        return new FarmAction(FarmActionType.REST, null, null);
    }
}
