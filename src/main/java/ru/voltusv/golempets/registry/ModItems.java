package ru.voltusv.golempets.registry;

import ru.voltusv.golempets.GolemPets;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import ru.voltusv.golempets.golem.core.GolemSummonItem;
import ru.voltusv.golempets.registry.ModEntities;


/**
 * Реестр предметов модификации {@code golempets}.
 * Содержит универсальную форму голема и нестакаемые предметы призыва помощников.
 */
public class ModItems {
    public static final DeferredRegister.Items ITEMS = 
                DeferredRegister.createItems(GolemPets.MODID);

    /** Универсальная форма голема, используемая в рецептах призыва профессий. */
    public static final DeferredItem<Item> GOLEM_MOLD = ITEMS.register(
        "golem_mold", 
        () -> new Item(new Item.Properties().stacksTo(64))
    );
    /** Предмет призыва голема-фермера (размер стака 1 для хранения состояния голема). */
    public static final DeferredItem<Item> FARMER_GOLEM_ITEM = ITEMS.register(
        "farmer_golem_item",
        () -> new GolemSummonItem(ModEntities.FARMER_GOLEM, new Item.Properties().stacksTo(1))
    );
    /** Предмет призыва голема-логиста (размер стака 1 для хранения состояния голема). */
    public static final DeferredItem<Item> LOGISTICIAN_GOLEM_ITEM = ITEMS.register(
        "logistician_golem_item",
        () -> new GolemSummonItem(ModEntities.LOGISTICIAN_GOLEM, new Item.Properties().stacksTo(1))
    );

    /**
     * Подключает реестр предметов к шине событий мода.
     *
     * @param modEventBus шина событий модификации NeoForge
     */
    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
