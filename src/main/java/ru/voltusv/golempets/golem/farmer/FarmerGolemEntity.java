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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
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
import ru.voltusv.golempets.registry.ModItems;
import ru.voltusv.golempets.storage.BlockCoords;
import ru.voltusv.golempets.storage.CanonicalBlockPos;
import ru.voltusv.golempets.storage.ItemStackView;
import ru.voltusv.golempets.storage.NeoForgeStorageAdapter;
import ru.voltusv.golempets.storage.StorageStatus;

/**
 * Сущность голема-фермера, автоматизирующего вспашку, посадку и сбор урожая вокруг привязанного хранилища.
 */
public class FarmerGolemEntity extends AbstractHelperGolem {
    private FarmerConfig config = FarmerConfig.defaultConfig();
    private FarmAction currentAction = null;
    private int actionCooldown = 0;
    private int stuckTicks = 0;
    private BlockPos lastMovePos = null;
    private final Map<BlockPos, Long> unreachableCooldowns = new HashMap<>();
    private static final long UNREACHABLE_COOLDOWN_TICKS = 1200L; // 60 секунд

    public FarmerGolemEntity(EntityType<? extends FarmerGolemEntity> entityType, Level level) {
        super(entityType, level);
        this.setPathfindingMalus(PathType.WATER, -1.0F);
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
     * Сканирует квадратную рабочую зону на уровне {@code storage.y - 1} и формирует снимок клеток для планировщика,
     * временно помечая клетки из {@code unreachableCooldowns} как недоступные.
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

        // 4. Идём к цели: сундук (для выгрузки/добора семян) или клетка грядки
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
     * Строит достижимый маршрут: к сундуку — сбоку (радиус 1), к грядке — точно на клетку над почвой ({@code canReach()}).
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

    private static BlockPos resolveMoveTarget(FarmAction action, BlockPos storagePos) {
        if (action.type() == FarmActionType.DEPOSIT
                || action.type() == FarmActionType.RESTOCK_SEEDS
                || action.targetPos() == null) {
            return storagePos;
        }
        return CanonicalBlockPos.toBlockPos(action.targetPos());
    }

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
     * Перепроверяет землю и вспахивает её в грядку, предварительно убирая заменяемую траву или папоротник сверху.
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
        }
    }

    /**
     * Проверяет, появился ли в зоне достижимый спелый урожай (позволяет выйти из {@code NO_SEEDS}, собрав новые семена).
     */
    private boolean hasReachableMatureCrop(ServerLevel level, BlockPos storagePos) {
    List<FarmCell> grid = scanFarmGrid(level, storagePos);
    for (FarmCell cell : grid) {
        if (cell.kind() == FarmCellKind.MATURE_CROP
                && canReachField(CanonicalBlockPos.toBlockPos(cell.pos()))) {
            return true;
        }
    }
    return false;
}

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
     * Выгружает излишки урожая из 6 слотов в привязанный сундук с учётом посадочного запаса {@link FarmPlanner#MIN_SEED_RESERVE}.
     * При нехватке места переводит голема в {@link ProblemCode#STORAGE_FULL}.
     */
    private void depositSurplus(NeoForgeStorageAdapter adapter, BlockPos storagePos) {
        SimpleContainer inv = getInventory();
        Map<String, Integer> totalCountsById = countInventoryItemsById(inv);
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

        for (ItemStack extracted : extractedStacks) {
            ItemStack leftover = inv.addItem(extracted);
            if (!leftover.isEmpty()) {
                ItemStack unreturned = adapter.insertItemStack(storagePos, leftover, false);
                if (!unreturned.isEmpty()) {
                    this.spawnAtLocation(unreturned);
                }
            }
        }

        inv.setChanged();
    }

    /**
     * В состоянии покоя периодически проверяет хранилище и наличие новых задач на участке для возвращения в {@link GolemState#WORKING}.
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
     * (восстановление сундука, освобождение места или появление семян/спелого урожая).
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
        // Если выгружать вообще больше нечего (например, игрок сам забрал урожай), тоже возвращаемся в работу
        return !hasDepositable;
    }

    /**
     * Пропускает воздух и заменяемую траву/папоротники, но не жидкости (воду, лаву), цветы и факелы.
     */
    private static boolean isClearForTill(BlockState state) {
        return state.isAir() || (state.canBeReplaced() && state.getFluidState().isEmpty());
    }

    /**
     * Проверяет реальную физическую достижимость клетки над грядкой (отсекает частичные пути до заборов и стен).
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
