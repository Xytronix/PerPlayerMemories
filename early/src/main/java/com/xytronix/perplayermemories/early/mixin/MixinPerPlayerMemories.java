package com.xytronix.perplayermemories.early.mixin;

import com.hypixel.hytale.builtin.adventure.memories.MemoriesPlugin;
import com.hypixel.hytale.builtin.adventure.memories.commands.MemoriesLevelCommand;
import com.hypixel.hytale.builtin.adventure.memories.component.PlayerMemories;
import com.hypixel.hytale.builtin.adventure.memories.interactions.MemoriesConditionInteraction;
import com.hypixel.hytale.builtin.adventure.memories.memories.Memory;
import com.hypixel.hytale.builtin.adventure.memories.memories.npc.NPCMemory;
import com.hypixel.hytale.builtin.adventure.memories.page.MemoriesPage;
import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.builtin.crafting.window.BenchWindow;
import com.hypixel.hytale.builtin.crafting.window.FieldCraftingWindow;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.asset.type.gameplay.GameplayConfig;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.modules.interaction.blocktrack.BlockCounter;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.PlacementCountConditionInteraction;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.xytronix.perplayermemories.early.MemoriesOptions;
import com.xytronix.perplayermemories.early.PerPlayerMemories;
import com.xytronix.perplayermemories.early.PlayerPlacements;
import java.util.Set;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class MixinPerPlayerMemories {

    private static final String GET_LEVEL =
            "Lcom/hypixel/hytale/builtin/adventure/memories/MemoriesPlugin;getMemoriesLevel(Lcom/hypixel/hytale/server/core/asset/type/gameplay/GameplayConfig;)I";
    private static final String GET_RECORDED =
            "Lcom/hypixel/hytale/builtin/adventure/memories/MemoriesPlugin;getRecordedMemories()Ljava/util/Set;";
    private static final String HANDLE =
            "handleDataEvent(Lcom/hypixel/hytale/component/Ref;Lcom/hypixel/hytale/component/Store;Lcom/hypixel/hytale/builtin/adventure/memories/page/MemoriesPage$PageEventData;)V";
    private static final String TELEPORTER_PLACE = "Teleporter_Place";

    private MixinPerPlayerMemories() {}

    @Mixin(CraftingManager.class)
    public abstract static class Crafting {

        @WrapOperation(
                method = "isValidBenchForRecipe",
                at = @At(value = "INVOKE", target = GET_LEVEL),
                require = 1,
                allow = 1)
        private int perplayermemories$playerLevel(
                MemoriesPlugin plugin,
                GameplayConfig config,
                Operation<Integer> original,
                @Local(argsOnly = true) Ref<EntityStore> ref,
                @Local(argsOnly = true) ComponentAccessor<EntityStore> accessor) {
            UUID player = PerPlayerMemories.player(ref, accessor);
            return player == null ? original.call(plugin, config) : PerPlayerMemories.level(player, config);
        }
    }

    @Mixin(BenchWindow.class)
    public abstract static class Bench {

        @WrapOperation(method = "onOpen0", at = @At(value = "INVOKE", target = GET_LEVEL), require = 1, allow = 1)
        private int perplayermemories$playerLevel(
                MemoriesPlugin plugin,
                GameplayConfig config,
                Operation<Integer> original,
                @Local(argsOnly = true) Ref<EntityStore> ref,
                @Local(argsOnly = true) Store<EntityStore> store) {
            UUID player = PerPlayerMemories.player(ref, store);
            return player == null ? original.call(plugin, config) : PerPlayerMemories.level(player, config);
        }
    }

    @Mixin(FieldCraftingWindow.class)
    public abstract static class FieldCrafting {

        @WrapOperation(method = "onOpen0", at = @At(value = "INVOKE", target = GET_LEVEL), require = 1, allow = 1)
        private int perplayermemories$playerLevel(
                MemoriesPlugin plugin,
                GameplayConfig config,
                Operation<Integer> original,
                @Local(argsOnly = true) Ref<EntityStore> ref,
                @Local(argsOnly = true) Store<EntityStore> store) {
            UUID player = PerPlayerMemories.player(ref, store);
            return player == null ? original.call(plugin, config) : PerPlayerMemories.level(player, config);
        }
    }

    @Mixin(MemoriesConditionInteraction.class)
    public abstract static class Condition {

        @WrapOperation(method = "tick0", at = @At(value = "INVOKE", target = GET_LEVEL), require = 1, allow = 1)
        private int perplayermemories$playerLevel(
                MemoriesPlugin plugin,
                GameplayConfig config,
                Operation<Integer> original,
                @Local(argsOnly = true) InteractionContext context) {
            if (!MemoriesOptions.perPlayerTeleporterLimit()
                    && TELEPORTER_PLACE.equals(((Interaction) (Object) this).getId())) {
                return original.call(plugin, config);
            }
            CommandBuffer<EntityStore> buffer = context.getCommandBuffer();
            UUID player = PerPlayerMemories.player(context.getEntity(), buffer);
            return player == null ? original.call(plugin, config) : PerPlayerMemories.level(player, config);
        }
    }

    @Mixin(MemoriesLevelCommand.class)
    public abstract static class LevelCommand {

        @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = GET_LEVEL), require = 1, allow = 1)
        private int perplayermemories$playerLevel(
                MemoriesPlugin plugin,
                GameplayConfig config,
                Operation<Integer> original,
                @Local(argsOnly = true) CommandContext context) {
            UUID player = context.sender() instanceof PlayerRef playerRef ? playerRef.getUuid() : null;
            return player == null ? original.call(plugin, config) : PerPlayerMemories.level(player, config);
        }
    }

    @Mixin(MemoriesPage.class)
    public abstract static class Page {

        @Inject(method = "build", at = @At("HEAD"))
        private void perplayermemories$viewerStart(
                Ref<EntityStore> ref,
                UICommandBuilder commands,
                UIEventBuilder events,
                Store<EntityStore> store,
                CallbackInfo ci) {
            PerPlayerMemories.setPageViewer(PerPlayerMemories.player(ref, store));
        }

        @Inject(method = "build", at = @At("RETURN"))
        private void perplayermemories$viewerEnd(
                Ref<EntityStore> ref,
                UICommandBuilder commands,
                UIEventBuilder events,
                Store<EntityStore> store,
                CallbackInfo ci) {
            PerPlayerMemories.setPageViewer(null);
        }

        @WrapOperation(method = "build", at = @At(value = "INVOKE", target = GET_RECORDED), require = 2, allow = 2)
        private Set<Memory> perplayermemories$viewerMemories(
                MemoriesPlugin plugin,
                Operation<Set<Memory>> original,
                @Local(argsOnly = true) Ref<EntityStore> ref,
                @Local(argsOnly = true) Store<EntityStore> store) {
            UUID viewer = PerPlayerMemories.player(ref, store);
            return viewer == null ? original.call(plugin) : PerPlayerMemories.recorded(viewer);
        }

        @WrapOperation(
                method = "buildChestMarkers",
                at = @At(value = "INVOKE", target = "Ljava/util/Set;size()I"),
                require = 1,
                allow = 1)
        private static int perplayermemories$viewerCount(Set<Memory> recorded, Operation<Integer> original) {
            UUID viewer = PerPlayerMemories.pageViewer();
            return viewer == null ? original.call(recorded) : PerPlayerMemories.counted(viewer);
        }

        @WrapOperation(method = HANDLE, at = @At(value = "INVOKE", target = GET_RECORDED), require = 1, allow = 1)
        private Set<Memory> perplayermemories$selectFromOwn(
                MemoriesPlugin plugin,
                Operation<Set<Memory>> original,
                @Local(argsOnly = true) Ref<EntityStore> ref,
                @Local(argsOnly = true) Store<EntityStore> store) {
            UUID viewer = PerPlayerMemories.player(ref, store);
            return viewer == null ? original.call(plugin) : PerPlayerMemories.recorded(viewer);
        }

        @WrapOperation(
                method = HANDLE,
                at =
                        @At(
                                value = "INVOKE",
                                target =
                                        "Lcom/hypixel/hytale/builtin/adventure/memories/MemoriesPlugin;recordPlayerMemories(Lcom/hypixel/hytale/builtin/adventure/memories/component/PlayerMemories;)Z"),
                require = 1,
                allow = 1)
        private boolean perplayermemories$recordForPlayer(
                MemoriesPlugin plugin,
                PlayerMemories memories,
                Operation<Boolean> original,
                @Local(argsOnly = true) Ref<EntityStore> ref,
                @Local(argsOnly = true) Store<EntityStore> store) {
            UUID player = PerPlayerMemories.player(ref, store);
            PerPlayerMemories.open();
            Set<Memory> carried = Set.copyOf(memories.getRecordedMemories());
            boolean shared = original.call(plugin, memories);
            return player != null && PerPlayerMemories.record(player, carried) || shared;
        }
    }

    @Mixin(NPCMemory.class)
    public abstract static class Award {

        @WrapOperation(
                method = "award",
                at =
                        @At(
                                value = "INVOKE",
                                target =
                                        "Lcom/hypixel/hytale/builtin/adventure/memories/MemoriesPlugin;hasRecordedMemory(Lcom/hypixel/hytale/builtin/adventure/memories/memories/Memory;)Z"),
                require = 1,
                allow = 1)
        private static boolean perplayermemories$recordedByPlayer(
                MemoriesPlugin plugin,
                Memory memory,
                Operation<Boolean> original,
                @Local(argsOnly = true) PlayerRef playerRef) {
            return PerPlayerMemories.has(playerRef.getUuid(), memory);
        }
    }

    @Mixin(PlacementCountConditionInteraction.class)
    public abstract static class PlacementCount {

        @Shadow
        private int value;

        @WrapOperation(
                method = "firstRun",
                at =
                        @At(
                                value = "INVOKE",
                                target =
                                        "Lcom/hypixel/hytale/server/core/modules/interaction/blocktrack/BlockCounter;getBlockPlacementCount(Ljava/lang/String;)I"),
                require = 1,
                allow = 1)
        private int perplayermemories$placedByPlayer(
                BlockCounter counter,
                String block,
                Operation<Integer> original,
                @Local(argsOnly = true) InteractionContext context) {
            CommandBuffer<EntityStore> buffer = context.getCommandBuffer();
            World world = buffer.getExternalData().getWorld();
            int[] limits = MemoriesOptions.teleporterLimits();
            boolean limited = limits.length > 0 && "Teleporter".equals(block);
            if (!MemoriesOptions.perPlayerTeleporterLimit()) {
                int placed = original.call(counter, block);
                if (!limited) return placed;
                int level = MemoriesPlugin.get().getMemoriesLevel(world.getGameplayConfig());
                return placed + (value - limits[Math.min(level, limits.length) - 1]);
            }
            UUID player = PerPlayerMemories.player(context.getEntity(), buffer);
            var type = PlayerPlacements.resourceType();
            if (player == null || type == null) return original.call(counter, block);
            int placed = world.getChunkStore().getStore().getResource(type).count(world.getChunkStore(), player, block);
            if (!limited) return placed;
            int level = PerPlayerMemories.level(player, world.getGameplayConfig());
            return placed + (value - limits[Math.min(level, limits.length) - 1]);
        }
    }
}
