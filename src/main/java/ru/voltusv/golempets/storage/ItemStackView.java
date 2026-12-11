package ru.voltusv.golempets.storage;

/**
 * Упрощённое представление стопки предметов для чистой доменной логики без зависимостей от Minecraft.
 *
 * @param itemId       строковый идентификатор предмета (например, {@code "minecraft:wheat_seeds"})
 * @param count        количество предметов в стопке
 * @param maxStackSize максимальный размер стопки для данного предмета
 */
public record ItemStackView (
    String itemId,
    int count,
    int maxStackSize
) {
    /** Константа пустой стопки предметов. */
    public static final ItemStackView EMPTY = new ItemStackView(
        "", 0, 0
    );

    /**
     * Проверяет, является ли стопка пустой.
     *
     * @return {@code true}, если количество {@code <= 0} или идентификатор предмета отсутствует
     */
    public boolean isEmpty() {
        return count <= 0 || itemId == null || itemId.isEmpty();
    }

    /**
     * Возвращает пустое представление стопки предметов.
     *
     * @return константа {@link #EMPTY}
     */
    public static ItemStackView empty() {
        return EMPTY;
    }
}
