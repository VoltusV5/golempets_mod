package ru.voltusv.golempets;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MAX_GOLEMS = BUILDER
            .comment("Максимальное количество големов у игрока")
            .defineInRange("maxGolems", 3, 1, 100);

    static final ModConfigSpec SPEC = BUILDER.build();
}