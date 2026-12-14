package ru.voltusv.golempets.golem.farmer;

import ru.voltusv.golempets.golem.core.AbstractHelperGolem;
import ru.voltusv.golempets.golem.core.domain.ProblemCode;
import ru.voltusv.golempets.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;


/**
 * Сущность голема-фермера, автоматизирующего вспашку, посадку и сбор урожая вокруг привязанного хранилища.
 */
public class FarmerGolemEntity extends AbstractHelperGolem {
    public FarmerGolemEntity(EntityType<? extends FarmerGolemEntity> entityType, Level level) {
        super(entityType, level);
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
