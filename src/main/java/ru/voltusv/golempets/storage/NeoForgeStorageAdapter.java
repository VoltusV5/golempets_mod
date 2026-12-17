package ru.voltusv.golempets.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Реализация {@link StorageAdapter} для серверного мира Minecraft поверх NeoForge {@link IItemHandler}.
 * Поддерживает одиночные сундуки, двойные сундуки и бочки, безопасно обрабатывая выгруженные чанки и разрушенные блоки.
 */
public class NeoForgeStorageAdapter implements StorageAdapter {

    private final ServerLevel level;

    /**
     * Создаёт адаптер хранилищ для указанного серверного измерения.
     *
     * @param level серверный мир, в котором выполняется работа с хранилищами
     */
    public NeoForgeStorageAdapter(ServerLevel level) {
        this.level = Objects.requireNonNull(level, "level must not be null");
    }

    private static boolean isSupportedBlock(BlockState state) {
        return state.getBlock() instanceof ChestBlock || state.getBlock() instanceof BarrelBlock;
    }

    /**
     * Безопасно получает NeoForge capability {@link IItemHandler}, предварительно проверяя загрузку чанка и тип контейнера.
     */
    private Optional<IItemHandler> resolveHandler(BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return Optional.empty();
        }
        if (!isSupportedBlock(level.getBlockState(pos))) {
            return Optional.empty();
        }

        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        return Optional.ofNullable(handler);
    }

    @Override
    public StorageStatus probe(BlockCoords pos) {
        if (pos == null) {
            return StorageStatus.MISSING_OR_BROKEN;
        }

        BlockPos blockPos = CanonicalBlockPos.toBlockPos(pos);

        if (!level.isLoaded(blockPos)) {
            return StorageStatus.UNLOADED;
        }

        BlockState state = level.getBlockState(blockPos);

        if (state.isAir()) {
            return StorageStatus.MISSING_OR_BROKEN;
        }

        if (!isSupportedBlock(state)) {
            return StorageStatus.UNSUPPORTED;
        }

        if (resolveHandler(blockPos).isEmpty()) {
            return StorageStatus.MISSING_OR_BROKEN;
        }

        return StorageStatus.AVAILABLE;
    }

    @Override
    public ItemStackView insert(BlockCoords pos, ItemStackView stack, boolean simulate) {
        if (stack == null || stack.isEmpty()) {
            return ItemStackView.empty();
        }

        if (pos == null) {
            return stack;
        }

        ResourceLocation itemId = ResourceLocation.tryParse(stack.itemId());
        if (itemId == null) {
            return stack;
        }

        Item item = BuiltInRegistries.ITEM.get(itemId);
        if (item == Items.AIR) {
            return stack;
        }

        BlockPos blockPos = CanonicalBlockPos.toBlockPos(pos);
        ItemStack minecraftStack = new ItemStack(item, stack.count());

        ItemStack remainder = insertItemStack(blockPos, minecraftStack, simulate);

        if (remainder.isEmpty()) {
            return ItemStackView.empty();
        }

        return new ItemStackView(stack.itemId(), remainder.getCount(), remainder.getMaxStackSize());
    }

    @Override
    public List<ItemStackView> extractSlot(BlockCoords pos, int slot, int maxCount, boolean simulate) {

        if (pos == null || maxCount <= 0 || slot < 0) {
            return List.of();
        }

        BlockPos blockPos = CanonicalBlockPos.toBlockPos(pos);
        Optional<IItemHandler> handlerOptional = resolveHandler(blockPos);
        if (handlerOptional.isEmpty()) {
            return List.of();
        }

        IItemHandler handler = handlerOptional.get();

        if (slot >= handler.getSlots()) {
            return List.of();
        }

        ItemStack extracted = handler.extractItem(slot, maxCount, simulate);

        if (extracted.isEmpty()) {
            return List.of();
        }

        ResourceLocation itemName = BuiltInRegistries.ITEM.getKey(extracted.getItem());

        ItemStackView resultView =
                new ItemStackView(itemName.toString(), extracted.getCount(), extracted.getMaxStackSize());

        return List.of(resultView);
    }

    @Override
    public List<ItemStackView> extract(BlockCoords pos, String itemId, int maxCount, boolean simulate) {
        if (pos == null || maxCount <= 0 || itemId == null || itemId.isEmpty()) {
            return List.of();
        }

        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return List.of();
        }

        Item targetItem = BuiltInRegistries.ITEM.get(id);
        if (targetItem == Items.AIR) {
            return List.of();
        }

        BlockPos blockPos = CanonicalBlockPos.toBlockPos(pos);
        Optional<IItemHandler> handlerOptional = resolveHandler(blockPos);
        if (handlerOptional.isEmpty()) {
            return List.of();
        }
        IItemHandler handler = handlerOptional.get();

        List<ItemStackView> result = new ArrayList<>();
        int remaining = maxCount;

        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (remaining <= 0) {
                break;
            }

            ItemStack stackInSlot = handler.getStackInSlot(slot);
            if (stackInSlot.isEmpty() || !stackInSlot.is(targetItem)) {
                continue;
            }

            ItemStack extracted = handler.extractItem(slot, remaining, simulate);
            if (!extracted.isEmpty()) {
                result.add(new ItemStackView(itemId, extracted.getCount(), extracted.getMaxStackSize()));
            }
            remaining -= extracted.getCount();
        }

        return result;
    }

    @Override
    public int countItem(BlockCoords pos, String itemId) {
        if (pos == null || itemId == null || itemId.isEmpty()) {
            return 0;
        }
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return 0;
        }

        Item targetItem = BuiltInRegistries.ITEM.get(id);
        if (targetItem == Items.AIR) {
            return 0;
        }

        BlockPos blockPos = CanonicalBlockPos.toBlockPos(pos);
        Optional<IItemHandler> handlerOptional = resolveHandler(blockPos);
        if (handlerOptional.isEmpty()) {
            return 0;
        }

        IItemHandler handler = handlerOptional.get();

        int total = 0;

        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stackInSlot = handler.getStackInSlot(slot);
            if (!stackInSlot.isEmpty() && stackInSlot.is(targetItem)) {
                total += stackInSlot.getCount();
            }
        }

        return total;
    }

    @Override
    public List<SlotSnapshot> readSlots(BlockCoords pos) {
        if (pos == null) {
            return List.of();
        }
        BlockPos blockPos = CanonicalBlockPos.toBlockPos(pos);
        Optional<IItemHandler> handlerOptional = resolveHandler(blockPos);
        if (handlerOptional.isEmpty()) {
            return List.of();
        }

        IItemHandler handler = handlerOptional.get();

        List<SlotSnapshot> snapshots = new ArrayList<>();

        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stackInSlot = handler.getStackInSlot(slot);

            ItemStackView view;

            if (stackInSlot.isEmpty()) {
                continue;
            } else {
                String itemId =
                        BuiltInRegistries.ITEM.getKey(stackInSlot.getItem()).toString();
                view = new ItemStackView(itemId, stackInSlot.getCount(), stackInSlot.getMaxStackSize());
            }

            SlotSnapshot slotSnapshot = new SlotSnapshot(slot, view);
            snapshots.add(slotSnapshot);
        }

        return snapshots;
    }

    /**
     * Вставляет реальный {@link ItemStack} в контейнер с сохранением всех {@code DataComponents}
     * (зачарований, прочности, эффектов зелий).
     *
     * @param pos      позиция хранилища
     * @param stack    вставляемая стопка предметов
     * @param simulate если {@code true}, только симулирует вставку без изменения контейнера
     * @return остаток предметов или {@link ItemStack#EMPTY}, если всё поместилось
     */
    public ItemStack insertItemStack(BlockPos pos, ItemStack stack, boolean simulate) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (pos == null) {
            return stack;
        }

        Optional<IItemHandler> handlerOptional = resolveHandler(pos);
        if (handlerOptional.isEmpty()) {
            return stack;
        }

        return ItemHandlerHelper.insertItemStacked(handlerOptional.get(), stack, simulate);
    }

    /**
     * Извлекает реальный {@link ItemStack} из указанного слота с сохранением всех {@code DataComponents}.
     *
     * @param pos      позиция хранилища
     * @param slot     индекс слота
     * @param maxCount максимальное количество извлекаемых предметов
     * @param simulate если {@code true}, только симулирует извлечение
     * @return извлечённая стопка или {@link ItemStack#EMPTY}, если слот пуст либо контейнер недоступен
     */
    public ItemStack extractSlotItemStack(BlockPos pos, int slot, int maxCount, boolean simulate) {
        if (pos == null || maxCount <= 0 || slot < 0) {
            return ItemStack.EMPTY;
        }

        Optional<IItemHandler> handlerOptional = resolveHandler(pos);
        if (handlerOptional.isEmpty()) {
            return ItemStack.EMPTY;
        }

        IItemHandler handler = handlerOptional.get();
        if (slot >= handler.getSlots()) {
            return ItemStack.EMPTY;
        }

        return handler.extractItem(slot, maxCount, simulate);
    }

    /**
     * Извлекает до {@code maxCount} реальных {@link ItemStack} с указанным {@code itemId} из контейнера.
     *
     * @param pos      позиция хранилища
     * @param itemId   строковый идентификатор искомого предмета
     * @param maxCount максимальное суммарное количество извлекаемых предметов
     * @param simulate если {@code true}, только симулирует извлечение без изменения контейнера
     * @return список извлечённых стопок (пустой, если контейнер недоступен или предметов нет)
     */
    public List<ItemStack> extractItemStacks(BlockPos pos, String itemId, int maxCount, boolean simulate) {
        if (pos == null || maxCount <= 0 || itemId == null || itemId.isEmpty()) {
            return List.of();
        }
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return List.of();
        }
        Item targetItem = BuiltInRegistries.ITEM.get(id);
        if (targetItem == Items.AIR) {
            return List.of();
        }

        Optional<IItemHandler> handlerOptional = resolveHandler(pos);
        if (handlerOptional.isEmpty()) {
            return List.of();
        }

        IItemHandler handler = handlerOptional.get();
        List<ItemStack> extractedList = new ArrayList<>();
        int remaining = maxCount;

        for (int slot = 0; slot < handler.getSlots() && remaining > 0; slot++) {
            ItemStack stackInSlot = handler.getStackInSlot(slot);
            if (stackInSlot.isEmpty() || !stackInSlot.is(targetItem)) {
                continue;
            }

            ItemStack extracted = handler.extractItem(slot, remaining, simulate);
            if (!extracted.isEmpty()) {
                extractedList.add(extracted);
                remaining -= extracted.getCount();
            }
        }
        return extractedList;
    }
}
