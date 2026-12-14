package ru.voltusv.golempets.network;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Регистрация и вспомогательные методы отправки сетевых пакетов модификации {@code golempets}.
 */
public class ModPayloads {

    /**
     * Регистрирует все сетевые пакеты мода в канале NeoForge.
     *
     * @param event событие регистрации сетевых обработчиков
     */
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToClient(
                CommandFeedbackPayload.TYPE,
                CommandFeedbackPayload.STREAM_CODEC,
                ModPayloads::handleClient
        );
    }

    private static void handleClient(CommandFeedbackPayload payload, IPayloadContext context) {
        context.enqueueWork(() ->
                context.player().displayClientMessage(Component.translatable(payload.messageKey()), false)
        );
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
}