package ru.voltusv.golempets.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import ru.voltusv.golempets.golem.farmer.FarmerGolemEntity;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Клиентский рендерер GeckoLib 4 для отображения анимированной 3D-модели голема-фермера
 * со слоем свечения глаз ({@code _glowmask}).
 */
public class FarmerRenderer extends GeoEntityRenderer<FarmerGolemEntity> {
    /**
     * Создаёт рендерер фермера, связывая его с {@link FarmerModel}, подключая слой {@link AutoGlowingGeoLayer}
     * и задавая радиус тени.
     *
     * @param context контекст провайдера рендереров сущностей Minecraft
     */
    public FarmerRenderer(EntityRendererProvider.Context context) {
        super(context, new FarmerModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 0.4F;
    }
}
