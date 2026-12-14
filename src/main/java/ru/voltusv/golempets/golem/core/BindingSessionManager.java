package ru.voltusv.golempets.golem.core;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import ru.voltusv.golempets.GolemPets;
import ru.voltusv.golempets.golem.core.domain.OwnershipGuard;
import ru.voltusv.golempets.network.ModPayloads;
import ru.voltusv.golempets.storage.CanonicalBlockPos;
import ru.voltusv.golempets.storage.NeoForgeStorageAdapter;
import ru.voltusv.golempets.storage.StorageStatus;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;


/**
 * Серверный менеджер сессий привязки и перепривязки хранилищ големов по клику ПКМ.
 * Перехватывает клики по блокам на игровой шине событий, поддерживает таймаут, отмену по {@code Shift + ПКМ}
 * и автоматическую очистку при выходе игрока с сервера.
 */
@EventBusSubscriber(modid = GolemPets.MODID)
public class BindingSessionManager {
    /** Режим выполняемой сессии привязки хранилища. */
    public enum BindingMode {
        /** Перепривязка основного (входного/фермерского) хранилища голема. */
        REBIND_MAIN,
        /** Привязка дополнительного выходного сундука склада логиста. */
        ADD_OUTPUT
    }

    /**
     * Активная сессия выбора хранилища для одного игрока.
     *
     * @param golemUuid       UUID голема, для которого выбирается контейнер
     * @param mode            режим привязки
     * @param expiresAtMillis момент истечения таймаута сессии (в миллисекундах Unix-времени)
     */
    public record BindingSession(UUID golemUuid, BindingMode mode, long expiresAtMillis) {}
    private static final Map<UUID, BindingSession> SESSIONS = new ConcurrentHashMap<>();
    private static final long SESSION_DURATION_MS = 30_000L;

    /**
     * Запускает или перезаписывает сессию привязки хранилища для игрока и отправляет подсказку.
     *
     * @param player игрок-владелец на сервере
     * @param golem  целевой голем
     * @param mode   режим привязки
     */
    public static void startSession(ServerPlayer player, AbstractHelperGolem golem, BindingMode mode) {
        long expiresAt = System.currentTimeMillis() + SESSION_DURATION_MS;
        SESSIONS.put(player.getUUID(), new BindingSession(golem.getUUID(), mode, expiresAt));
        ModPayloads.sendFeedback(player, true, "message.golempets.bind.started");
    }

    /**
     * Снимает активную сессию привязки для указанного игрока.
     *
     * @param playerId UUID игрока
     */
    public static void cancel(UUID playerId) {
        SESSIONS.remove(playerId);
    }

    /**
     * Обрабатывает клик ПКМ игрока по блоку в рамках активной сессии привязки.
     * Проверяет таймаут, права владельца и валидность контейнера через {@link NeoForgeStorageAdapter}.
     *
     * @param player     игрок на сервере
     * @param level      серверный мир
     * @param clickedPos координаты блока, по которому кликнул игрок
     * @return {@code true}, если клик перехвачен сессией и не должен открывать контейнер
     */
    public static boolean handleBlockClick(ServerPlayer player, ServerLevel level, BlockPos clickedPos) {
        BindingSession session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return false;
        }

        if (System.currentTimeMillis() > session.expiresAtMillis()) {
            cancel(player.getUUID());
            ModPayloads.sendFeedback(player, false, "message.golempets.bind.expired");
            return false;
        }

        Entity entity = level.getEntity(session.golemUuid());
        if (!(entity instanceof AbstractHelperGolem golem) 
            || !golem.isAlive() 
            || !OwnershipGuard.canManage(player.getUUID(), golem.getOwnerUuid())) {
                cancel(player.getUUID());
                return false;
            }

        NeoForgeStorageAdapter storageAdapter = new NeoForgeStorageAdapter(level);
        StorageStatus status = storageAdapter.probe(CanonicalBlockPos.toBlockCoords((clickedPos)));
        if (status != StorageStatus.AVAILABLE) {
            ModPayloads.sendFeedback(player, false, "message.golempets.summon.invalid_storage");
            return true;
        }
        BlockPos canonicalPos = CanonicalBlockPos.of(level, clickedPos);
        if (session.mode() == BindingMode.REBIND_MAIN) {
            golem.onStorageRebound(canonicalPos);
        }
        cancel(player.getUUID());
        ModPayloads.sendFeedback(player, true, "message.golempets.bind.success");
        return true;
    }

    /**
     * Перехватывает клик ПКМ по блоку для завершения или отмены ({@code Shift + ПКМ}) активной сессии привязки.
     *
     * @param event событие клика ПКМ по блоку NeoForge
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) ||
            !(event.getLevel() instanceof ServerLevel level)) {
                return;
            }

        UUID playerId = player.getUUID();

        if (player.isShiftKeyDown() && SESSIONS.containsKey(playerId)) {
            cancel(playerId);
            ModPayloads.sendFeedback(player, false, "message.golempets.bind.cancelled");
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (handleBlockClick(player, level, event.getPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /**
     * Очищает активную сессию привязки при выходе игрока с сервера.
     *
     * @param event событие выхода игрока NeoForge
     */
    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        cancel(event.getEntity().getUUID());
    }
}
