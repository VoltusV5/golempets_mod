package ru.voltusv.golempets.golem.core;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;
import ru.voltusv.golempets.golem.core.domain.GolemState;
import ru.voltusv.golempets.storage.CanonicalBlockPos;
import ru.voltusv.golempets.storage.NeoForgeStorageAdapter;
import ru.voltusv.golempets.storage.StorageStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;


/**
 * Универсальный предмет призыва голема-помощника.
 * При клике ПКМ по поддерживаемому хранилищу (сундуку, двойному сундуку или бочке)
 * создаёт сущность голема, привязывает её к владельцу и канонической позиции контейнера.
 */
public class GolemSummonItem extends Item {
    private final Supplier<? extends EntityType<? extends AbstractHelperGolem>> entityTypeSupplier;

    /**
     * Создаёт предмет призыва для указанного типа голема.
     *
     * @param entityTypeSupplier поставщик зарегистрированного типа сущности голема
     * @param properties         свойства предмета (размер стака должен быть равен 1)
     */
    public GolemSummonItem(Supplier<? extends EntityType<? extends AbstractHelperGolem>> entityTypeSupplier, Item.Properties properties) {
        super(properties);
        this.entityTypeSupplier = entityTypeSupplier;
    }

    /**
     * Перехватывает клик ПКМ по блоку до открытия интерфейса контейнера:
     * валидирует хранилище через {@link NeoForgeStorageAdapter}, спавнит голема рядом и списывает предмет вне креатива.
     *
     * @param stack   стопка предмета призыва в руке игрока
     * @param context контекст взаимодействия с блоком
     * @return результат обработки клика ({@link InteractionResult#CONSUME} при успешном призыве)
     */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        Player player = context.getPlayer();

        if (player == null) { return InteractionResult.PASS; }

        if (level.isClientSide()) { return InteractionResult.SUCCESS; }
        if (!(level instanceof ServerLevel serverLevel)) { return InteractionResult.PASS; }
        
        NeoForgeStorageAdapter storageAdapter = new NeoForgeStorageAdapter(serverLevel);
        StorageStatus status = storageAdapter.probe(CanonicalBlockPos.toBlockCoords((clickedPos)));
        if (status != StorageStatus.AVAILABLE) {
            player.displayClientMessage(Component.translatable("message.golempets.summon.invalid_storage"), false);
            return InteractionResult.FAIL;
        }

        BlockPos canonicalPos = CanonicalBlockPos.of(serverLevel, clickedPos);
        AbstractHelperGolem golem = this.entityTypeSupplier.get().create(serverLevel);
        if (golem == null) {
            return InteractionResult.FAIL;
        }
        BlockPos spawnPos = clickedPos.relative(context.getClickedFace());
        golem.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
        golem.setOwnerUuid(player.getUUID());
        golem.onStorageRebound(canonicalPos);
        golem.setState(GolemState.IDLE);
        golem.onFirstSummon();

        serverLevel.addFreshEntity(golem);

        if (!player.getAbilities().instabuild) { stack.shrink(1); }
        player.displayClientMessage(Component.translatable("message.golempets.summon.success"), false);
        return InteractionResult.CONSUME;

    }
}
