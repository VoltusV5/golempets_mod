package ru.voltusv.golempets.golem.farmer.domain;

import ru.voltusv.golempets.storage.BlockCoords;

/**
 * Границы квадратной рабочей зоны фермера на фиксированной высоте грядок (чистый доменный слой).
 *
 * @param minX минимальная координата X (включительно)
 * @param maxX максимальная координата X (включительно)
 * @param minZ минимальная координата Z (включительно)
 * @param maxZ максимальная координата Z (включительно)
 * @param y    высота слоя почвы/грядок ({@code storage.y - 1})
 */
public record ZoneBounds(int minX, int maxX, int minZ, int maxZ, int y) {
    /**
     * Проверяет, попадает ли координата блока внутрь границ рабочей зоны на нужном уровне высоты.
     *
     * @param pos проверяемые координаты блока
     * @return {@code true}, если блок лежит внутри зоны
     */
    public boolean contains(BlockCoords pos) {
        if (pos == null) {
            return false;
        }
        return pos.y() == this.y
                && this.minX <= pos.x()
                && pos.x() <= this.maxX
                && this.minZ <= pos.z()
                && pos.z() <= this.maxZ;
    }
}
