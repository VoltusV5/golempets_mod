package ru.voltusv.golempets.golem.farmer.domain;

/**
 * Поддерживаемые сельскохозяйственные культуры голема-фермера и их строковые ID семян и урожая.
 */
public enum CropType {
    WHEAT("minecraft:wheat_seeds", "minecraft:wheat"),
    CARROT("minecraft:carrot", "minecraft:carrot"),
    POTATO("minecraft:potato", "minecraft:potato"),
    BEETROOT("minecraft:beetroot_seeds", "minecraft:beetroot");

    private final String seedItemId;
    private final String harvestItemId;

    CropType(String seedItemId, String harvestItemId) {
        this.seedItemId = seedItemId;
        this.harvestItemId = harvestItemId;
    }

    public String getSeedItemId() {
        return this.seedItemId;
    }

    public String getHarvestItemId() {
        return this.harvestItemId;
    }

    /**
     * Проверяет, совпадает ли предмет урожая с посадочным материалом (актуально для моркови и картофеля).
     *
     * @return {@code true}, если один и тот же предмет используется и как семя, и как урожай
     */
    public boolean isSeedSameAsHarvest() {
        return this.seedItemId.equals(this.harvestItemId);
    }
}
