package ru.voltusv.golempets.network;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import ru.voltusv.golempets.golem.core.AbstractHelperGolem;
import ru.voltusv.golempets.golem.core.BindingSessionManager;
import ru.voltusv.golempets.golem.core.BindingSessionManager.BindingMode;
import ru.voltusv.golempets.golem.core.domain.OwnershipGuard;
import ru.voltusv.golempets.golem.core.domain.ProblemCode;
import ru.voltusv.golempets.golem.farmer.FarmerGolemEntity;
import ru.voltusv.golempets.golem.farmer.domain.FarmerConfig;

/**
 * Регистрация и вспомогательные методы отправки сетевых пакетов модификации {@code golempets}.
 */
public class ModPayloads {

    private static final double MAX_MANAGE_DISTANCE_SQ = 576.0;
    /**
     * Регистрирует все сетевые пакеты мода в канале NeoForge.
     *
     * @param event событие регистрации сетевых обработчиков
     */
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToClient(
                CommandFeedbackPayload.TYPE, CommandFeedbackPayload.STREAM_CODEC, ModPayloads::handleClient);
        registrar.playToServer(
                UpdateFarmerConfigPayload.TYPE,
                UpdateFarmerConfigPayload.STREAM_CODEC,
                ModPayloads::handleUpdateFarmerConfig);
        registrar.playToServer(
                ToggleGolemWorkPayload.TYPE, ToggleGolemWorkPayload.STREAM_CODEC, ModPayloads::handleToggleGolemWork);
        registrar.playToServer(
                StartGolemBindPayload.TYPE, StartGolemBindPayload.STREAM_CODEC, ModPayloads::handleStartGolemBind);
    }

    /** Выводит локализованное S2C-уведомление в чат игрока на основном клиентском потоке. */
    private static void handleClient(CommandFeedbackPayload payload, IPayloadContext context) {
        context.enqueueWork(
                () -> context.player().displayClientMessage(Component.translatable(payload.messageKey()), false));
    }

    /**
     * Отправляет указанному игроку структурированное локализованное уведомление (S2C).
     *
     * @param player     игрок-получатель на сервере
     * @param ok         признак успешного выполнения команды
     * @param messageKey ключ локализации сообщения
     */
    public static void sendFeedback(ServerPlayer player, boolean ok, String messageKey) {
        PacketDistributor.sendToPlayer(player, new CommandFeedbackPayload(ok, messageKey));
    }

    /**
     * Применяет новые настройки фермера на сервере после проверки прав владельца.
     */
    private static void handleUpdateFarmerConfig(UpdateFarmerConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            AbstractHelperGolem baseGolem = findManagedGolem(player, payload.entityId());
            if (!(baseGolem instanceof FarmerGolemEntity farmer)) {
                return;
            }

            FarmerConfig oldConfig = farmer.getConfig();
            FarmerConfig newConfig = new FarmerConfig(
                    payload.zoneRadius(), payload.tillSoil(), FarmerConfig.fromBitMask(payload.cropsMask()));
            if (oldConfig.equals(newConfig)) {
                return;
            }
            farmer.setConfig(newConfig);

            // Если игрок включил новые культуры или вспашку — пробуем выйти из NO_SEEDS
            boolean behaviorChanged = oldConfig.tillSoil() != newConfig.tillSoil()
                    || !oldConfig.allowedCrops().equals(newConfig.allowedCrops());
            if (behaviorChanged && farmer.getStopReason() == ProblemCode.NO_SEEDS) {
                farmer.resolveProblem(ProblemCode.NO_SEEDS, "");
            }
        });
    }

    /**
     * Переключает ручную паузу голема на сервере, останавливает его навигацию и отправляет уведомление игроку.
     */
    private static void handleToggleGolemWork(ToggleGolemWorkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            AbstractHelperGolem golem = findManagedGolem(player, payload.entityId());
            if (golem == null) {
                return;
            }

            golem.setPausedByOwner(payload.paused());
            if (payload.paused()) {
                golem.getNavigation().stop();
                sendFeedback(player, true, "message.golempets.golem.paused");
            } else {
                sendFeedback(player, true, "message.golempets.golem.resumed");
            }
        });
    }

    /**
     * Закрывает открытый GUI игрока и запускает серверную сессию перепривязки основного сундука голема.
     */
    private static void handleStartGolemBind(StartGolemBindPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            AbstractHelperGolem golem = findManagedGolem(player, payload.entityId());
            if (golem == null) {
                return;
            }

            player.closeContainer();
            BindingSessionManager.startSession(player, golem, BindingMode.REBIND_MAIN);
        });
    }

    /**
     * Находит голема по {@code entityId}.
     */
    private static AbstractHelperGolem findManagedGolem(ServerPlayer player, int entityId) {
        Entity entity = player.level().getEntity(entityId);
        if (!(entity instanceof AbstractHelperGolem golem) || !golem.isAlive()) {
            return null;
        }
        if (!OwnershipGuard.canManage(player.getUUID(), golem.getOwnerUuid())) {
            return null;
        }
        if (golem.distanceToSqr(player) > MAX_MANAGE_DISTANCE_SQ) {
            return null;
        }
        return golem;
    }
}
