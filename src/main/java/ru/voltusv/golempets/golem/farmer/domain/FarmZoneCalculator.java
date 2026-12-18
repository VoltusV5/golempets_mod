package ru.voltusv.golempets.golem.farmer.domain;

import java.util.Objects;
import ru.voltusv.golempets.storage.BlockCoords;

/**
 * Калькулятор границ квадратной рабочей зоны голема-фермера вокруг сундука.
 */
public class FarmZoneCalculator {
    private FarmZoneCalculator() {}

    /**
     * Вычисляет границы рабочей зоны фермера
     *
     * @param anchor канонические координаты привязанного хранилища
     * @param radius радиус зоны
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
