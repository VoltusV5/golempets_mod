package ru.voltusv.golempets.golem.farmer.domain;

import ru.voltusv.golempets.storage.BlockCoords;

/**
 * Снимок одной клетки рабочей зоны фермера для планировщика без зависимостей от Minecraft (чистый доменный слой).
 *
 * @param pos  координаты клетки почвы ({@code y = storage.y - 1})
 * @param kind классифицированное состояние клетки
 * @param crop растущая на клетке культура (либо {@code null}, если на клетке нет посевов)
 */
public record FarmCell(
    BlockCoords pos,
    FarmCellKind kind,
    CropType crop
) {

}