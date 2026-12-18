package ru.voltusv.golempets.registry;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ru.voltusv.golempets.GolemPets;
import ru.voltusv.golempets.persistence.GolemSummonData;

/**
 * Реестр пользовательских {@code DataComponents} модификации {@code golempets}.
 */
public class ModDataComponents {
    /** Отложенный реестр пользовательских {@code DataComponents} NeoForge. */
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GolemPets.MODID);

    /** Компонент предмета призыва, хранящий сериализованное состояние упакованного голема. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GolemSummonData>> GOLEM_SUMMON_DATA =
            DATA_COMPONENTS.registerComponentType(
                    "golem_summon_data",
                    builder -> builder.persistent(GolemSummonData.CODEC)
                            .networkSynchronized(GolemSummonData.STREAM_CODEC));

    /**
     * Подключает реестр {@code DataComponents} к шине событий мода.
     *
     * @param modEventBus шина событий модификации NeoForge
     */
    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
