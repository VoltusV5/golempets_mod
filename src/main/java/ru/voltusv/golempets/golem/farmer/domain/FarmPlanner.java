package ru.voltusv.golempets.golem.farmer.domain;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import ru.voltusv.golempets.storage.BlockCoords;
import ru.voltusv.golempets.storage.ItemStackView;

/**
 * Чистый доменный планировщик действий голема-фермера (без зависимостей от {@code net.minecraft.*}).
 * Выбирает приоритетное действие по снимку участка, балансирует 4 культуры и рассчитывает посадочный остаток при выгрузке.
 */
public final class FarmPlanner {
    /** Минимальный запас семян каждой разрешённой культуры, оставляемый в инвентаре голема при выгрузке. */
    public static final int MIN_SEED_RESERVE = 8;

    private FarmPlanner() {}

    /**
     * Выбирает разрешённую культуру с наименьшим количеством уже посаженных грядок, для которой доступны семена.
     * При равенстве числа грядок используется стабильный порядок {@link CropType#ordinal()}.
     *
     * @param plantedCounts  текущее количество растущих и спелых грядок по культурам
     * @param allowedCrops   множество разрешённых культур из конфигурации
     * @param availableSeeds доступное количество семян по культурам
     * @return выбранная культура либо {@link Optional#empty()}, если подходящих семян нет
     */
    public static Optional<CropType> chooseBalancedCrop(
            Map<CropType, Integer> plantedCounts, Set<CropType> allowedCrops, Map<CropType, Integer> availableSeeds) {
        if (allowedCrops == null || allowedCrops.isEmpty() || availableSeeds == null) {
            return Optional.empty();
        }

        CropType bestCrop = null;
        int minPlanted = Integer.MAX_VALUE;

        for (CropType crop : allowedCrops) {
            if (availableSeeds.getOrDefault(crop, 0) <= 0) {
                continue;
            }

            int planted;
            if (plantedCounts == null) {
                planted = 0;
            } else {
                planted = plantedCounts.getOrDefault(crop, 0);
            }

            if (bestCrop == null
                    || planted < minPlanted
                    || (planted == minPlanted && crop.ordinal() < bestCrop.ordinal())) {
                bestCrop = crop;
                minPlanted = planted;
            }
        }
        return Optional.ofNullable(bestCrop);
    }

