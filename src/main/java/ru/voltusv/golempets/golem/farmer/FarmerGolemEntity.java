package ru.voltusv.golempets.golem.farmer;

import ru.voltusv.golempets.golem.core.AbstractHelperGolem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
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
    public void onStorageRebound(BlockPos canonicalPos) {}

}
