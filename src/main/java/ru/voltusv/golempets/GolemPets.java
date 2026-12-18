package ru.voltusv.golempets;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import ru.voltusv.golempets.network.ModPayloads;
import ru.voltusv.golempets.registry.ModCreativeTabs;
import ru.voltusv.golempets.registry.ModDataComponents;
import ru.voltusv.golempets.registry.ModEntities;
import ru.voltusv.golempets.registry.ModItems;
import ru.voltusv.golempets.registry.ModMenus;

/**
 * Главный класс и точка входа модификации {@code golempets}.
 * Регистрирует основные реестры NeoForge и обработчики событий жизненного цикла мода.
 */
@Mod(GolemPets.MODID)
public class GolemPets {
    public static final String MODID = "golempets";
    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Инициализирует модификацию и подключает реестры и слушатели к шине событий мода.
     *
     * @param modEventBus  шина событий модификации NeoForge
     * @param modContainer контейнер модификации
     */
    public GolemPets(IEventBus modEventBus, ModContainer modContainer) {
        ModItems.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModEntities.register(modEventBus);
        ModDataComponents.register(modEventBus);
        ModMenus.register(modEventBus);

        modEventBus.addListener(ModPayloads::register);
        modEventBus.addListener(ModEntities::registerAttributes);
    }
}
