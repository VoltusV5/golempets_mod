package ru.voltusv.golempets.storage;

public record SlotSnapshot(
    int slot,
    ItemStackView stack
) {
}
