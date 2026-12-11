package com.xytronix.perplayermemories;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.util.Config;
import com.xytronix.perplayermemories.early.MemoriesOptions;
import com.xytronix.perplayermemories.early.PerPlayerMemories;
import com.xytronix.perplayermemories.early.PlayerPlacements;
import com.xytronix.perplayermemories.early.SaveScheduler;
import java.nio.file.Files;
import javax.annotation.Nonnull;

public class PerPlayerMemoriesPlugin extends JavaPlugin {

    private static final HytaleLogger LOGGER = HytaleLogger.get("PerPlayerMemories");
    private static final String PROBE_MIXIN = "com.xytronix.perplayermemories.early.mixin.MixinPerPlayerMemories$Page";

    private final Config<PerPlayerMemoriesConfig> config;
    private boolean active;

    public PerPlayerMemoriesPlugin(@Nonnull JavaPluginInit init) {
        super(init);
        config = withConfig(PerPlayerMemoriesConfig.CODEC);
    }

    @Override
    protected void setup() {
        if (!mixinsApplied()) {
            LOGGER.atSevere().log(
                    "PerPlayerMemories is inactive because its Mixins did not apply. Put the JAR in earlyplugins and"
                            + " start the server with Hyinit 0.6.0 or newer.");
            return;
        }
        PerPlayerMemoriesConfig settings = config.get();
        if (!Files.exists(getDataDirectory().resolve("config.json")))
            config.save().join();
        String migration = settings.getMigration();
        if (!PerPlayerMemoriesConfig.SHARED_AS_FLOOR.equalsIgnoreCase(migration)
                && !PerPlayerMemoriesConfig.FRESH.equalsIgnoreCase(migration)) {
            LOGGER.atWarning().log(
                    "config.json: Migration is %s, which is neither SharedAsFloor nor Fresh. SharedAsFloor applies.",
                    migration);
        }
        int[] limits = settings.getTeleporterLimits();
        for (int limit : limits) {
            if (limit < 0) {
                throw new IllegalArgumentException("config.json: TeleporterLimits must not hold negative numbers");
            }
        }
        MemoriesOptions.set(!PerPlayerMemoriesConfig.FRESH.equalsIgnoreCase(migration), limits);
        PlayerPlacements.setResourceType(getChunkStoreRegistry()
                .registerResource(PlayerPlacements.class, PlayerPlacements.ID, PlayerPlacements.CODEC));
        getChunkStoreRegistry().registerSystem(new PlayerPlacementSystems.Placed());
        getChunkStoreRegistry().registerSystem(new PlayerPlacementSystems.Lifecycle());
        getCommandRegistry().registerCommand(new PlayerMemoriesCommand());
        active = true;
    }

    @Override
    protected void start() {
        if (active) PerPlayerMemories.open();
    }

    @Override
    protected void shutdown() {
        if (active) PerPlayerMemories.flush();
        SaveScheduler.shutdown();
    }

    private static boolean mixinsApplied() {
        try {
            Class<?> api = Class.forName(
                    "cc.irori.hyinit.shared.HyinitDiagnostics", false, PerPlayerMemoriesPlugin.class.getClassLoader());
            return (boolean) api.getMethod("mixinApplied", String.class).invoke(null, PROBE_MIXIN);
        } catch (ReflectiveOperationException | LinkageError missing) {
            return false;
        }
    }
}