    /**
     * Рассчитывает, сколько предметов из указанной стопки можно выгрузить в сундук,
     * сохраняя {@link #MIN_SEED_RESERVE} для семян разрешённых культур (включая морковь и картофель).
     *
     * @param stack                           проверяемая стопка в слоте инвентаря голема
     * @param totalCountOfThisItemInInventory суммарное количество этого предмета во всём инвентаре голема
     * @param config                          текущая конфигурация фермера
     * @return количество предметов для выгрузки ({@code 0}, если выгружать нечего)
     */
    public static int computeDepositAmount(
            ItemStackView stack, int totalCountOfThisItemInInventory, FarmerConfig config) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }

        if (!isAllowedSeed(stack.itemId(), config)) {
            return stack.count();
        }

        int excess = totalCountOfThisItemInInventory - MIN_SEED_RESERVE;
        if (excess <= 0) {
            return 0;
        }

        return Math.min(stack.count(), excess);
    }

    private static boolean isAllowedSeed(String itemId, FarmerConfig config) {
        if (config == null || config.allowedCrops() == null) {
            return false;
        }

        for (CropType crop : config.allowedCrops()) {
            if (crop.getSeedItemId().equals(itemId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Определяет следующее оптимальное действие фермера по снимку грядок, инвентарю и семенам в сундуке.
     *
     * @param grid           снимок клеток рабочей зоны
     * @param config         настройки фермера
     * @param golemInventory текущее содержимое 6 слотов голема
     * @param chestSeeds     количество семян по культурам в привязанном хранилище
     * @param golemPos       текущие координаты голема для выбора ближайшей цели
     * @return запланированное действие {@link FarmAction}
     */
    public static FarmAction selectNextAction(
            List<FarmCell> grid,
            FarmerConfig config,
            List<ItemStackView> golemInventory,
            Map<CropType, Integer> chestSeeds,
            BlockCoords golemPos) {
        FarmerConfig safeConfig;
        if (config != null) {
            safeConfig = config;
        } else {
            safeConfig = FarmerConfig.defaultConfig();
        }

        List<FarmCell> safeGrid;
        if (grid != null) {
            safeGrid = grid;
        } else {
            safeGrid = List.of();
        }

        List<ItemStackView> safeInventory;
        if (golemInventory != null) {
            safeInventory = golemInventory;
        } else {
            safeInventory = List.of();
        }

        // 1. Подсчитываем содержимое рюкзака голема
        Map<String, Integer> totalCountsById = new HashMap<>();
        int occupiedSlots = 0;

        for (ItemStackView stack : safeInventory) {
            if (stack != null && !stack.isEmpty()) {
                occupiedSlots++;
                totalCountsById.merge(stack.itemId(), stack.count(), Integer::sum);
            }
        }

        // Сколько семян каждой культуры есть у голема
        Map<CropType, Integer> golemSeeds = new EnumMap<>(CropType.class);
        Map<CropType, Integer> totalSeeds = new EnumMap<>(CropType.class);
        for (CropType crop : CropType.values()) {
            int inGolem = totalCountsById.getOrDefault(crop.getSeedItemId(), 0);
            int inChest = 0;
            if (chestSeeds != null) {
                inChest = chestSeeds.getOrDefault(crop, 0);
            }
            golemSeeds.put(crop, inGolem);
            totalSeeds.put(crop, inGolem + inChest);
        }

        // Проверяем, есть ли в рюкзаке хотя бы один предмет на выгрузку сверх резерва
        boolean hasDepositableItems = false;
        for (ItemStackView stack : safeInventory) {
            if (stack != null && !stack.isEmpty()) {
                int totalOfItem = totalCountsById.getOrDefault(stack.itemId(), 0);
                if (computeDepositAmount(stack, totalOfItem, safeConfig) > 0) {
                    hasDepositableItems = true;
                    break;
                }
            }
        }

        // Приоритет 1: Срочная выгрузка, если занято 5 и более слотов
        if (occupiedSlots >= 5 && hasDepositableItems) {
            return FarmAction.deposit();
        }

        // Приоритет 2: Сбор ближайшего спелого урожая
        Optional<BlockCoords> nearestMature = findNearestCell(safeGrid, FarmCellKind.MATURE_CROP, golemPos);
        if (nearestMature.isPresent()) {
            return FarmAction.harvest(nearestMature.get());
        }

        // Приоритет 3: Посадка на ближайшую пустую грядку с балансировкой культур
        if (!safeConfig.allowedCrops().isEmpty()) {
            Optional<BlockCoords> nearestEmpty = findNearestCell(safeGrid, FarmCellKind.EMPTY_FARMLAND, golemPos);
            if (nearestEmpty.isPresent()) {
                Map<CropType, Integer> plantedCounts = countPlantedCrops(safeGrid);

                Optional<CropType> idealCropOpt =
                        chooseBalancedCrop(plantedCounts, safeConfig.allowedCrops(), totalSeeds);

                // Семян для разрешённых культур нет ни в кармане, ни в сундуке
                if (idealCropOpt.isEmpty()) {
                    return FarmAction.noSeeds();
                }

                CropType idealCrop = idealCropOpt.get();

                // Идеальная культура уже есть в кармане — сразу сажаем
                if (golemSeeds.getOrDefault(idealCrop, 0) > 0) {
                    return FarmAction.plant(nearestEmpty.get(), idealCrop);
                }

                // Идеальная культура есть только в сундуке — идём пополнять запас, если есть свободный слот
                if (occupiedSlots < 6) {
                    return FarmAction.restockSeeds(idealCrop);
                }

                // Если все 6 слотов забиты, сажаем то, что уже есть в кармане
                Optional<CropType> fallbackInGolem =
                        chooseBalancedCrop(plantedCounts, safeConfig.allowedCrops(), golemSeeds);
                if (fallbackInGolem.isPresent()) {
                    return FarmAction.plant(nearestEmpty.get(), fallbackInGolem.get());
                }
            }
        }

        // Приоритет 4: Вспахивание ближайшей подходящей земли, если опция включена
        if (safeConfig.tillSoil()) {
            Optional<BlockCoords> nearestSoil = findNearestCell(safeGrid, FarmCellKind.TILLABLE_SOIL, golemPos);
            if (nearestSoil.isPresent()) {
                return FarmAction.till(nearestSoil.get());
            }
        }

        // Приоритет 5: Если работы на поле нет, выгружаем оставшиеся излишки
        if (hasDepositableItems) {
            return FarmAction.deposit();
        }

        // Приоритет 6: Отдых у сундука
        return FarmAction.rest();
    }

    /**
     * Ищет ближайшую к {@code golemPos} клетку заданного типа по квадрату горизонтального расстояния.
     */
    private static Optional<BlockCoords> findNearestCell(
            List<FarmCell> grid, FarmCellKind targetKind, BlockCoords golemPos) {
        BlockCoords nearest = null;
        long minDistSq = Long.MAX_VALUE;

        for (FarmCell cell : grid) {
            if (cell == null || cell.kind() != targetKind || cell.pos() == null) {
                continue;
            }
            if (golemPos == null) {
                return Optional.of(cell.pos());
            }

            // Расстояние по Пифагору
            long dx = (long) cell.pos().x() - golemPos.x();
            long dz = (long) cell.pos().z() - golemPos.z();
            long distSq = dx * dx + dz * dz;

            if (distSq < minDistSq) {
                minDistSq = distSq;
                nearest = cell.pos();
            }
        }
        return Optional.ofNullable(nearest);
    }

    private static Map<CropType, Integer> countPlantedCrops(List<FarmCell> grid) {
        Map<CropType, Integer> counts = new EnumMap<>(CropType.class);
        for (FarmCell cell : grid) {
            if (cell == null || cell.crop() == null) {
                continue;
            }
            if (cell.kind() == FarmCellKind.GROWING_CROP || cell.kind() == FarmCellKind.MATURE_CROP) {
                counts.merge(cell.crop(), 1, Integer::sum);
            }
        }
        return counts;
    }
}
