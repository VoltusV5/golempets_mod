package ru.voltusv.golempets.storage;

import java.util.List;

/**
 * Порт безопасного доступа к хранилищам (одиночным и двойным сундукам, бочкам) для доменного слоя.
 */
public interface StorageAdapter {
    /**
     * Безопасно проверяет состояние и поддерживаемость контейнера по координатам.
     *
     * @param pos координаты проверяемого хранилища
     * @return статус доступности контейнера без выброса исключений
     */
    StorageStatus probe(BlockCoords pos);

    /**
     * Пытается положить стопку предметов в хранилище или симулирует вставку.
     *
     * @param pos      координаты хранилища
     * @param stack    вставляемая стопка предметов
     * @param simulate если {@code true}, проверяет вместимость без фактического изменения контейнера
     * @return остаток предметов, который не поместился (или пустая стопка, если поместилось всё)
     */
    ItemStackView insert(BlockCoords pos, ItemStackView stack, boolean simulate);

    /**
     * Извлекает предметы из конкретного слота хранилища.
     *
     * @param pos      координаты хранилища
     * @param slot     индекс слота
     * @param maxCount максимальное количество извлекаемых предметов
     * @param simulate если {@code true}, только симулирует извлечение
     * @return список извлечённых стопок (пустой, если слот пуст или контейнер недоступен)
     */
    List<ItemStackView> extractSlot(BlockCoords pos, int slot, int maxCount, boolean simulate);

    /**
     * Извлекает до {@code maxCount} предметов указанного типа из всех подходящих слотов хранилища.
     *
     * @param pos      координаты хранилища
     * @param itemId   строковый идентификатор искомого предмета
     * @param maxCount максимальное суммарное количество предметов
     * @param simulate если {@code true}, только симулирует извлечение
     * @return список извлечённых стопок
     */
    List<ItemStackView> extract(BlockCoords pos, String itemId, int maxCount, boolean simulate);

    /**
     * Подсчитывает суммарное количество предметов заданного типа в контейнере.
     *
     * @param pos    координаты хранилища
     * @param itemId строковый идентификатор предмета
     * @return количество найденных предметов (или {@code 0}, если контейнер пуст либо недоступен)
     */
    int countItem(BlockCoords pos, String itemId);

    /**
     * Возвращает снимки всех непустых слотов хранилища.
     *
     * @param pos координаты хранилища
     * @return список непустых слотов с их индексами
     */
    List<SlotSnapshot> readSlots(BlockCoords pos);
}
