package ru.voltusv.golempets.golem.core;

import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import ru.voltusv.golempets.golem.core.domain.GolemState;
import ru.voltusv.golempets.golem.core.domain.NotificationDeduplicator;
import ru.voltusv.golempets.golem.core.domain.NotificationKey;
import ru.voltusv.golempets.golem.core.domain.OwnershipGuard;
import net.minecraft.world.entity.player.Player;
import ru.voltusv.golempets.golem.core.domain.ProblemCode;
import ru.voltusv.golempets.network.ModPayloads;
import ru.voltusv.golempets.persistence.GolemSummonData;
import ru.voltusv.golempets.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.UUID;

/**
 * Базовая сущность всех автономных големов-помощников (20 HP, 6 слотов инвентаря, нейтральность к монстрам).
 * Управляет общим конечным автоматом состояний, хранением владельца, анти-спамом уведомлений и выпадением лута при гибели.
 */
public abstract class AbstractHelperGolem extends PathfinderMob {
    private UUID ownerUuid;
    private GolemState state = GolemState.IDLE;
    private boolean pausedByOwner = false;
    private ProblemCode stopReason = null;
    private String taskPhase = "NONE";
    private BlockPos targetPos = null;
    private boolean starterItemsGiven = false;
    private BlockPos boundStoragePos = null;
    private final NotificationDeduplicator notificationDeduplicator = new NotificationDeduplicator();
    private final SimpleContainer inventory = new SimpleContainer(6);

    protected AbstractHelperGolem(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
    }

    /**
     * Формирует базовый набор атрибутов голема-помощника (20 HP, скорость передвижения и радиус обзора).
     *
     * @return построитель атрибутов сущности
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
        .add(Attributes.MAX_HEALTH, 20.0)
        .add(Attributes.MOVEMENT_SPEED, 0.25)
        .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 6.0F));
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    /**
     * Выполняет один серверный такт жизненного цикла голема в соответствии с его текущим {@link GolemState}.
     */
    @Override
    public void customServerAiStep() {
        super.customServerAiStep();

        if (this.pausedByOwner) {
            this.state = GolemState.PAUSED;
            return;
        } else {
            if (this.state == GolemState.WORKING) { tickProfession(); }
            else if (this.state == GolemState.IDLE) {
                if (this.tickCount % 20 == 0) { onIdleTick(); }
            }
            else if (this.state == GolemState.NEEDS_HELP) {
                if (this.tickCount % 20 == 0) { onNeedsHelpTick(); }
            }
        }
    }

