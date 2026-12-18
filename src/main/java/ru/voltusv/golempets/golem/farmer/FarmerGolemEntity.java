package ru.voltusv.golempets.golem.farmer;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import ru.voltusv.golempets.golem.core.AbstractHelperGolem;
import ru.voltusv.golempets.golem.core.domain.GolemState;
import ru.voltusv.golempets.golem.core.domain.ProblemCode;
import ru.voltusv.golempets.golem.farmer.domain.CropType;
import ru.voltusv.golempets.golem.farmer.domain.FarmAction;
import ru.voltusv.golempets.golem.farmer.domain.FarmActionType;
import ru.voltusv.golempets.golem.farmer.domain.FarmCell;
import ru.voltusv.golempets.golem.farmer.domain.FarmCellKind;
import ru.voltusv.golempets.golem.farmer.domain.FarmPlanner;
import ru.voltusv.golempets.golem.farmer.domain.FarmZoneCalculator;
import ru.voltusv.golempets.golem.farmer.domain.FarmerConfig;
import ru.voltusv.golempets.golem.farmer.domain.FarmerTaskPhase;
import ru.voltusv.golempets.golem.farmer.domain.ZoneBounds;
import ru.voltusv.golempets.network.FarmerMenu;
import ru.voltusv.golempets.registry.ModItems;
import ru.voltusv.golempets.storage.BlockCoords;
import ru.voltusv.golempets.storage.CanonicalBlockPos;
import ru.voltusv.golempets.storage.ItemStackView;
import ru.voltusv.golempets.storage.NeoForgeStorageAdapter;
import ru.voltusv.golempets.storage.StorageStatus;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Сущность голема-фермера, автоматизирующего вспашку, посадку и сбор урожая вокруг привязанного хранилища.
 */
public class FarmerGolemEntity extends AbstractHelperGolem implements GeoEntity {
    private static final String MOVEMENT_CONTROLLER = "movement";
    private static final String ACTION_CONTROLLER = "action";

    private static final String ANIM_SPAWN = "spawn";
    private static final String ANIM_TILL = "till";
    private static final String ANIM_PLANT = "plant";
    private static final String ANIM_HARVEST = "harvest";
    private static final String ANIM_CHEST = "chest";

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation PAUSED_ANIM = RawAnimation.begin().thenLoop("paused");
    private static final RawAnimation NEEDS_HELP_ANIM = RawAnimation.begin().thenLoop("needs_help");

    private static final RawAnimation SPAWN_ANIM = RawAnimation.begin().thenPlay(ANIM_SPAWN);
    private static final RawAnimation TILL_ANIM = RawAnimation.begin().thenPlay(ANIM_TILL);
    private static final RawAnimation PLANT_ANIM = RawAnimation.begin().thenPlay(ANIM_PLANT);
    private static final RawAnimation HARVEST_ANIM = RawAnimation.begin().thenPlay(ANIM_HARVEST);
    private static final RawAnimation CHEST_ANIM = RawAnimation.begin().thenPlay(ANIM_CHEST);

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private boolean pendingSpawnAnim = false;

    private FarmerConfig config = FarmerConfig.defaultConfig();
    private FarmAction currentAction = null;
    private int actionCooldown = 0;
    private int stuckTicks = 0;
    private BlockPos lastMovePos = null;
    private final Map<BlockPos, Long> unreachableCooldowns = new HashMap<>();
    private static final long UNREACHABLE_COOLDOWN_TICKS = 1200L; // 60 секунд

    private int guiOpenCount = 0;

    /**
     * Создаёт сущность голема-фермера и запрещает его навигации заходить в воду.
     *
     * @param entityType зарегистрированный тип сущности
     * @param level      мир, в котором создаётся сущность
     */
    public FarmerGolemEntity(EntityType<? extends FarmerGolemEntity> entityType, Level level) {
        super(entityType, level);
        this.setPathfindingMalus(PathType.WATER, -1.0F);
    }

