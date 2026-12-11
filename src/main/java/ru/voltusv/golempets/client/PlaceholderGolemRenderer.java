package ru.voltusv.golempets.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.voltusv.golempets.golem.core.AbstractHelperGolem;
import net.minecraft.client.model.geom.ModelLayers;

/**
 * Временный клиентский рендерер-заглушка для големов на ранних этапах разработки.
 * Отрисовывает уменьшенную ванильную модель игрока до подключения 3D-моделей GeckoLib 4.
 */
public class PlaceholderGolemRenderer extends MobRenderer<AbstractHelperGolem, PlayerModel<AbstractHelperGolem>> {

    private static final ResourceLocation PLACEHOLDER_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    /**
     * Создаёт временный рендерер голема на основе слоя модели игрока.
     *
     * @param context контекст инициализации рендерера сущности
     */
    public PlaceholderGolemRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.35F);
    }

    @Override
    public ResourceLocation getTextureLocation(AbstractHelperGolem entity) {
        return PLACEHOLDER_TEXTURE;
    }

    @Override
    public void scale(AbstractHelperGolem entity, PoseStack poseStack, float partialTickTime) {
        poseStack.scale(0.6F, 0.6F, 0.6F); 
    }
}
