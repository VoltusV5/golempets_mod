package ru.voltusv.golempets.golem.core.domain;

/**
 * Уникальный ключ проблемы для подавления повторных уведомлений в чате.
 *
 * @param code     код возникшей проблемы
 * @param detailId дополнительный идентификатор контекста (например, ID категории или пустая строка)
 */
public record NotificationKey(
    ProblemCode code,
    String detailId
) {
}
