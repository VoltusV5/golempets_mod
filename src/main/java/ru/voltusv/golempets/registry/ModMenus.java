package ru.voltusv.golempets.registry;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import ru.voltusv.golempets.GolemPets;
import ru.voltusv.golempets.network.FarmerMenu;

/**
 * Реестр типов серверных контейнеров ({@link MenuType}) модификации {@code golempets}.
 */
public final class ModMenus {

    /** Отложенный реестр типов меню NeoForge. */
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, GolemPets.MODID);

    /** Тип контейнера интерфейса управления големом-фермером. */
    public static final Supplier<MenuType<FarmerMenu>> FARMER_MENU =
            MENUS.register("farmer_menu", () -> IMenuTypeExtension.create(FarmerMenu::new));

    private ModMenus() {}

    /**
     * Подключает реестр контейнеров к шине событий модификации.
     *
     * @param modEventBus шина событий модификации NeoForge
     */
    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
