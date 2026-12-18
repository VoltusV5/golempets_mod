package ru.voltusv.golempets.golem.farmer.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Неизменяемая конфигурация голема-фермера с автоматической валидацией радиуса рабочей зоны.
 *
 * @param zoneRadius   радиус квадратной зоны
 * @param tillSoil     разрешено ли фермеру вспахивать землю в грядки
 * @param allowedCrops набор культур, разрешённых для выращивания
 */
public record FarmerConfig(int zoneRadius, boolean tillSoil, Set<CropType> allowedCrops) {
    public static final int MIN_RADIUS = 2;
    public static final int MAX_RADIUS = 8;
    public static final int DEFAULT_RADIUS = 8;

    public FarmerConfig {
        zoneRadius = Math.clamp(zoneRadius, MIN_RADIUS, MAX_RADIUS);
        allowedCrops = (allowedCrops == null) ? Set.of() : Set.copyOf(allowedCrops);
    }

    /**
     * Создаёт конфигурацию фермера по умолчанию
     *
     * @return стандартная конфигурация фермера
     */
    public static FarmerConfig defaultConfig() {
        return new FarmerConfig(DEFAULT_RADIUS, true, EnumSet.allOf(CropType.class));
    }

    /**
     * Вычисляет длину стороны квадратной рабочей зоны в блоках.
     *
     * @return размер стороны квадрата
     */
    public int sideLength() {
        return this.zoneRadius * 2 + 1;
    }

    /**
     * Упаковывает набор разрешённых культур в битовую маску.
     *
     * @param crops множество разрешённых культур
     * @return целочисленная битовая маска ({@code 0}, если набор пуст; {@code 15}, если разрешены все 4 культуры)
     */
    public static int toBitMask(Set<CropType> crops) {
        if (crops == null || crops.isEmpty()) {
            return 0;
        }
        int mask = 0;
        for (CropType crop : crops) {
            if (crop != null) {
                mask |= (1 << crop.ordinal());
            }
        }
        return mask;
    }

    /**
     * Восстанавливает множество разрешённых культур из битовой маски.
     *
     * @param mask целочисленная битовая маска культур
     * @return изменяемый {@link EnumSet} с культурами, чьи биты установлены в маске
     */
    public static Set<CropType> fromBitMask(int mask) {
        Set<CropType> crops = EnumSet.noneOf(CropType.class);
        for (CropType crop : CropType.values()) {
            if ((mask & (1 << crop.ordinal())) != 0) {
                crops.add(crop);
            }
        }
        return crops;
    }
}
