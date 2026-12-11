package ru.voltusv.golempets.storage;

/**
 * Снимок одного непустого слота хранилища для сканирования и бронирования стопок (доменный слой).
 *
 * @param slot  индекс слота в контейнере
 * @param stack представление содержимого слота
 */
public record SlotSnapshot(
    int slot,
    ItemStackView stack
) {
}
