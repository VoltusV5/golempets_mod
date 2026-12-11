package ru.voltusv.golempets.golem.core.domain;

import java.util.UUID;

/**
 * Доменный сервис проверки прав владельца на управление големом.
 */
public class OwnershipGuard {
    /**
     * Проверяет, имеет ли указанный игрок право управлять големом.
     *
     * @param actorId UUID игрока, выполняющего действие
     * @param ownerId UUID владельца голема
     * @return {@code true}, если владелец задан и совпадает с инициатором действия
     */
    public static boolean canManage(UUID actorId, UUID ownerId) {
        return ownerId != null && ownerId.equals(actorId);
    }
}
