package ru.voltusv.golempets.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ru.voltusv.golempets.GolemPets;

/**
 * Сетевой пакет (C2S) для запуска сессии перепривязки основного хранилища голема из GUI.
 *
 * @param entityId идентификатор сущности голема в текущем мире
 */
public record StartGolemBindPayload(int entityId) implements CustomPacketPayload {

    /** Тип пакета в сетевом протоколе NeoForge. */
    public static final CustomPacketPayload.Type<StartGolemBindPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(GolemPets.MODID, "start_golem_bind"));

    /** Кодек сериализации пакета для передачи по сети. */
    public static final StreamCodec<ByteBuf, StartGolemBindPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(StartGolemBindPayload::new, StartGolemBindPayload::entityId);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
