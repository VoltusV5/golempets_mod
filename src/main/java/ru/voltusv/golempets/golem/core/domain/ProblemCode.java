package ru.voltusv.golempets.golem.core.domain;

/**
 * Коды причин остановки голема, используемые для статуса в GUI и уведомлениях.
 */
public enum ProblemCode {
    STORAGE_BROKEN,  // Основное привязанное хранилище разрушено или недоступно
    STORAGE_FULL,    // Привязанное хранилище заполнено
    NO_SEEDS,        // Отсутствуют семена
    PATH_BLOCKED    // Не удалось построить путь к целевой точке
}
