package ru.voltusv.golempets.golem.farmer.domain;

/**
 * Классификация состояния одной клетки почвы в рабочей зоне голема-фермера.
 */
public enum FarmCellKind {
    TILLABLE_SOIL,      // Земля или дёрн пригодные для вспахивания
    EMPTY_FARMLAND,     // Пустая грядка, доступная для посадки
    GROWING_CROP,       // Грядка с недозрелым растением
    MATURE_CROP,        // Грядка с полностью созревшим урожаем
    BLOCKED_OR_WATER    // Вода, препятствие, сундук или недоступная клетка
}
