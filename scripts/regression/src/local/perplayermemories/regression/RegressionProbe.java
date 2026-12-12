package local.perplayermemories.regression;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.hypixel.hytale.server.core.HytaleServer;
import com.hypixel.hytale.server.core.ShutdownReason;
import com.hypixel.hytale.server.core.plugin.PluginBase;
import com.hypixel.hytale.server.core.plugin.PluginState;
import com.hypixel.hytale.server.core.universe.Universe;
import com.xytronix.perplayermemories.early.MemoriesOptions;
import java.nio.file.Files;
import java.nio.file.Path;

public final class RegressionProbe {
    private static final String MOD = "xytronix:PerPlayerMemories";
    private static final String REFIXES = "IroriPowered:Refixes";
    private static final String MOD_MIXIN = "com.xytronix.perplayermemories.early.mixin.MixinPerPlayerMemories$Page";
    private static final Path RESULT = Path.of("regression-result.json");

    private RegressionProbe() {}

    public static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void booted(HytaleServer server) {
        JsonObject result = new JsonObject();
        try {
            require(server.isBooted() && !server.isShuttingDown(), "the server must have booted");
            result.addProperty("hytaleVersion", String.valueOf(diagnostics("hytaleVersion")));
            result.addProperty("hyinitVersion", System.getProperty("hyinit.version"));
            result.addProperty("mod", pluginState(server, MOD));
            result.addProperty("refixes", pluginState(server, REFIXES));
            require(PluginState.ENABLED.toString().equals(result.get("mod").getAsString()), MOD + " must be enabled");
            require(
                    PluginState.ENABLED.toString().equals(result.get("refixes").getAsString()),
                    REFIXES + " must be enabled");
            require((boolean) diagnostics("mixinApplied", MOD_MIXIN), "the Mixins of " + MOD + " must apply");
            result.addProperty("refixesPerPlayerMemories", refixesSwitch());
            require(
                    !"on".equals(result.get("refixesPerPlayerMemories").getAsString()),
                    "the PerPlayerMemories switch of Refixes must be off");
            boolean perPlayerTeleporters = MemoriesOptions.perPlayerTeleporterLimit();
            result.addProperty("perPlayerTeleporterLimit", perPlayerTeleporters);
            PerPlayerMemoriesRegression.run(Universe.get().getDefaultWorld(), true, perPlayerTeleporters)
                    .forEach((name, outcome) -> result.addProperty("perPlayerMemories." + name, outcome));
            result.addProperty("status", "passed");
            System.out.println("[PerPlayerMemoriesRegression] PASS");
        } catch (Throwable failure) {
            failure.printStackTrace();
            result.addProperty("status", "failed");
            result.addProperty("error", String.valueOf(failure));
        }
        try {
            Files.writeString(RESULT, new GsonBuilder().setPrettyPrinting().create().toJson(result));
        } catch (Exception failure) {
            failure.printStackTrace();
        }
        if (!"passed".equals(result.get("status").getAsString())) server.shutdownServer(ShutdownReason.CRASH);
    }

    private static String pluginState(HytaleServer server, String id) {
        for (PluginBase plugin : server.getPluginManager().getPlugins()) {
            if (plugin.getIdentifier().toString().equals(id)) return plugin.getState().toString();
        }
        return "missing";
    }

    private static Object diagnostics(String method, String... arguments) throws ReflectiveOperationException {
        Class<?> api =
                Class.forName("cc.irori.hyinit.shared.HyinitDiagnostics", false, RegressionProbe.class.getClassLoader());
        Class<?>[] types = new Class<?>[arguments.length];
        java.util.Arrays.fill(types, String.class);
        return api.getMethod(method, types).invoke(null, (Object[]) arguments);
    }

    private static String refixesSwitch() throws ReflectiveOperationException {
        Class<?> options;
        try {
            options = Class.forName("cc.irori.refixes.early.EarlyOptions", true, RegressionProbe.class.getClassLoader());
        } catch (ClassNotFoundException absent) {
            return "absent";
        }
        boolean on = (boolean) options.getMethod("isMixinEnabled", String.class).invoke(null, "MixinPerPlayerMemories$Page");
        return on ? "on" : "off";
    }
}
