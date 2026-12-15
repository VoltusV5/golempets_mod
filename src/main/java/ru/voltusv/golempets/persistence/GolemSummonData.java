package ru.voltusv.golempets.persistence;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import ru.voltusv.golempets.golem.core.AbstractHelperGolem;

/**
 * Иммутабельный снимок состояния голема, сохраняемый в {@code DataComponents} предмета призыва при переносе по {@code Shift + ПКМ}.
 * Сохраняет текущее HP, флаг выдачи стартовых предметов, все 6 слотов инвентаря и NBT-настройки профессии.
 *
 * @param savedHealth       текущее здоровье голема на момент упаковки
 * @param starterItemsGiven выдавались ли стартовые предметы (предотвращает повторную выдачу)
 * @param inventory         содержимое 6 слотов инвентаря с сохранением всех {@code DataComponents} предметов
 * @param professionNbt     дополнительные настройки конкретной профессии голема
 */
public record GolemSummonData(
        float savedHealth, boolean starterItemsGiven, ItemContainerContents inventory, CustomData professionNbt) {
    /** Кодек сериализации снимка состояния голема для сохранения на диск. */
    public static final Codec<GolemSummonData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.FLOAT.fieldOf("saved_health").forGetter(GolemSummonData::savedHealth),
                    Codec.BOOL.fieldOf("starter_items_given").forGetter(GolemSummonData::starterItemsGiven),
                    ItemContainerContents.CODEC.fieldOf("inventory").forGetter(GolemSummonData::inventory),
                    CustomData.CODEC.fieldOf("profession_nbt").forGetter(GolemSummonData::professionNbt))
            .apply(instance, GolemSummonData::new));

    /** Сетевой кодек для синхронизации компонента предмета призыва с клиентом. */
    public static final StreamCodec<RegistryFriendlyByteBuf, GolemSummonData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT,
            GolemSummonData::savedHealth,
            ByteBufCodecs.BOOL,
            GolemSummonData::starterItemsGiven,
            ItemContainerContents.STREAM_CODEC,
            GolemSummonData::inventory,
            CustomData.STREAM_CODEC,
            GolemSummonData::professionNbt,
            GolemSummonData::new);

    /**
     * Формирует снимок состояния живого голема для записи в предмет призыва.
     *
     * @param golem сущность голема, подбираемая владельцем
     * @return неизменяемый снимок {@link GolemSummonData}
     */
    public static GolemSummonData fromEntity(AbstractHelperGolem golem) {
        SimpleContainer golemInv = golem.getInventory();
        List<ItemStack> items = new ArrayList<>(golemInv.getContainerSize());
        for (int i = 0; i < golemInv.getContainerSize(); i++) {
            // Обязательно копируем стаки (.copy()), чтобы не держать ссылки на старый инвентарь
            items.add(golemInv.getItem(i).copy());
        }

        CompoundTag tag = new CompoundTag();
        golem.writeProfessionData(tag);

        return new GolemSummonData(
                golem.getHealth(),
                golem.isStarterItemsGiven(),
                ItemContainerContents.fromItems(items),
                CustomData.of(tag));
    }

    /**
     * Восстанавливает здоровье, флаг стартовых предметов, 6 слотов инвентаря и настройки профессии
     * в свежесозданной сущности голема при повторном призыве.
     *
     * @param golem созданная сущность голема
     */
    public void applyToEntity(AbstractHelperGolem golem) {
        float clampedHealth = Mth.clamp(this.savedHealth, 1.0F, golem.getMaxHealth());
        golem.setHealth(clampedHealth);
        golem.setStarterItemsGiven(this.starterItemsGiven);

        NonNullList<ItemStack> stacks = NonNullList.withSize(6, ItemStack.EMPTY);
        this.inventory.copyInto(stacks);

        SimpleContainer golemInv = golem.getInventory();
        int slotsToCopy = Math.min(golemInv.getContainerSize(), stacks.size());
        for (int i = 0; i < slotsToCopy; i++) {
            golemInv.setItem(i, stacks.get(i));
        }

        golem.readProfessionData(this.professionNbt.copyTag());
    }
}