    /**
     * Выбрасывает всё содержимое 6 слотов инвентаря голема на землю при его гибели.
     */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        Containers.dropContents(level, this, this.inventory);
    }

    /**
     * Обрабатывает клик ПКМ и {@code Shift + ПКМ} по голему: проверяет права владельца через {@link OwnershipGuard},
     * при {@code Shift + ПКМ} упаковывает голема в предмет, а при обычном ПКМ открывает управление.
     *
     * @param player игрок, взаимодействующий с големом
     * @param hand   рука взаимодействия
     * @return результат обработки взаимодействия
     */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (this.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            if (!OwnershipGuard.canManage(serverPlayer.getUUID(), this.ownerUuid)) {
                ModPayloads.sendFeedback(serverPlayer, false, "message.golempets.error.not_owner");
                return InteractionResult.FAIL;
            }
            if (serverPlayer.isShiftKeyDown()) {
                packToItem(serverPlayer);
            } else {
                openGolemGui(serverPlayer);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    /**
     * Упаковывает живого голема обратно в предмет призыва с сохранением состояния и удаляет сущность из мира.
     *
     * @param owner игрок-владелец голема
     */
    protected void packToItem(ServerPlayer owner) {
        ItemStack summonStack = new ItemStack(getSummonItem());
        summonStack.set(ModDataComponents.GOLEM_SUMMON_DATA.get(), GolemSummonData.fromEntity(this));

        if (!owner.getInventory().add(summonStack)) {
            owner.drop(summonStack, false);
        }

        ModPayloads.sendFeedback(owner, true, "message.golempets.golem.packed");
        this.discard();
    }

    /**
     * Открывает интерфейс управления големом для владельца (на ранних этапах запускает режим привязки хранилища).
     *
     * @param owner игрок-владелец голема
     */
    protected void openGolemGui(ServerPlayer owner) {
        BindingSessionManager.startSession(
            owner, this, BindingSessionManager.BindingMode.REBIND_MAIN);
    }

    /**
     * Переводит голема в состояние {@link GolemState#NEEDS_HELP} и однократно уведомляет владельца о проблеме без спама.
     *
     * @param code     код возникшей проблемы
     * @param detailId дополнительный контекст проблемы (например, ID категории или пустая строка)
     */
    protected void reportProblem(ProblemCode code, String detailId) {
        this.state = GolemState.NEEDS_HELP;
        this.stopReason = code;
        
        if (this.notificationDeduplicator.tryNotify(new NotificationKey(code, detailId))) {
            if (this.level() instanceof ServerLevel serverLevel && this.ownerUuid != null) {
                ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(this.ownerUuid);
                if (owner != null) {
                    String key = "message.golempets.problem." + code.name().toLowerCase(Locale.ROOT);
                    ModPayloads.sendFeedback(owner, false, key);
                }
            }
        }
    }

    /**
     * Помечает проблему устранённой, сбрасывает подавление уведомлений и при отсутствии паузы возвращает голема в {@link GolemState#IDLE}.
     *
     * @param code     код устранённой проблемы
     * @param detailId дополнительный контекст проблемы
     */
    protected void resolveProblem(ProblemCode code, String detailId) {
        this.notificationDeduplicator.resetOnResolved(new NotificationKey(code, detailId));

        if (this.stopReason == code) {
            this.stopReason = null;
            if (!this.pausedByOwner && this.state == GolemState.NEEDS_HELP) {
                this.state = GolemState.IDLE;
            }
        }
    }

    public UUID getOwnerUuid() { return this.ownerUuid; }
    public GolemState getState() { return this.state; }
    public boolean isPausedByOwner() { return this.pausedByOwner; }
    public ProblemCode getStopReason() { return this.stopReason; }
    public String getTaskPhase() { return this.taskPhase; }
    public BlockPos getTargetPos() { return this.targetPos; }
    public boolean isStarterItemsGiven() { return this.starterItemsGiven; }
    public NotificationDeduplicator getNotificationDeduplicator() { return this.notificationDeduplicator; }
    public SimpleContainer getInventory() { return this.inventory; }
    public BlockPos getBoundStoragePos() { return this.boundStoragePos; }

    public void setOwnerUuid(UUID ownerUuid) { this.ownerUuid = ownerUuid; }
    public void setState(GolemState state) { this.state = state; }
    /**
     * Ставит голема на ручную паузу или снимает её, переводя из {@link GolemState#PAUSED} обратно в {@link GolemState#IDLE}.
     *
     * @param pausedByOwner {@code true} для постановки на паузу, {@code false} для возобновления
     */
    public void setPausedByOwner(boolean pausedByOwner) { 
        this.pausedByOwner = pausedByOwner; 
        if (pausedByOwner) { this.state = GolemState.PAUSED; }
        else {
            if (this.state == GolemState.PAUSED) {
                this.state = GolemState.IDLE; 
            }
        }
    }
    public void setStopReason(ProblemCode stopReason) { this.stopReason = stopReason; }
    public void setTaskPhase(String taskPhase) { this.taskPhase = taskPhase; }
    public void setTargetPos(BlockPos targetPos) { this.targetPos = targetPos; }
    public void setStarterItemsGiven(boolean starterItemsGiven) { this.starterItemsGiven = starterItemsGiven; }
    public void setBoundStoragePos(BlockPos boundStoragePos) { this.boundStoragePos = boundStoragePos; }

    /**
     * Выполняет однократную инициализацию голема при первом призыве из свежескрафченного предмета.
     * По умолчанию помечает, что стартовые предметы выданы; профессии могут переопределять метод.
     */
    public void onFirstSummon() {
        setStarterItemsGiven(true);
    }
    /**
     * Периодический хук (раз в секунду) в состоянии {@link GolemState#IDLE} для проверки появления новых задач.
     */
    protected void onIdleTick() {}

    /**
     * Периодический хук (раз в секунду) в состоянии {@link GolemState#NEEDS_HELP} для проверки устранения проблемы.
     */
    protected void onNeedsHelpTick() {}

    /**
     * Записывает специфичные для профессии настройки голема в NBT (используется при упаковке в предмет и сохранении мира).
     *
     * @param tag целевой NBT-тег настроек профессии
     */
    public void writeProfessionData(CompoundTag tag) {}

    /**
     * Считывает специфичные для профессии настройки голема из NBT при восстановлении из предмета или загрузке мира.
     *
     * @param tag NBT-тег с сохранёнными настройками профессии
     */
    public void readProfessionData(CompoundTag tag) {}

    /**
     * Выполняет один шаг рабочей логики конкретной профессии голема.
     */
    protected abstract void tickProfession();

    /**
     * Применяет новое основное хранилище после привязки или перепривязки по ПКМ.
     *
     * @param canonicalPos каноническая позиция привязанного контейнера
     */
    public abstract void onStorageRebound(BlockPos canonicalPos);

    /**
     * Возвращает предмет призыва, соответствующий данной профессии голема.
     *
     * @return предмет призыва для упаковки по {@code Shift + ПКМ}
     */
    public abstract Item getSummonItem();

}
