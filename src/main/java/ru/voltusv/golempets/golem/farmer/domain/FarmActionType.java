package ru.voltusv.golempets.golem.farmer.domain;

/**
 * Типы действий, которые может запланировать {@link FarmPlanner} для голема-фермера.
 */
public enum FarmActionType {
    DEPOSIT,        // Выгрузить излишки урожая в привязанное хранилище
    RESTOCK_SEEDS,  // Пополнить запас семян
    HARVEST,        // Собрать урожай
    PLANT,          // Посадить выбранную культуру
    TILL,           // Вспахать клетку
    NO_SEEDS,       // Семян разрешённых культур нет
    REST            // отдых
}
