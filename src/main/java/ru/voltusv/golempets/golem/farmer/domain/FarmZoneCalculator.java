package ru.voltusv.golempets.golem.farmer.domain;

import java.util.Objects;
import ru.voltusv.golempets.storage.BlockCoords;

/**
 * Калькулятор границ квадратной рабочей зоны голема-фермера вокруг канонического сундука (чистый доменный слой).
 */
public class FarmZoneCalculator {
    private FarmZoneCalculator() {}

    /**
     * Вычисляет симметричные границы рабочей зоны фермера на высоте на 1 блок ниже привязанного хранилища.
     *
     * @param anchor канонические координаты привязанного хранилища
     * @param radius радиус зоны (автоматически ограничивается диапазоном {@code 2..8})
     * @return границы рабочей зоны {@link ZoneBounds}
     */
    public static ZoneBounds computeBounds(BlockCoords anchor, int radius) {
        Objects.requireNonNull(anchor, "anchor");

        int r = Math.clamp(radius, FarmerConfig.MIN_RADIUS, FarmerConfig.MAX_RADIUS);
        int groundY = anchor.y() - 1;
        return new ZoneBounds(anchor.x() - r, anchor.x() + r, anchor.z() - r, anchor.z() + r, groundY);
    }

    /**
     * Проверяет, находится ли указанная клетка внутри вычисленных границ рабочей зоны.
     *
     * @param pos    координаты проверяемой клетки
     * @param bounds границы рабочей зоны
     * @return {@code true}, если клетка лежит внутри границ
     */
    public static boolean isInside(BlockCoords pos, ZoneBounds bounds) {
        return bounds != null && bounds.contains(pos);
    }
}
