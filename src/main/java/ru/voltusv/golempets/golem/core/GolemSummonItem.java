package ru.voltusv.golempets.golem.core;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import ru.voltusv.golempets.golem.core.domain.GolemState;
import ru.voltusv.golempets.persistence.GolemSummonData;
import ru.voltusv.golempets.registry.ModDataComponents;
import ru.voltusv.golempets.storage.CanonicalBlockPos;
import ru.voltusv.golempets.storage.NeoForgeStorageAdapter;
import ru.voltusv.golempets.storage.StorageStatus;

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
    public GolemSummonItem(
            Supplier<? extends EntityType<? extends AbstractHelperGolem>> entityTypeSupplier,
            Item.Properties properties) {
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

        if (player == null) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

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

        GolemSummonData savedData = stack.get(ModDataComponents.GOLEM_SUMMON_DATA.get());
        if (savedData != null) {
            savedData.applyToEntity(golem);
        } else {
            golem.onFirstSummon();
        }

        serverLevel.addFreshEntity(golem);

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.displayClientMessage(Component.translatable("message.golempets.summon.success"), false);
        return InteractionResult.CONSUME;
    }

    /**
     * Добавляет во всплывающую подсказку предмета информацию о сохранённом здоровье упакованного голема.
     */
    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);

        GolemSummonData savedData = stack.get(ModDataComponents.GOLEM_SUMMON_DATA.get());
        if (savedData != null) {
            String formattedHp = String.format(Locale.ROOT, "%.1f", savedData.savedHealth());
            tooltipComponents.add(Component.translatable("tooltip.golempets.saved_health", formattedHp)
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
