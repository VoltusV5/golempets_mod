package ru.voltusv.golempets.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import ru.voltusv.golempets.golem.core.domain.GolemState;
import ru.voltusv.golempets.golem.core.domain.OwnershipGuard;
import ru.voltusv.golempets.golem.core.domain.ProblemCode;
import ru.voltusv.golempets.golem.farmer.FarmerGolemEntity;
import ru.voltusv.golempets.golem.farmer.domain.FarmerConfig;
import ru.voltusv.golempets.registry.ModMenus;

/**
 * Серверный и клиентский контейнер интерфейса управления големом-фермером.
 * Содержит 6 слотов голема, 36 слотов инвентаря игрока.
 */
public class FarmerMenu extends AbstractContainerMenu {

    public static final int GOLEM_INVENTORY_SIZE = 6;

    private static final int PLAYER_INV_START = GOLEM_INVENTORY_SIZE;
    private static final int TOTAL_SLOTS = 42;
    private static final double MAX_INTERACT_DISTANCE_SQ = 576.0; // 24 блока

    /** Индекс состояния {@link GolemState} в {@link ContainerData}. */
    public static final int DATA_STATE = 0;
    /** Индекс причины остановки {@link ProblemCode} ({@code -1}, если проблемы нет). */
    public static final int DATA_STOP_REASON = 1;
    /** Индекс флага ручной паузы ({@code 1} — на паузе, {@code 0} — активен). */
    public static final int DATA_PAUSED = 2;
    /** Индекс радиуса рабочей зоны фермера. */
    public static final int DATA_ZONE_RADIUS = 3;
    /** Индекс флага разрешения вспашки ({@code 1} — включено, {@code 0} — выключено). */
    public static final int DATA_TILL_SOIL = 4;
    /** Индекс битовой маски разрешённых культур. */
    public static final int DATA_CROPS_MASK = 5;
    /** Общее количество целочисленных полей, синхронизируемых через {@link ContainerData}. */
    public static final int DATA_COUNT = 6;

    private final FarmerGolemEntity golem;
    private final int entityId;
    private final ContainerData data;

