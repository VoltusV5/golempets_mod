package ru.voltusv.golempets.golem.farmer;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import ru.voltusv.golempets.golem.core.AbstractHelperGolem;
import ru.voltusv.golempets.golem.core.domain.ProblemCode;
import ru.voltusv.golempets.golem.farmer.domain.CropType;
import ru.voltusv.golempets.golem.farmer.domain.FarmerConfig;
import ru.voltusv.golempets.registry.ModItems;

/**
 * Сущность голема-фермера, автоматизирующего вспашку, посадку и сбор урожая вокруг привязанного хранилища.
 */
public class FarmerGolemEntity extends AbstractHelperGolem {
    private FarmerConfig config = FarmerConfig.defaultConfig();

    public FarmerGolemEntity(EntityType<? extends FarmerGolemEntity> entityType, Level level) {
        super(entityType, level);
    }

    /**
     * Обновляет конфигурацию фермера; при передаче {@code null} сбрасывает к значениям по умолчанию.
     *
     * @param config новая конфигурация фермера
     */
    public void setConfig(FarmerConfig config) {
        if (config == null) {
            this.config = FarmerConfig.defaultConfig();
        } else {
            this.config = config;
        }
    }

    public FarmerConfig getConfig() {
        return this.config;
    }

    /**
     * Сохраняет настройки фермера ({@code ZoneRadius}, {@code TillSoil}, {@code AllowedCrops}) в NBT.
     *
     * @param tag NBT-тег настроек профессии
     */
    @Override
    public void writeProfessionData(CompoundTag tag) {
        super.writeProfessionData(tag);
        tag.putInt("ZoneRadius", this.config.zoneRadius());
        tag.putBoolean("TillSoil", this.config.tillSoil());

        ListTag cropsList = new ListTag();
        for (CropType crop : this.config.allowedCrops()) {
            cropsList.add(StringTag.valueOf(crop.name()));
        }
        tag.put("AllowedCrops", cropsList);
    }

    /**
     * Безопасно считывает настройки фермера из NBT, подставляя значения по умолчанию при отсутствии ключей.
     *
     * @param tag NBT-тег настроек профессии
     */
    @Override
    public void readProfessionData(CompoundTag tag) {
        super.readProfessionData(tag);
        int radius;
        if (tag.contains("ZoneRadius", Tag.TAG_INT)) {
            radius = tag.getInt("ZoneRadius");
        } else {
            radius = FarmerConfig.DEFAULT_RADIUS;
        }

        boolean tillSoil;
        if (tag.contains("TillSoil", Tag.TAG_ANY_NUMERIC)) {
            tillSoil = tag.getBoolean("TillSoil");
        } else {
            tillSoil = true;
        }

        Set<CropType> crops;
        if (tag.contains("AllowedCrops", Tag.TAG_LIST)) {
            crops = EnumSet.noneOf(CropType.class);
            ListTag list = tag.getList("AllowedCrops", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                try {
                    crops.add(CropType.valueOf(list.getString(i)));
                } catch (IllegalArgumentException ignored) {
                    // Пропускаем неизвестное название культуры
                }
            }
        } else {
            crops = EnumSet.allOf(CropType.class);
        }

        this.config = new FarmerConfig(radius, tillSoil, crops);
    }

    @Override
    protected void tickProfession() {}

    @Override
    public void onStorageRebound(BlockPos canonicalPos) {
        setBoundStoragePos(canonicalPos);
        resolveProblem(ProblemCode.STORAGE_BROKEN, "");
    }

    /**
     * При первом призыве однократно выдаёт голему-фермеру 16 стартовых семян пшеницы в нулевой слот инвентаря.
     */
    @Override
    public void onFirstSummon() {
        if (!isStarterItemsGiven()) {
            getInventory().setItem(0, new ItemStack(Items.WHEAT_SEEDS, 16));
            setStarterItemsGiven(true);
        }
    }

    @Override
    public Item getSummonItem() {
        return ModItems.FARMER_GOLEM_ITEM.get();
    }
}
