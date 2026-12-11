package com.xytronix.perplayermemories;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;

public class PerPlayerMemoriesConfig {

    public static final String SHARED_AS_FLOOR = "SharedAsFloor";
    public static final String FRESH = "Fresh";

    public static final BuilderCodec<PerPlayerMemoriesConfig> CODEC = BuilderCodec.builder(
                    PerPlayerMemoriesConfig.class, PerPlayerMemoriesConfig::new)
            .append(
                    new KeyedCodec<>("Migration", Codec.STRING),
                    (config, value) -> config.migration = value,
                    config -> config.migration)
            .add()
            .append(
                    new KeyedCodec<>("TeleporterLimits", Codec.INT_ARRAY),
                    (config, value) -> config.teleporterLimits = value,
                    config -> config.teleporterLimits)
            .add()
            .build();

    private String migration = SHARED_AS_FLOOR;
    private int[] teleporterLimits = new int[0];

    public String getMigration() {
        return migration;
    }

    public int[] getTeleporterLimits() {
        return teleporterLimits;
    }
}
