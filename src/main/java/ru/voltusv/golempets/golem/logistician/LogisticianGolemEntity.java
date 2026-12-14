package ru.voltusv.golempets.golem.logistician;

import ru.voltusv.golempets.golem.core.AbstractHelperGolem;
import ru.voltusv.golempets.golem.core.domain.ProblemCode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Сущность голема-логиста, сортирующего склад по категориям и выполняющего заказы доставки владельцу.
 */
public class LogisticianGolemEntity extends AbstractHelperGolem {
    public LogisticianGolemEntity(EntityType<? extends LogisticianGolemEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void tickProfession() {}

    @Override
    public void onStorageRebound(BlockPos canonicalPos) {
        setBoundStoragePos(canonicalPos);
        resolveProblem(ProblemCode.STORAGE_BROKEN, "");
    }
}
