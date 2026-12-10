package ru.voltusv.golempets.golem.core.domain;

import java.util.Set;
import java.util.HashSet;

public class NotificationDeduplicator {
    private final Set<NotificationKey> activeNotifiedKeys = new HashSet<>();

    public boolean tryNotify(NotificationKey key) {
        return activeNotifiedKeys.add(key);
    }
    public void resetOnResolved(NotificationKey key) {
        activeNotifiedKeys.remove(key);
    }
    public void clearAll() {
        activeNotifiedKeys.clear();
    }
}
