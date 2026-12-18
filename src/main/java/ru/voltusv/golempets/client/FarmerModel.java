package ru.voltusv.golempets.client;

import net.minecraft.resources.ResourceLocation;
import ru.voltusv.golempets.GolemPets;
import ru.voltusv.golempets.golem.farmer.FarmerGolemEntity;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * Клиентская 3D-модель GeckoLib 4 для голема-фермера.
 * Автоматически загружает {@code geo/entity/farmer_golem.geo.json},
 * {@code animations/entity/farmer_golem.animation.json} и {@code textures/entity/farmer_golem.png},
 * а также включает поворот кости {@code head} вслед за взглядом сущности.
 */
public class FarmerModel extends DefaultedEntityGeoModel<FarmerGolemEntity> {
    /**
     * Создаёт модель фермера.
     */
    public FarmerModel() {
        super(ResourceLocation.fromNamespaceAndPath(GolemPets.MODID, "farmer_golem"), true);
    }
}
