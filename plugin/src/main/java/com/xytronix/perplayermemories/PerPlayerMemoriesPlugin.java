package com.xytronix.perplayermemories;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.BootEvent;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.PlacementCountConditionInteraction;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.plugin.PluginBase;
import com.hypixel.hytale.server.core.plugin.PluginManager;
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
    private static final String PLACEMENT_COUNT = "PlacementCountCondition";
    private static final String TELEPORTER_TRY_PLACE = "Teleporter_Try_Place";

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
        MemoriesOptions.set(
                !PerPlayerMemoriesConfig.FRESH.equalsIgnoreCase(migration),
                limits,
                settings.isPerPlayerTeleporterLimit());
        PlayerPlacements.setResourceType(getChunkStoreRegistry()
                .registerResource(PlayerPlacements.class, PlayerPlacements.ID, PlayerPlacements.CODEC));
        getChunkStoreRegistry().registerSystem(new PlayerPlacementSystems.Placed());
        getChunkStoreRegistry().registerSystem(new PlayerPlacementSystems.Lifecycle());
        getCommandRegistry().registerCommand(new PlayerMemoriesCommand());
        getEventRegistry().register(BootEvent.class, event -> warnIfPlacementReplaced());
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

    private static void warnIfPlacementReplaced() {
        Class<?> type = Interaction.CODEC.getClassFor(PLACEMENT_COUNT);
        Interaction tryPlace = Interaction.getAssetMap().getAsset(TELEPORTER_TRY_PLACE);
        if (!isOurs(type)) {
            warnReplaced("The interaction type " + PLACEMENT_COUNT, type);
        } else if (tryPlace != null && !isOurs(tryPlace.getClass())) {
            warnReplaced("The interaction " + TELEPORTER_TRY_PLACE, tryPlace.getClass());
        }
    }

    private static boolean isOurs(Class<?> type) {
        return type == null || PlacementCountConditionInteraction.class.isAssignableFrom(type);
    }

    private static void warnReplaced(String what, Class<?> type) {
        LOGGER.atWarning().log(
                "%s is %s from %s, so that mod handles the teleporter limit and PerPlayerTeleporterLimit and"
                        + " TeleporterLimits have no effect.",
                what, type.getName(), owner(type));
    }

    private static String owner(Class<?> type) {
        ClassLoader loader = type.getClassLoader();
        for (PluginBase plugin : PluginManager.get().getPlugins()) {
            if (plugin instanceof JavaPlugin java && java.getClassLoader() == loader)
                return plugin.getIdentifier().toString();
        }
        var source = type.getProtectionDomain().getCodeSource();
        return source == null ? "an unknown plugin" : source.getLocation().toString();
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
