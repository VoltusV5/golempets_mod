package ru.voltusv.golempets.storage;

public record ItemStackView (
    String itemId,
    int count,
    int maxStackSize
) {
    public static final ItemStackView EMPTY = new ItemStackView(
        "", 0, 0
    );

    public boolean isEmpty() {
        return count <= 0 || itemId == null || itemId.isEmpty();
    }

    public static ItemStackView empty() {
        return EMPTY;
    }
}