    /**
     * Клиентский конструктор, вызываемый NeoForge через {@code IMenuTypeExtension.create} при открытии экрана.
     * Считывает {@code entityId} и стартовый снимок состояния из сетевого буфера.
     *
     * @param containerId идентификатор открытого окна контейнера
     * @param playerInv   инвентарь игрока
     * @param buf         буфер со стартовыми данными, записанными в {@link #writeOpeningData}
     */
    public FarmerMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(
                containerId,
                playerInv,
                new SimpleContainer(GOLEM_INVENTORY_SIZE),
                null,
                buf.readInt(),
                readInitialData(buf));
    }

    /**
     * Серверный конструктор, подключающий реальный инвентарь и живые поля фермера,
     * а также уведомляющий сущность об открытии GUI.
     *
     * @param containerId идентификатор открытого окна контейнера
     * @param playerInv   инвентарь игрока-владельца
     * @param golem       серверная сущность голема-фермера
     */
    public FarmerMenu(int containerId, Inventory playerInv, FarmerGolemEntity golem) {
        this(containerId, playerInv, golem.getInventory(), golem, golem.getId(), createServerData(golem));
        golem.onGuiOpened();
    }

    private FarmerMenu(
            int containerId,
            Inventory playerInv,
            Container golemInventory,
            FarmerGolemEntity golem,
            int entityId,
            ContainerData data) {
        super(ModMenus.FARMER_MENU.get(), containerId);
        checkContainerSize(golemInventory, GOLEM_INVENTORY_SIZE);
        checkContainerDataCount(data, DATA_COUNT);

        this.golem = golem;
        this.entityId = entityId;
        this.data = data;

        // 6 слотов голема
        for (int i = 0; i < GOLEM_INVENTORY_SIZE; i++) {
            this.addSlot(new Slot(golemInventory, i, 56 + i * 18, 148));
        }

        // 27 слотов основного инвентаря игрока
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 29 + col * 18, 170 + row * 18));
            }
        }

        // 9 слотов хотбара
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 29 + col * 18, 228));
        }

        this.addDataSlots(this.data);
    }

    /**
     * Записывает в буфер открытия {@code entityId} и 6 полей начального состояния фермера.
     *
     * @param buf   выходной сетевой буфер открытия меню
     * @param golem сущность голема-фермера, для которого открывается GUI
     */
    public static void writeOpeningData(RegistryFriendlyByteBuf buf, FarmerGolemEntity golem) {
        buf.writeInt(golem.getId());
        buf.writeInt(golem.getState().ordinal());
        ProblemCode reason = golem.getStopReason();
        buf.writeInt(reason == null ? -1 : reason.ordinal());
        buf.writeInt(golem.isPausedByOwner() ? 1 : 0);
        buf.writeInt(golem.getConfig().zoneRadius());
        buf.writeInt(golem.getConfig().tillSoil() ? 1 : 0);
        buf.writeInt(FarmerConfig.toBitMask(golem.getConfig().allowedCrops()));
    }

    /**
     * Считывает из буфера открытия 6 начальных целочисленных значений в клиентский {@link SimpleContainerData}.
     */
    private static ContainerData readInitialData(RegistryFriendlyByteBuf buf) {
        SimpleContainerData initialData = new SimpleContainerData(DATA_COUNT);
        for (int i = 0; i < DATA_COUNT; i++) {
            initialData.set(i, buf.readInt());
        }
        return initialData;
    }

    /**
     * Создаёт серверный {@link ContainerData}, читающий актуальные поля фермера только для синхронизации на клиент.
     */
    private static ContainerData createServerData(FarmerGolemEntity golem) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case DATA_STATE -> golem.getState().ordinal();
                    case DATA_STOP_REASON -> {
                        ProblemCode reason = golem.getStopReason();
                        yield reason == null ? -1 : reason.ordinal();
                    }
                    case DATA_PAUSED -> golem.isPausedByOwner() ? 1 : 0;
                    case DATA_ZONE_RADIUS -> golem.getConfig().zoneRadius();
                    case DATA_TILL_SOIL -> golem.getConfig().tillSoil() ? 1 : 0;
                    case DATA_CROPS_MASK ->
                        FarmerConfig.toBitMask(golem.getConfig().allowedCrops());
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                // Клиент не меняет значения напрямую — изменения идут через C2S-пакеты
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    /**
     * Переносит стопку по {@code Shift + ЛКМ} между 6 слотами голема и 36 слотами инвентаря игрока.
     *
     * @param player игрок, выполнивший быстрый перенос
     * @param index  индекс исходного слота в контейнере
     * @return копия переносимой стопки до изменения либо {@link ItemStack#EMPTY}, если перенос не удался
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();

            if (index < GOLEM_INVENTORY_SIZE) {
                if (!this.moveItemStackTo(stack, PLAYER_INV_START, TOTAL_SLOTS, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, 0, GOLEM_INVENTORY_SIZE, false)) {
                return ItemStack.EMPTY;
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (stack.getCount() == copy.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, stack);
        }

        return copy;
    }

    /**
     * Проверяет, может ли игрок продолжать держать контейнер открытым.
     *
     * @param player игрок, у которого открыт контейнер
     * @return {@code true}, если контейнер остаётся действительным
     */
    @Override
    public boolean stillValid(Player player) {
        if (this.golem == null) {
            return true;
        }
        return this.golem.isAlive()
                && OwnershipGuard.canManage(player.getUUID(), this.golem.getOwnerUuid())
                && this.golem.distanceToSqr(player) <= MAX_INTERACT_DISTANCE_SQ;
    }

    /**
     * Обрабатывает закрытие контейнера и на сервере уведомляет фермера через {@link FarmerGolemEntity#onGuiClosed()}.
     *
     * @param player игрок, закрывший контейнер
     */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide && this.golem != null) {
            this.golem.onGuiClosed();
        }
    }

    // Публичные геттеры для FarmerScreen
    public int getEntityId() {
        return this.entityId;
    }

    /**
     * Декодирует текущее состояние голема из синхронизированного индекса {@code ordinal}.
     *
     * @return состояние {@link GolemState} либо {@link GolemState#IDLE}, если индекс вышел за допустимые границы
     */
    public GolemState getGolemState() {
        GolemState[] values = GolemState.values();
        int ordinal = this.data.get(DATA_STATE);
        if (ordinal < 0 || ordinal >= values.length) {
            return GolemState.IDLE;
        }
        return values[ordinal];
    }

    /**
     * Декодирует текущую причину остановки голема из синхронизированного индекса.
     *
     * @return код проблемы {@link ProblemCode} либо {@code null}, если проблемы нет
     */
    public ProblemCode getStopReason() {
        ProblemCode[] values = ProblemCode.values();
        int ordinal = this.data.get(DATA_STOP_REASON);
        if (ordinal < 0 || ordinal >= values.length) {
            return null;
        }
        return values[ordinal];
    }

    public boolean isPaused() {
        return this.data.get(DATA_PAUSED) != 0;
    }

    public int getZoneRadius() {
        return this.data.get(DATA_ZONE_RADIUS);
    }

    public boolean isTillSoil() {
        return this.data.get(DATA_TILL_SOIL) != 0;
    }

    public int getCropsMask() {
        return this.data.get(DATA_CROPS_MASK);
    }
}
