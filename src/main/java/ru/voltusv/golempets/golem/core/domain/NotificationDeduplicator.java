package ru.voltusv.golempets.golem.core.domain;

import java.util.Set;
import java.util.HashSet;

/**
 * Механизм защиты от спама одинаковыми уведомлениями голема в игровой чат.
 */
public class NotificationDeduplicator {
    private final Set<NotificationKey> activeNotifiedKeys = new HashSet<>();

    /**
     * Проверяет, нужно ли отправлять уведомление о данной проблеме, и фиксирует её как уже показанную.
     *
     * @param key ключ проблемы
     * @return {@code true}, если уведомление по этому ключу ещё не отправлялось; {@code false} для подавления повтора
     */
    public boolean tryNotify(NotificationKey key) {
        return activeNotifiedKeys.add(key);
    }

    /**
     * Сбрасывает отметку об отправке после устранения проблемы, чтобы будущий сбой снова уведомил владельца.
     *
     * @param key ключ устранённой проблемы
     */
    public void resetOnResolved(NotificationKey key) {
        activeNotifiedKeys.remove(key);
    }

    /**
     * Очищает все активные отметки уведомлений.
     */
    public void clearAll() {
        activeNotifiedKeys.clear();
    }
}
