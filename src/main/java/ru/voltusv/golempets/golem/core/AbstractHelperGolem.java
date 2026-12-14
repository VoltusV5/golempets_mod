package ru.voltusv.golempets.golem.core;

import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import ru.voltusv.golempets.golem.core.domain.GolemState;
import ru.voltusv.golempets.golem.core.domain.NotificationDeduplicator;
import net.minecraft.world.entity.player.Player;
import ru.voltusv.golempets.golem.core.domain.ProblemCode;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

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
     * Выполняет один шаг рабочей логики конкретной профессии голема.
     */
    protected abstract void tickProfession();

    /**
     * Применяет новое основное хранилище после привязки или перепривязки по ПКМ.
     *
     * @param canonicalPos каноническая позиция привязанного контейнера
     */
    public abstract void onStorageRebound(BlockPos canonicalPos);

}
