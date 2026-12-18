package ru.voltusv.golempets.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ru.voltusv.golempets.GolemPets;

/**
 * Сетевой пакет (C2S) для постановки голема на ручную паузу или возобновления его работы из GUI.
 *
 * @param entityId идентификатор сущности голема в текущем мире
 * @param paused   {@code true} для постановки на паузу, {@code false} для продолжения работы
 */
public record ToggleGolemWorkPayload(int entityId, boolean paused) implements CustomPacketPayload {

    /** Тип пакета в сетевом протоколе NeoForge. */
    public static final CustomPacketPayload.Type<ToggleGolemWorkPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(GolemPets.MODID, "toggle_golem_work"));

    /** Кодек сериализации пакета для передачи по сети. */
    public static final StreamCodec<ByteBuf, ToggleGolemWorkPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            ToggleGolemWorkPayload::entityId,
            ByteBufCodecs.BOOL,
            ToggleGolemWorkPayload::paused,
            ToggleGolemWorkPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
