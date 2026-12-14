package ru.voltusv.golempets.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ru.voltusv.golempets.GolemPets;

/**
 * Сетевой пакет (S2C) для передачи структурированного отклика на команды игрока и уведомлений големов.
 *
 * @param ok         {@code true}, если команда выполнена успешно, иначе {@code false}
 * @param messageKey ключ локализации сообщения для отображения на клиенте
 */
public record CommandFeedbackPayload(boolean ok, String messageKey) implements CustomPacketPayload {
    /** Тип пакета в сетевом протоколе NeoForge. */
    public static final CustomPacketPayload.Type<CommandFeedbackPayload> TYPE = 
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(GolemPets.MODID, "command_feedback"));

    /** Кодек сериализации пакета для передачи по сети. */
    public static final StreamCodec<ByteBuf, CommandFeedbackPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            CommandFeedbackPayload::ok,
            ByteBufCodecs.STRING_UTF8,
            CommandFeedbackPayload::messageKey,
            CommandFeedbackPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
