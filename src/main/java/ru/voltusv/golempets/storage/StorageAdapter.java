package ru.voltusv.golempets.storage;

import java.util.List;

/**
 * StorageAdapter
 */
public interface StorageAdapter {
    StorageStatus probe(BlockCoords pos);
    ItemStackView insert(BlockCoords pos, ItemStackView stack, boolean simulate);
    List<ItemStackView> extractSlot(BlockCoords pos, int slot, int maxCount, boolean simulate);
    List<ItemStackView> extract(BlockCoords pos, String itemId, int maxCount, boolean simulate);
    int countItem(BlockCoords pos, String itemId);
    List<SlotSnapshot> readSlots(BlockCoords pos);
}
