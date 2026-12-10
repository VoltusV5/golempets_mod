package ru.voltusv.golempets.registry;

import ru.voltusv.golempets.GolemPets;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;


public class ModItems {
    public static final DeferredRegister.Items ITEMS = 
                DeferredRegister.createItems(GolemPets.MODID);

    public static final DeferredItem<Item> GOLEM_MOLD = ITEMS.register(
        "golem_mold", 
        () -> new Item(new Item.Properties().stacksTo(64))
    );
    public static final DeferredItem<Item> FARMER_GOLEM_ITEM = ITEMS.register(
        "farmer_golem_item",
        () -> new Item(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> LOGISTICIAN_GOLEM_ITEM = ITEMS.register(
        "logistician_golem_item",
        () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
