package ru.voltusv.golempets.golem.farmer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import ru.voltusv.golempets.golem.farmer.domain.CropType;
import ru.voltusv.golempets.storage.BlockCoords;
import ru.voltusv.golempets.storage.CanonicalBlockPos;
import ru.voltusv.golempets.storage.ItemStackView;
import ru.voltusv.golempets.storage.NeoForgeStorageAdapter;

/**
 * Вспомогательный адаптер между доменным типом {@link CropType} и блоками, предметами и контейнерами Minecraft.
 */
public final class FarmerCropHelper {
    private FarmerCropHelper() {}

    /**
     * Определяет доменный тип культуры по блоку растения Minecraft.
     *
     * @param block блок в мире
     * @return соответствующий {@link CropType} либо {@code null}, если блок не относится к 4 поддерживаемым культурам
     */
    public static CropType toCropType(Block block) {
        if (block == Blocks.WHEAT) {
            return CropType.WHEAT;
        }
        if (block == Blocks.CARROTS) {
            return CropType.CARROT;
        }
        if (block == Blocks.POTATOES) {
            return CropType.POTATO;
        }
        if (block == Blocks.BEETROOTS) {
            return CropType.BEETROOT;
        }
        return null;
    }

    /**
     * Возвращает блок посева Minecraft для указанной доменной культуры.
     *
     * @param crop доменный тип культуры
     * @return блок {@link Blocks#WHEAT}, {@link Blocks#CARROTS}, {@link Blocks#POTATOES} или {@link Blocks#BEETROOTS}
     */
    public static Block toCropBlock(CropType crop) {
        return switch (crop) {
            case WHEAT -> Blocks.WHEAT;
            case CARROT -> Blocks.CARROTS;
            case POTATO -> Blocks.POTATOES;
            case BEETROOT -> Blocks.BEETROOTS;
        };
    }

    /**
     * Возвращает предмет семян (или посадочного овоща) Minecraft для указанной доменной культуры.
     *
     * @param crop доменный тип культуры
     * @return предмет семян для посадки на грядку
     */
    public static Item toSeedItem(CropType crop) {
        return switch (crop) {
            case WHEAT -> Items.WHEAT_SEEDS;
            case CARROT -> Items.CARROT;
            case POTATO -> Items.POTATO;
            case BEETROOT -> Items.BEETROOT_SEEDS;
        };
    }

    /**
     * Создаёт снимок инвентаря голема в виде списка {@link ItemStackView} для передачи в чистый доменный планировщик.
     *
     * @param inventory контейнер инвентаря голема (6 слотов)
     * @return список представлений слотов без зависимостей от {@code net.minecraft.*}
     */
    public static List<ItemStackView> snapshotInventory(SimpleContainer inventory) {
        List<ItemStackView> result = new ArrayList<>(inventory.getContainerSize());
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) {
                result.add(ItemStackView.empty());
            } else {
                String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                result.add(new ItemStackView(itemId, stack.getCount(), stack.getMaxStackSize()));
            }
        }
        return result;
    }

    /**
     * Подсчитывает количество доступных семян каждой поддерживаемой культуры в привязанном хранилище.
     *
     * @param adapter    адаптер хранилищ серверного мира
     * @param storagePos координаты привязанного хранилища
     * @return карта количества семян по культурам
     */
    public static Map<CropType, Integer> readChestSeeds(NeoForgeStorageAdapter adapter, BlockPos storagePos) {
        Map<CropType, Integer> chestSeeds = new EnumMap<>(CropType.class);
        if (adapter == null || storagePos == null) {
            return chestSeeds;
        }

        BlockCoords coords = CanonicalBlockPos.toBlockCoords(storagePos);
        for (CropType crop : CropType.values()) {
            int count = adapter.countItem(coords, crop.getSeedItemId());
            chestSeeds.put(crop, count);
        }
        return chestSeeds;
    }
}
