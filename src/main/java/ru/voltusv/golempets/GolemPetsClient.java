package ru.voltusv.golempets;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import ru.voltusv.golempets.client.FarmerRenderer;
import ru.voltusv.golempets.client.FarmerScreen;
import ru.voltusv.golempets.registry.ModEntities;
import ru.voltusv.golempets.registry.ModMenus;

/**
 * Клиентская точка входа модификации {@code golempets}.
 * Отвечает за регистрацию клиентских рендереров сущностей и элементов интерфейса.
 */
@Mod(value = GolemPets.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = GolemPets.MODID, value = Dist.CLIENT)
public class GolemPetsClient {

    public GolemPetsClient(ModContainer container) {}

    /**
     * Регистрирует рендереры для всех сущностей модификации на клиенте.
     *
     * @param event событие регистрации рендереров сущностей NeoForge
     */
    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FARMER_GOLEM.get(), FarmerRenderer::new);
    }

    /**
     * Привязывает клиентские экраны GUI к зарегистрированным типам контейнеров мода.
     *
     * @param event событие регистрации экранов меню NeoForge
     */
    @SubscribeEvent
    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.FARMER_MENU.get(), FarmerScreen::new);
    }
}