    /**
     * Запускает отложенную на пару тиков анимацию появления, чтобы клиент успел получить пакет создания сущности.
     */
    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.pendingSpawnAnim && this.tickCount >= 2) {
            this.pendingSpawnAnim = false;
            this.triggerAnim(ACTION_CONTROLLER, ANIM_SPAWN);
        }
    }

    /**
     * Регистрирует два контроллера анимаций GeckoLib: базовый {@code movement} (циклы)
     * и {@code action} (разовые действия, запускаемые с сервера через {@code triggerAnim}).
     *
     * @param controllers реестр контроллеров анимаций сущности
     */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, MOVEMENT_CONTROLLER, 3, this::handleMovementAnimation));
        controllers.add(new AnimationController<>(this, ACTION_CONTROLLER, 0, state -> PlayState.STOP)
                .triggerableAnim(ANIM_SPAWN, SPAWN_ANIM)
                .triggerableAnim(ANIM_TILL, TILL_ANIM)
                .triggerableAnim(ANIM_PLANT, PLANT_ANIM)
                .triggerableAnim(ANIM_HARVEST, HARVEST_ANIM)
                .triggerableAnim(ANIM_CHEST, CHEST_ANIM));
    }

    /**
     * Выбирает текущую циклическую анимацию ({@code paused}, {@code needs_help}, {@code walk} или {@code idle})
     * по синхронизированному состоянию и движению голема.
     */
    private PlayState handleMovementAnimation(AnimationState<FarmerGolemEntity> state) {
        GolemState currentState = getSyncedState();
        if (currentState == GolemState.PAUSED) {
            return state.setAndContinue(PAUSED_ANIM);
        }
        if (currentState == GolemState.NEEDS_HELP) {
            return state.setAndContinue(NEEDS_HELP_ANIM);
        }
        if (state.isMoving()) {
            return state.setAndContinue(WALK_ANIM);
        }
        return state.setAndContinue(IDLE_ANIM);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    /** Фиксирует открытие GUI управления (при значении больше нуля голем стоит на месте). */
    public void onGuiOpened() {
        this.guiOpenCount++;
    }

    /** Фиксирует закрытие GUI управления. */
    public void onGuiClosed() {
        this.guiOpenCount = Math.max(0, this.guiOpenCount - 1);
    }

    /**
     * Запрещает голему-фермеру вытаптывать вспаханные грядки при прыжках и падении.
     *
     * @return всегда {@code false}
     */
    @Override
    public boolean canTrample(BlockState state, BlockPos pos, float fallDistance) {
        return false;
    }

    /**
     * Сканирует квадратную рабочую зону на уровне {@code storage.y - 1} и формирует снимок клеток для планировщика
     */
    private List<FarmCell> scanFarmGrid(ServerLevel level, BlockPos storagePos) {
        ZoneBounds bounds =
                FarmZoneCalculator.computeBounds(CanonicalBlockPos.toBlockCoords(storagePos), this.config.zoneRadius());

        List<FarmCell> cells = new ArrayList<>();
        long gameTime = level.getGameTime();

        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                BlockPos groundPos = new BlockPos(x, bounds.y(), z);
                BlockCoords cellCoords = CanonicalBlockPos.toBlockCoords(groundPos);

                // Если клетка недавно оказалась недоступной (например, за забором) — временно пропускаем её
                Long blockedUntil = this.unreachableCooldowns.get(groundPos);
                if (blockedUntil != null) {
                    if (gameTime < blockedUntil) {
                        cells.add(new FarmCell(cellCoords, FarmCellKind.BLOCKED_OR_WATER, null));
                        continue;
                    }
                    this.unreachableCooldowns.remove(groundPos);
                }

                BlockState groundState = level.getBlockState(groundPos);
                BlockState aboveState = level.getBlockState(groundPos.above()); // above - выше

                // FarmBlock - вспаханная грядка
                if (groundState.getBlock() instanceof FarmBlock) {
                    if (aboveState.isAir()) {
                        cells.add(new FarmCell(cellCoords, FarmCellKind.EMPTY_FARMLAND, null));
                    } else if (aboveState.getBlock() instanceof CropBlock cropBlock) {
                        CropType cropType = FarmerCropHelper.toCropType(cropBlock);
                        if (cropType != null) {
                            FarmCellKind kind;
                            if (cropBlock.isMaxAge(aboveState)) {
                                kind = FarmCellKind.MATURE_CROP;
                            } else {
                                kind = FarmCellKind.GROWING_CROP;
                            }
                            cells.add(new FarmCell(cellCoords, kind, cropType));
                        } else {
                            cells.add(new FarmCell(cellCoords, FarmCellKind.BLOCKED_OR_WATER, null));
                        }
                    } else {
                        cells.add(new FarmCell(cellCoords, FarmCellKind.BLOCKED_OR_WATER, null));
                    }
                } else if ((groundState.is(Blocks.DIRT)
                                || groundState.is(Blocks.GRASS_BLOCK)
                                || groundState.is(Blocks.DIRT_PATH))
                        && isClearForTill(aboveState)) {
                    cells.add(new FarmCell(cellCoords, FarmCellKind.TILLABLE_SOIL, null));
                } else {
                    cells.add(new FarmCell(cellCoords, FarmCellKind.BLOCKED_OR_WATER, null));
                }
            }
        }
        return cells;
    }

    /**
     * Обновляет конфигурацию фермера; при передаче {@code null} сбрасывает к значениям по умолчанию.
     *
     * @param config новая конфигурация фермера
     */
    public void setConfig(FarmerConfig config) {
        FarmerConfig nextConfig = (config == null) ? FarmerConfig.defaultConfig() : config;
        if (nextConfig.equals(this.config)) {
            return;
        }

        this.config = nextConfig;
        this.currentAction = null;
        this.stuckTicks = 0;
        this.lastMovePos = null;
        this.unreachableCooldowns.clear();
        setTargetPos(null);
        this.getNavigation().stop();
    }

    public FarmerConfig getConfig() {
        return this.config;
    }

    /**
     * Сохраняет настройки фермера в NBT.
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

    /**
     * Выполняет один шаг рабочего цикла фермера: проверяет целостность сундука, запрашивает план у {@link FarmPlanner},
     * отсеивает недостижимые грядки, перемещается к цели и выполняет действие после повторной проверки блока.
     */
    @Override
    protected void tickProfession() {
        // 1. Работаем только на сервере и выдерживаем паузу между действиями
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (this.guiOpenCount > 0) {
            this.getNavigation().stop();
            return;
        }
        if (this.actionCooldown > 0) {
            this.actionCooldown--;
            return;
        }

        // 2. Проверяем, цело ли и доступно ли привязанное хранилище
        BlockPos storagePos = getBoundStoragePos();
        NeoForgeStorageAdapter adapter = new NeoForgeStorageAdapter(serverLevel);
        if (storagePos == null
                || adapter.probe(CanonicalBlockPos.toBlockCoords(storagePos)) != StorageStatus.AVAILABLE) {
            this.currentAction = null;
            this.stuckTicks = 0;
            this.getNavigation().stop();
            reportProblem(ProblemCode.STORAGE_BROKEN, "");
            return;
        }
        // 3. Если текущей задачи нет — просим планировщик выбрать следующую
        if (this.currentAction == null) {
            FarmAction next = FarmPlanner.selectNextAction(
                    scanFarmGrid(serverLevel, storagePos),
                    this.config,
                    FarmerCropHelper.snapshotInventory(getInventory()),
                    FarmerCropHelper.readChestSeeds(adapter, storagePos),
                    CanonicalBlockPos.toBlockCoords(this.blockPosition()));

            if (next.type() == FarmActionType.NO_SEEDS) {
                this.getNavigation().stop();
                setTargetPos(null);
                reportProblem(ProblemCode.NO_SEEDS, "");
                return;
            }

            if (next.type() == FarmActionType.REST) {
                // Если отошли дальше 3 блоков — возвращаемся к сундуку, иначе переходим в IDLE
                if (this.distanceToSqr(Vec3.atCenterOf(storagePos)) > 9.0) {
                    navigateTo(storagePos, true);
                    this.actionCooldown = 10;
                    setTaskPhase(FarmerTaskPhase.RETURN_TO_CHEST.name());
                    setTargetPos(storagePos);
                } else {
                    this.getNavigation().stop();
                    setState(GolemState.IDLE);
                    setTaskPhase(FarmerTaskPhase.NONE.name());
                    setTargetPos(null);
                }
                return;
            }
            // Отсеиваем недостижимые грядки до начала движения
            BlockPos nextTarget = resolveMoveTarget(next, storagePos);
            if (isFieldAction(next.type()) && !canReachField(nextTarget)) {
                this.unreachableCooldowns.put(nextTarget, serverLevel.getGameTime() + UNREACHABLE_COOLDOWN_TICKS);
                this.actionCooldown = 1;
                return;
            }

            this.currentAction = next;
            this.stuckTicks = 0;
            this.lastMovePos = null;
            setTaskPhase(next.type().name());
            setTargetPos(resolveMoveTarget(next, storagePos));
        }

        // 4. Идём к цели: сундук или клетка грядки
        BlockPos moveTarget = resolveMoveTarget(this.currentAction, storagePos);
        boolean isField = isFieldAction(this.currentAction.type());
        double maxReachSq = isField ? 2.56 : 4.5;

        if (this.distanceToSqr(Vec3.atCenterOf(moveTarget)) > maxReachSq) {
            BlockPos currentPos = this.blockPosition();
            boolean isFirstStep = (this.lastMovePos == null);

            if (isFirstStep || !currentPos.equals(this.lastMovePos)) {
                this.lastMovePos = currentPos;
                this.stuckTicks = 0;
            } else {
                this.stuckTicks++;
            }

            boolean shouldRepath =
                    isFirstStep || this.getNavigation().isDone() || (this.stuckTicks > 0 && this.stuckTicks % 10 == 0);

            boolean pathFound = true;
            if (shouldRepath) {
                pathFound = navigateTo(moveTarget, !isField);
            }

            // Если путь не строится или голем застрял больше ~4 секунд — пропускаем клетку поля
            if (!pathFound || this.stuckTicks > 80) {
                if (isField) {
                    this.unreachableCooldowns.put(moveTarget, serverLevel.getGameTime() + UNREACHABLE_COOLDOWN_TICKS);
                }
                this.currentAction = null;
                this.stuckTicks = 0;
                this.lastMovePos = null;
                this.actionCooldown = 10;
                this.getNavigation().stop();
                setTargetPos(null);
            }
            return;
        }
        // 5. Дошли до места: останавливаемся, перепроверяем блок и выполняем действие
        this.getNavigation().stop();
        revalidateAndExecute(serverLevel, adapter, storagePos, this.currentAction);
        this.currentAction = null;
        this.stuckTicks = 0;
        this.lastMovePos = null;
        this.actionCooldown = 10;
        setTargetPos(null);
    }

    /**
     * Строит достижимый маршрут
     */
    private boolean navigateTo(BlockPos target, boolean isStorage) {
        if (isStorage) {
            Path path = this.getNavigation().createPath(target, 1);
            return path != null && path.canReach() && this.getNavigation().moveTo(path, 1.0);
        }
        BlockPos golemPos = this.blockPosition();
        if (golemPos.equals(target) || golemPos.equals(target.above())) {
            return true;
        }
        Path path = this.getNavigation().createPath(target.above(), 0);
        return path != null && path.canReach() && this.getNavigation().moveTo(path, 1.0);
    }

    /** Возвращает целевую позицию для движения: сундук или клетку поля. */
    private static BlockPos resolveMoveTarget(FarmAction action, BlockPos storagePos) {
        if (action.type() == FarmActionType.DEPOSIT
                || action.type() == FarmActionType.RESTOCK_SEEDS
                || action.targetPos() == null) {
            return storagePos;
        }
        return CanonicalBlockPos.toBlockPos(action.targetPos());
    }

    /** Проверяет, выполняется ли действие непосредственно на клетке поля. */
    private static boolean isFieldAction(FarmActionType type) {
        return type == FarmActionType.HARVEST || type == FarmActionType.PLANT || type == FarmActionType.TILL;
    }

    /**
     * Диспетчеризует запланированное действие после прибытия к цели с повторной проверкой состояния блока/сундука.
     */
    private void revalidateAndExecute(
            ServerLevel level, NeoForgeStorageAdapter adapter, BlockPos storagePos, FarmAction action) {
        switch (action.type()) {
            case TILL -> {
                if (action.targetPos() != null) {
                    executeTill(level, CanonicalBlockPos.toBlockPos(action.targetPos()));
                }
            }
            case PLANT -> {
                if (action.targetPos() != null) {
                    executePlant(level, CanonicalBlockPos.toBlockPos(action.targetPos()), action.crop());
                }
            }
            case HARVEST -> {
                if (action.targetPos() != null) {
                    executeHarvest(level, CanonicalBlockPos.toBlockPos(action.targetPos()));
                }
            }
            case DEPOSIT -> depositSurplus(adapter, storagePos);
            case RESTOCK_SEEDS -> restockSeeds(adapter, storagePos, action.crop());
            default -> {}
        }
    }

    /**
     * Перепроверяет землю и вспахивает её в грядку, предварительно убирая траву сверху.
     */
    private void executeTill(ServerLevel level, BlockPos target) {
        BlockState groundState = level.getBlockState(target);
        BlockPos abovePos = target.above();
        BlockState aboveState = level.getBlockState(abovePos);
        boolean isTillable =
                groundState.is(Blocks.DIRT) || groundState.is(Blocks.GRASS_BLOCK) || groundState.is(Blocks.DIRT_PATH);

        if (isTillable && isClearForTill(aboveState)) {
            if (!aboveState.isAir()) {
                level.destroyBlock(abovePos, false);
            }
            level.setBlock(target, Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, target, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.triggerAnim(ACTION_CONTROLLER, ANIM_TILL);
        }
    }

    /**
     * Перепроверяет пустую грядку и разрешение культуры, списывает 1 семя из инвентаря и высаживает посев.
     */
    private void executePlant(ServerLevel level, BlockPos target, CropType crop) {
        if (crop == null || !this.config.allowedCrops().contains(crop)) {
            return;
        }

        BlockState groundState = level.getBlockState(target);
        BlockPos abovePos = target.above();
        if (!(groundState.getBlock() instanceof FarmBlock)
                || !level.getBlockState(abovePos).isAir()) {
            return;
        }
        Item seedItem = FarmerCropHelper.toSeedItem(crop);
        if (consumeOneSeed(seedItem)) {
            Block cropBlock = FarmerCropHelper.toCropBlock(crop);
            level.setBlock(abovePos, cropBlock.defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, abovePos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.triggerAnim(ACTION_CONTROLLER, ANIM_PLANT);
        }
    }

    /**
     * Перепроверяет спелость культуры, снимает дроп без выпадения на землю и складывает его в инвентарь голема.
     */
    private void executeHarvest(ServerLevel level, BlockPos target) {
        BlockPos abovePos = target.above();
        BlockState aboveState = level.getBlockState(abovePos);

        if (aboveState.getBlock() instanceof CropBlock cropBlock
                && FarmerCropHelper.toCropType(cropBlock) != null
                && cropBlock.isMaxAge(aboveState)) {
            List<ItemStack> drops = Block.getDrops(aboveState, level, abovePos, null, this, ItemStack.EMPTY);
            level.destroyBlock(abovePos, false);

            for (ItemStack drop : drops) {
                ItemStack leftover = getInventory().addItem(drop);
                if (!leftover.isEmpty()) {
                    this.spawnAtLocation(leftover);
                }
            }
            this.triggerAnim(ACTION_CONTROLLER, ANIM_HARVEST);
        }
    }

    /**
     * Проверяет, появился ли в зоне достижимый спелый урожай.
     */
    private boolean hasReachableMatureCrop(ServerLevel level, BlockPos storagePos) {
        List<FarmCell> grid = scanFarmGrid(level, storagePos);
        for (FarmCell cell : grid) {
            if (cell.kind() == FarmCellKind.MATURE_CROP && canReachField(CanonicalBlockPos.toBlockPos(cell.pos()))) {
                return true;
            }
        }
        return false;
    }

    /** Ищет и списывает 1 семя указанного типа из инвентаря голема. */
    private boolean consumeOneSeed(Item seedItem) {
        SimpleContainer inv = getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(seedItem)) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    inv.setItem(i, ItemStack.EMPTY);
                }
                inv.setChanged();
                return true;
            }
        }
        return false;
    }

    /**
     * Выгружает излишки урожая из 6 слотов в привязанный сундук.
     * При нехватке места переводит голема в {@link ProblemCode#STORAGE_FULL}.
     */
    private void depositSurplus(NeoForgeStorageAdapter adapter, BlockPos storagePos) {
        SimpleContainer inv = getInventory();
        Map<String, Integer> totalCountsById = countInventoryItemsById(inv);
        boolean anyInserted = false;
        boolean anyFailed = false;

        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }

            String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            ItemStackView view = new ItemStackView(itemId, stack.getCount(), stack.getMaxStackSize());
            int totalOfItem = totalCountsById.getOrDefault(itemId, 0);
            int amountToDeposit = FarmPlanner.computeDepositAmount(view, totalOfItem, this.config);

            if (amountToDeposit <= 0) {
                continue;
            }

            ItemStack toInsert = stack.copyWithCount(amountToDeposit);
            ItemStack leftover = adapter.insertItemStack(storagePos, toInsert, false);
            int inserted = amountToDeposit - leftover.getCount();

            if (inserted > 0) {
                anyInserted = true;
                stack.shrink(inserted);
                if (stack.isEmpty()) {
                    inv.setItem(i, ItemStack.EMPTY);
                }
                totalCountsById.put(itemId, Math.max(0, totalOfItem - inserted));
            }
            if (inserted < amountToDeposit) {
                anyFailed = true;
            }
        }
        inv.setChanged();

        if (anyInserted) {
            this.triggerAnim(ACTION_CONTROLLER, ANIM_CHEST);
        }

        if (anyFailed) {
            reportProblem(ProblemCode.STORAGE_FULL, "");
        } else {
            resolveProblem(ProblemCode.STORAGE_FULL, "");
        }
    }

    /**
     * Забирает до 16 семян указанной культуры из привязанного сундука; не поместившийся остаток возвращает обратно.
     */
    private void restockSeeds(NeoForgeStorageAdapter adapter, BlockPos storagePos, CropType crop) {
        if (crop == null) {
            return;
        }

        SimpleContainer inv = getInventory();
        List<ItemStack> extractedStacks = adapter.extractItemStacks(storagePos, crop.getSeedItemId(), 16, false);
        boolean anyAdded = false;

        for (ItemStack extracted : extractedStacks) {
            int taken = extracted.getCount();
            ItemStack leftover = inv.addItem(extracted);
            if (leftover.getCount() < taken) {
                anyAdded = true;
            }
            if (!leftover.isEmpty()) {
                ItemStack unreturned = adapter.insertItemStack(storagePos, leftover, false);
                if (!unreturned.isEmpty()) {
                    this.spawnAtLocation(unreturned);
                }
            }
        }

        inv.setChanged();
        if (anyAdded) {
            this.triggerAnim(ACTION_CONTROLLER, ANIM_CHEST);
        }
    }

    /**
     * В состоянии покоя периодически проверяет хранилище и наличие новых задач.
     */
    @Override
    protected void onIdleTick() {
        if (!(this.level() instanceof ServerLevel serverLevel) || this.tickCount % 20 != 0) {
            return;
        }
        BlockPos storagePos = getBoundStoragePos();
        if (storagePos == null) {
            return;
        }

        NeoForgeStorageAdapter adapter = new NeoForgeStorageAdapter(serverLevel);
        if (adapter.probe(CanonicalBlockPos.toBlockCoords(storagePos)) != StorageStatus.AVAILABLE) {
            reportProblem(ProblemCode.STORAGE_BROKEN, "");
            return;
        }

        FarmAction next = FarmPlanner.selectNextAction(
                scanFarmGrid(serverLevel, storagePos),
                this.config,
                FarmerCropHelper.snapshotInventory(getInventory()),
                FarmerCropHelper.readChestSeeds(adapter, storagePos),
                CanonicalBlockPos.toBlockCoords(this.blockPosition()));

        if (next.type() == FarmActionType.NO_SEEDS) {
            reportProblem(ProblemCode.NO_SEEDS, "");
        } else if (next.type() != FarmActionType.REST) {
            setState(GolemState.WORKING);
        }
    }

    /**
     * В состоянии {@link GolemState#NEEDS_HELP} периодически проверяет устранение текущей причины остановки
     */
    @Override
    protected void onNeedsHelpTick() {
        if (!(this.level() instanceof ServerLevel serverLevel) || this.tickCount % 20 != 0) {
            return;
        }

        ProblemCode reason = getStopReason();
        if (reason == null) {
            return;
        }

        BlockPos storagePos = getBoundStoragePos();
        NeoForgeStorageAdapter adapter = new NeoForgeStorageAdapter(serverLevel);
        boolean storageAvailable = storagePos != null
                && adapter.probe(CanonicalBlockPos.toBlockCoords(storagePos)) == StorageStatus.AVAILABLE;

        switch (reason) {
            case STORAGE_BROKEN -> {
                if (storageAvailable) {
                    resolveProblem(ProblemCode.STORAGE_BROKEN, "");
                }
            }
            case STORAGE_FULL -> {
                if (storageAvailable && canResumeAfterFull(adapter, storagePos)) {
                    resolveProblem(ProblemCode.STORAGE_FULL, "");
                }
            }
            case NO_SEEDS -> {
                if (hasAnyAllowedSeeds(adapter, storagePos, storageAvailable)
                        || (storageAvailable && hasReachableMatureCrop(serverLevel, storagePos))) {
                    resolveProblem(ProblemCode.NO_SEEDS, "");
                }
            }
            default -> {}
        }
    }

    /**
     * Симулирует вставку накопившихся излишков, чтобы проверить, появилось ли в сундуке место после {@code STORAGE_FULL}.
     */
    private boolean canResumeAfterFull(NeoForgeStorageAdapter adapter, BlockPos storagePos) {
        SimpleContainer inv = getInventory();
        Map<String, Integer> totalCountsById = countInventoryItemsById(inv);
        boolean hasDepositable = false;

        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }

            String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            ItemStackView view = new ItemStackView(itemId, stack.getCount(), stack.getMaxStackSize());
            int amount = FarmPlanner.computeDepositAmount(view, totalCountsById.getOrDefault(itemId, 0), this.config);

            if (amount <= 0) {
                continue;
            }

            hasDepositable = true;
            ItemStack leftover = adapter.insertItemStack(storagePos, stack.copyWithCount(amount), true);
            if (leftover.getCount() < amount) {
                return true;
            }
        }
        // Если выгружать вообще больше нечего
        return !hasDepositable;
    }

    /**
     * Пропускает воздух и заменяемую траву/папоротники.
     */
    private static boolean isClearForTill(BlockState state) {
        return state.isAir() || (state.canBeReplaced() && state.getFluidState().isEmpty());
    }

    /**
     * Проверяет реальную физическую достижимость клетки над грядкой.
     */
    private boolean canReachField(BlockPos groundPos) {
        BlockPos golemPos = this.blockPosition();
        if (golemPos.equals(groundPos) || golemPos.equals(groundPos.above())) {
            return true;
        }
        Path path = this.getNavigation().createPath(groundPos.above(), 0);
        return path != null && path.canReach();
    }

    /**
     * Проверяет, есть ли хотя бы одно семя любой разрешённой культуры у голема или в привязанном сундуке.
     */
    private boolean hasAnyAllowedSeeds(NeoForgeStorageAdapter adapter, BlockPos storagePos, boolean storageAvailable) {
        Map<String, Integer> golemCounts = countInventoryItemsById(getInventory());
        Map<CropType, Integer> chestSeeds =
                storageAvailable ? FarmerCropHelper.readChestSeeds(adapter, storagePos) : Map.of();

        for (CropType crop : this.config.allowedCrops()) {
            if (golemCounts.getOrDefault(crop.getSeedItemId(), 0) > 0 || chestSeeds.getOrDefault(crop, 0) > 0) {
                return true;
            }
        }
        return false;
    }

    /** Подсчитывает суммарное количество каждого предмета в инвентаре по его строковому ID. */
    private static Map<String, Integer> countInventoryItemsById(SimpleContainer inv) {
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty()) {
                String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                counts.merge(itemId, stack.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    /**
     * Перепривязывает фермера к новому хранилищу, сбрасывает текущую задачу, навигацию и кэш недостижимых клеток,
     * а также снимает проблему {@link ProblemCode#STORAGE_BROKEN}.
     *
     * @param canonicalPos каноническая позиция нового привязанного контейнера
     */
    @Override
    public void onStorageRebound(BlockPos canonicalPos) {
        setBoundStoragePos(canonicalPos);
        this.currentAction = null;
        this.stuckTicks = 0;
        this.lastMovePos = null;
        this.unreachableCooldowns.clear();
        this.getNavigation().stop();
        resolveProblem(ProblemCode.STORAGE_BROKEN, "");
    }

    @Override
    public void onSummoned() {
        this.pendingSpawnAnim = true;
    }

    /**
     * При первом призыве выдаёт голему-фермеру 16 стартовых семян пшеницы.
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

    /**
     * Открывает владельцу серверный контейнер {@link FarmerMenu} и передаёт клиенту стартовый снимок состояния фермера.
     *
     * @param owner игрок-владелец голема
     */
    @Override
    protected void openGolemGui(ServerPlayer owner) {
        Component title =
                this.hasCustomName() ? this.getDisplayName() : Component.translatable("gui.golempets.farmer.title");

        owner.openMenu(
                new SimpleMenuProvider(
                        (containerId, playerInventory, player) -> new FarmerMenu(containerId, playerInventory, this),
                        title),
                buf -> FarmerMenu.writeOpeningData(buf, this));
    }
}
