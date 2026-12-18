package ru.voltusv.golempets.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import ru.voltusv.golempets.GolemPets;

/**
 * Сетевой пакет (C2S) для отправки обновлённых настроек голема-фермера из GUI на сервер.
 *
 * @param entityId   идентификатор сущности фермера в текущем мире
 * @param zoneRadius запрошенный радиус квадратной рабочей зоны
 * @param tillSoil   разрешено ли самостоятельно вспахивать землю в грядки
 * @param cropsMask  битовая маска разрешённых культур
 */
public record UpdateFarmerConfigPayload(int entityId, int zoneRadius, boolean tillSoil, int cropsMask)
        implements CustomPacketPayload {

    /** Тип пакета в сетевом протоколе NeoForge. */
    public static final CustomPacketPayload.Type<UpdateFarmerConfigPayload> TYPE = new CustomPacketPayload.Type<>(
            ResourceLocation.fromNamespaceAndPath(GolemPets.MODID, "update_farmer_config"));

    /** Кодек сериализации пакета для передачи по сети. */
    public static final StreamCodec<ByteBuf, UpdateFarmerConfigPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            UpdateFarmerConfigPayload::entityId,
            ByteBufCodecs.VAR_INT,
            UpdateFarmerConfigPayload::zoneRadius,
            ByteBufCodecs.BOOL,
            UpdateFarmerConfigPayload::tillSoil,
            ByteBufCodecs.VAR_INT,
            UpdateFarmerConfigPayload::cropsMask,
            UpdateFarmerConfigPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
