package ru.voltusv.golempets;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

import ru.voltusv.golempets.registry.ModCreativeTabs;
import ru.voltusv.golempets.registry.ModItems;

@Mod(GolemPets.MODID)
public class GolemPets {
    public static final String MODID = "golempets";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GolemPets(IEventBus modEventBus, ModContainer modContainer) {
        ModItems.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
    }
}