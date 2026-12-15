package ru.voltusv.golempets.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ru.voltusv.golempets.GolemPets;

/**
 * Реестр вкладок творческого меню модификации {@code golempets}.
 */
public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GolemPets.MODID);

    /** Основная вкладка мода в творческом инвентаре. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> GOLEMPETS_TAB = CREATIVE_MODE_TABS.register(
            "golempets_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("creativetab.golempets.golempets_tab"))
                    .icon(() -> new ItemStack(ModItems.GOLEM_MOLD.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.FARMER_GOLEM_ITEM.get());
                        output.accept(ModItems.GOLEM_MOLD.get());
                        output.accept(ModItems.LOGISTICIAN_GOLEM_ITEM.get());
                    })
                    .build());

    /**
     * Подключает реестр вкладок творческого меню к шине событий мода.
     *
     * @param modEventBus шина событий модификации NeoForge
     */
    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
    }
}
