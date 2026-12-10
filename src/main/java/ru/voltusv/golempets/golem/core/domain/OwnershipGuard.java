package ru.voltusv.golempets.golem.core.domain;

import java.util.UUID;

public class OwnershipGuard {
    public static boolean canManage(UUID actorId, UUID ownerId) {
        return ownerId != null && ownerId.equals(actorId);
    }
}
