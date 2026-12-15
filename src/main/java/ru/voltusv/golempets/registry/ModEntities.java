package ru.voltusv.golempets.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import ru.voltusv.golempets.GolemPets;
import ru.voltusv.golempets.golem.core.AbstractHelperGolem;
import ru.voltusv.golempets.golem.farmer.FarmerGolemEntity;
import ru.voltusv.golempets.golem.logistician.LogisticianGolemEntity;

/**
 * Реестр типов сущностей модификации {@code golempets} и их базовых атрибутов.
 */
public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, GolemPets.MODID);

    /** Тип сущности голема-фермера. */
    public static final DeferredHolder<EntityType<?>, EntityType<FarmerGolemEntity>> FARMER_GOLEM =
            ENTITY_TYPES.register(
                    "farmer_golem",
                    () -> EntityType.Builder.of(FarmerGolemEntity::new, MobCategory.CREATURE)
                            .sized(0.6F, 1.2F)
                            .build("farmer_golem"));

    /** Тип сущности голема-логиста. */
    public static final DeferredHolder<EntityType<?>, EntityType<LogisticianGolemEntity>> LOGISTICIAN_GOLEM =
            ENTITY_TYPES.register(
                    "logistician_golem",
                    () -> EntityType.Builder.of(LogisticianGolemEntity::new, MobCategory.CREATURE)
                            .sized(0.6F, 1.2F)
                            .build("logistician_golem"));

    /**
     * Подключает реестр сущностей к шине событий мода.
     *
     * @param eventBus шина событий модификации NeoForge
     */
    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }

    /**
     * Регистрирует базовые атрибуты (здоровье, скорость, дальность обзора) для сущностей големов.
     *
     * @param event событие регистрации атрибутов сущностей NeoForge
     */
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(FARMER_GOLEM.get(), AbstractHelperGolem.createAttributes().build());
        event.put(
                LOGISTICIAN_GOLEM.get(), AbstractHelperGolem.createAttributes().build());
    }
}
