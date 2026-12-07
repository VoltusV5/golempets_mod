package ru.voltusv.golempets;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(GolemPets.MODID)
public class GolemPets {
    public static final String MODID = "golempets";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GolemPets(IEventBus modEventBus, ModContainer modContainer) {
        // Регистрируем файл конфигурации мода
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}