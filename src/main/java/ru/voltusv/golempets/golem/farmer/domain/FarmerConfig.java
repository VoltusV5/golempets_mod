package ru.voltusv.golempets.golem.farmer.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Неизменяемая конфигурация голема-фермера с автоматической валидацией радиуса рабочей зоны (чистый доменный слой).
 *
 * @param zoneRadius   радиус квадратной зоны от канонической клетки сундука ({@value #MIN_RADIUS}..{@value #MAX_RADIUS})
 * @param tillSoil     разрешено ли фермеру самостоятельно вспахивать землю в грядки
 * @param allowedCrops набор культур, разрешённых для выращивания
 */
public record FarmerConfig(int zoneRadius, boolean tillSoil, Set<CropType> allowedCrops) {
    /** Минимальный радиус зоны (соответствует квадрату 5×5). */
    public static final int MIN_RADIUS = 2;
    /** Максимальный радиус зоны (соответствует квадрату 17×17). */
    public static final int MAX_RADIUS = 8;
    /** Радиус зоны по умолчанию (квадрат 17×17). */
    public static final int DEFAULT_RADIUS = 8;

    public FarmerConfig {
        zoneRadius = Math.clamp(zoneRadius, MIN_RADIUS, MAX_RADIUS);
        allowedCrops = (allowedCrops == null) ? Set.of() : Set.copyOf(allowedCrops);
    }

    /**
     * Создаёт конфигурацию фермера по умолчанию: радиус 8 (17×17), вспахивание включено, разрешены все 4 культуры.
     *
     * @return стандартная конфигурация фермера
     */
    public static FarmerConfig defaultConfig() {
        return new FarmerConfig(DEFAULT_RADIUS, true, EnumSet.allOf(CropType.class));
    }

    /**
     * Вычисляет длину стороны квадратной рабочей зоны в блоках (от 5 до 17 с шагом 2).
     *
     * @return размер стороны квадрата ({@code zoneRadius * 2 + 1})
     */
    public int sideLength() {
        return this.zoneRadius * 2 + 1;
    }
}
