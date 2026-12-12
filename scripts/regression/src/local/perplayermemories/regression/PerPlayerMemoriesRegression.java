package local.perplayermemories.regression;

import static local.perplayermemories.regression.RegressionProbe.require;

import com.hypixel.hytale.builtin.adventure.memories.MemoriesPlugin;
import com.hypixel.hytale.builtin.adventure.memories.commands.MemoriesLevelCommand;
import com.hypixel.hytale.builtin.adventure.memories.component.PlayerMemories;
import com.hypixel.hytale.builtin.adventure.memories.interactions.MemoriesConditionInteraction;
import com.hypixel.hytale.builtin.adventure.memories.memories.Memory;
import com.hypixel.hytale.builtin.adventure.memories.memories.npc.NPCMemory;
import com.hypixel.hytale.builtin.adventure.memories.page.MemoriesPage;
import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.builtin.crafting.window.FieldCraftingWindow;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.BenchRequirement;
import com.hypixel.hytale.protocol.BenchType;
import com.hypixel.hytale.protocol.BlockPosition;
import com.hypixel.hytale.protocol.BlockRotation;
import com.hypixel.hytale.protocol.FormattedMessage;
import com.hypixel.hytale.protocol.IntParamValue;
import com.hypixel.hytale.protocol.InteractionState;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.NetworkChannel;
import com.hypixel.hytale.protocol.Rotation;
import com.hypixel.hytale.protocol.ToClientPacket;
import com.hypixel.hytale.protocol.io.ChannelConnection;
import com.hypixel.hytale.protocol.packets.interface_.ServerMessage;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.auth.PlayerAuthentication;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.entity.InteractionChain;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionEntry;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.inventory.container.SimpleItemContainer;
import com.hypixel.hytale.server.core.io.handlers.game.GamePacketHandler;
import com.hypixel.hytale.server.core.modules.entity.EntityModule;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.Invulnerable;
import com.hypixel.hytale.server.core.modules.entity.component.MovementAudioComponent;
import com.hypixel.hytale.server.core.modules.entity.component.PositionDataComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.player.ChunkTracker;
import com.hypixel.hytale.server.core.modules.entity.player.PlayerSettings;
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems.EntityViewer;
import com.hypixel.hytale.server.core.modules.interaction.BlockPlaceUtils;
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule;
import com.hypixel.hytale.server.core.modules.interaction.blocktrack.BlockCounter;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.PlacementCountConditionInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.operation.Label;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.storage.GetChunkFlags;
import com.xytronix.perplayermemories.early.MemoriesOptions;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.joml.Vector3d;
import org.joml.Vector3i;

public final class PerPlayerMemoriesRegression {
    private static final int RECORDED = 10;
    private static final double SPAWN_X = 8.5, SPAWN_Z = 8.5, SPAWN_Y = 150;

    private PerPlayerMemoriesRegression() {}

    public static Map<String, String> run(World world, boolean on, boolean perPlayerTeleporters) throws Exception {
        Map<String, String> results = new LinkedHashMap<>();
        world.getChunkStore()
                .getChunkReferenceAsync(ChunkUtil.indexChunk(0, 0), GetChunkFlags.SET_TICKING)
                .get(120, TimeUnit.SECONDS);
        world.getChunkStore()
                .getChunkSectionReferenceAtBlockAsync(2, 140, 2)
                .get(120, TimeUnit.SECONDS);
        Fake a = join(world, "ppm-a", 1);
        Fake b = join(world, "ppm-b", 2);
        try {
            onWorld(world, () -> check(world, a, b, on, perPlayerTeleporters, results));
        } finally {
            a.handler.pump = false;
            b.handler.pump = false;
        }
        System.out.println("[PerPlayerMemoriesRegression] " + (on ? "with" : "without") + " the mod, "
                + (perPlayerTeleporters ? "per-player" : "shared") + " teleporter limit PASS " + results);
        return results;
    }

    private static void check(
            World world, Fake a, Fake b, boolean on, boolean perPlayerTeleporters, Map<String, String> results)
            throws Exception {
        Store<EntityStore> store = world.getEntityStore().getStore();
        Ref<EntityStore> refA = a.player.getReference(), refB = b.player.getReference();
        require(refA != null && refA.isValid() && refB != null && refB.isValid(), "both fake players must be in the world");
        require(MemoriesPlugin.get().getRecordedMemories().isEmpty(), "the shared pool must start empty");

        PlayerMemories carried = store.ensureAndGetComponent(refA, PlayerMemories.getComponentType());
        carried.setMemoriesCapacity(64);
        List<Memory> memories = new ArrayList<>();
        for (int i = 0; i < RECORDED; i++) {
            NPCMemory memory = new NPCMemory("PerPlayerMemories_Verify_Role_" + i, "server.npcRoles.PerPlayerMemories_Verify_" + i + ".name");
            require(carried.recordMemory(memory), "A must catch memory " + i);
            memories.add(memory);
        }
        MemoriesPage page = new MemoriesPage(a.player, new BlockPosition(8, 150, 8));
        MemoriesPage.PageEventData record = new MemoriesPage.PageEventData();
        record.action = MemoriesPage.PageAction.Record;
        page.handleDataEvent(refA, store, record);
        require(!carried.hasMemories(), "recording must empty what A carried");
        require(MemoriesPlugin.get().getRecordedMemories().size() == RECORDED,
                "recording must also fill the shared pool, so removing the mod keeps the progress: "
                        + MemoriesPlugin.get().getRecordedMemories().size());
        results.put("record", "A recorded " + RECORDED + ", shared pool " + RECORDED);

        int levelA = 2, levelB = on ? 1 : 2;

        CraftingRecipe recipe = new CraftingRecipe(
                new MaterialQuantity[0], null, new MaterialQuantity[0], 1,
                new BenchRequirement[] {new BenchRequirement(BenchType.Crafting, CraftingRecipe.FIELDCRAFT_REQUIREMENT, null, 0, null)},
                0f, false, 2);
        boolean craftA = canCraft(store, refA, recipe), craftB = canCraft(store, refB, recipe);
        require(craftA, "A recorded " + RECORDED + " memories and must be able to craft a level 2 recipe");
        require(craftB == !on, on
                ? "B recorded nothing and must not craft a level 2 recipe with the mod"
                : "without the mod the shared pool gives B level 2 as well");
        results.put("craft", "A " + craftA + ", B " + craftB);

        int windowA = windowLevel(store, refA), windowB = windowLevel(store, refB);
        require(windowA == levelA && windowB == levelB,
                "field crafting window levels must be " + levelA + "/" + levelB + ": " + windowA + "/" + windowB);
        results.put("fieldCraftingWindow", windowA + "/" + windowB);

        int commandA = commandLevel(world, store, a), commandB = commandLevel(world, store, b);
        require(commandA == levelA && commandB == levelB,
                "/memories level must say " + levelA + "/" + levelB + ": " + commandA + "/" + commandB);
        results.put("levelCommand", commandA + "/" + commandB);

        int conditionA = conditionLevel(store, refA), conditionB = conditionLevel(store, refB);
        int teleporterB = perPlayerTeleporters ? levelB : 2;
        require(conditionA == levelA && conditionB == teleporterB,
                "the Teleporter_Place memories condition must branch on " + levelA + "/" + teleporterB
                        + (perPlayerTeleporters ? "" : ", the shared level for a shared limit") + ": " + conditionA
                        + "/" + conditionB);
        results.put("memoriesCondition", conditionA + "/" + conditionB);

        PlayerMemories carriedB = store.ensureAndGetComponent(refB, PlayerMemories.getComponentType());
        carriedB.setMemoriesCapacity(64);
        String award = award(store, refB, b.player, carriedB, (NPCMemory) memories.getFirst());
        require(award.equals(on ? "Stored" : "AlreadyUnlocked"),
                "B catching a memory A recorded must give " + (on ? "Stored" : "AlreadyUnlocked") + ": " + award);
        results.put("award", award);

        Interaction tryPlace = Interaction.getAssetMap().getAsset("Teleporter_Try_Place");
        if (!(tryPlace instanceof PlacementCountConditionInteraction)) {
            results.put("teleporterLimit", "replaced by " + (tryPlace == null ? "nothing" : tryPlace.getClass().getName()));
            return;
        }
        BlockCounter counter = world.getChunkStore().getStore().getResource(BlockCounter.getResourceType());
        int before = counter.getBlockPlacementCount("Teleporter");
        place(world, store, refA, new Vector3i(2, 140, 2));
        place(world, store, refA, new Vector3i(5, 140, 2));
        require(counter.getBlockPlacementCount("Teleporter") == before + 2,
                "two placed teleporters must reach Hytale's world counter: " + counter.getBlockPlacementCount("Teleporter"));
        boolean ownCount = on && perPlayerTeleporters;
        InteractionState limitA = placementCondition(store, refA), limitB = placementCondition(store, refB);
        require(limitA == InteractionState.Failed, "A placed the limit of 2 and must not place another: " + limitA);
        require(limitB == (ownCount ? InteractionState.Finished : InteractionState.Failed), ownCount
                ? "B placed none and must still place a teleporter: " + limitB
                : "the world count of 2 must stop B too: " + limitB);
        results.put("teleporterLimit", "A " + limitA + ", B " + limitB);
        if (!on) return;

        int[] saved = MemoriesOptions.teleporterLimits();
        MemoriesOptions.set(MemoriesOptions.sharedFloor(), new int[] {2, 3}, perPlayerTeleporters);
        try {
            InteractionState raisedA = placementCondition(store, refA), raisedB = placementCondition(store, refB);
            require(raisedA == InteractionState.Finished && raisedB == InteractionState.Finished,
                    "TeleporterLimits [2, 3] must raise the limit to 3 at memories level 2"
                            + (perPlayerTeleporters ? "" : ", taken from the shared pool for B as well") + ": A "
                            + raisedA + ", B " + raisedB);
            results.put("teleporterLimits", "[2, 3]: A " + raisedA + ", B " + raisedB);
        } finally {
            MemoriesOptions.set(MemoriesOptions.sharedFloor(), saved, perPlayerTeleporters);
        }
    }

    private static boolean canCraft(Store<EntityStore> store, Ref<EntityStore> ref, CraftingRecipe recipe) throws Exception {
        CraftingManager manager = store.getComponent(ref, CraftingManager.getComponentType());
        if (manager == null) manager = new CraftingManager();
        Method check = CraftingManager.class.getDeclaredMethod(
                "isValidBenchForRecipe", Ref.class, ComponentAccessor.class, CraftingRecipe.class);
        check.setAccessible(true);
        return (boolean) check.invoke(manager, ref, store, recipe);
    }

    private static int windowLevel(Store<EntityStore> store, Ref<EntityStore> ref) {
        FieldCraftingWindow window = new FieldCraftingWindow();
        window.onOpen0(ref, store);
        return window.getData().get("worldMemoriesLevel").getAsInt();
    }

    private static int commandLevel(World world, Store<EntityStore> store, Fake fake) throws Exception {
        fake.handler.messages.clear();
        MemoriesLevelCommand command = new MemoriesLevelCommand();
        Method execute = MemoriesLevelCommand.class.getDeclaredMethod("execute", CommandContext.class, World.class, Store.class);
        execute.setAccessible(true);
        execute.invoke(command, new CommandContext(command, fake.player, "memories level"), world, store);
        for (FormattedMessage message : fake.handler.messages) {
            if ("server.commands.memories.level.success".equals(message.messageId)
                    && message.params != null
                    && message.params.get("level") instanceof IntParamValue level) {
                return level.value;
            }
        }
        throw new AssertionError("/memories level sent no level to " + fake.player.getUsername());
    }

    private static int conditionLevel(Store<EntityStore> store, Ref<EntityStore> ref) throws Exception {
        MemoriesConditionInteraction condition =
                (MemoriesConditionInteraction) Interaction.getAssetMap().getAsset("Teleporter_Place");
        require(condition != null, "the Teleporter_Place memories condition must load");
        InteractionContext context = context(store, ref);
        Constructor<Label> label = Label.class.getDeclaredConstructor(int.class);
        label.setAccessible(true);
        Label[] labels = new Label[8];
        for (int i = 0; i < labels.length; i++) labels[i] = label.newInstance(i);
        context.setLabels(labels);
        Method tick = MemoriesConditionInteraction.class.getDeclaredMethod(
                "tick0", boolean.class, float.class, InteractionType.class, InteractionContext.class,
                Class.forName("com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler"));
        tick.setAccessible(true);
        try {
            tick.invoke(condition, true, 0f, InteractionType.Secondary, context, null);
            return context.getState().chainingIndex;
        } finally {
            release(context);
        }
    }

    private static InteractionState placementCondition(Store<EntityStore> store, Ref<EntityStore> ref) throws Exception {
        PlacementCountConditionInteraction condition =
                (PlacementCountConditionInteraction) Interaction.getAssetMap().getAsset("Teleporter_Try_Place");
        require(condition != null, "the Teleporter_Try_Place placement condition must load");
        InteractionContext context = context(store, ref);
        Method firstRun = PlacementCountConditionInteraction.class.getDeclaredMethod(
                "firstRun", InteractionType.class, InteractionContext.class,
                Class.forName("com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler"));
        firstRun.setAccessible(true);
        try {
            firstRun.invoke(condition, InteractionType.Secondary, context, null);
            return context.getState().state;
        } finally {
            release(context);
        }
    }

    private static String award(
            Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, PlayerMemories carried, NPCMemory memory)
            throws Exception {
        CommandBuffer<EntityStore> buffer = takeBuffer(store);
        try {
            Method award = NPCMemory.class.getDeclaredMethod(
                    "award", NPCMemory.class, Ref.class, PlayerRef.class, PlayerMemories.class, Ref.class, CommandBuffer.class);
            award.setAccessible(true);
            return String.valueOf(award.invoke(null, memory, ref, player, carried, ref, buffer));
        } finally {
            consume(buffer);
        }
    }

    private static InteractionContext context(Store<EntityStore> store, Ref<EntityStore> ref) throws Exception {
        InteractionManager manager = store.getComponent(ref, InteractionModule.get().getInteractionManagerComponent());
        require(manager != null, "the fake player has no interaction manager");
        CommandBuffer<EntityStore> buffer = takeBuffer(store);
        Field bufferField = InteractionManager.class.getDeclaredField("commandBuffer");
        bufferField.setAccessible(true);
        bufferField.set(manager, buffer);
        InteractionContext context = InteractionContext.forInteraction(manager, ref, InteractionType.Secondary, store);
        RootInteraction root = RootInteraction.getAssetMap().getAssetMap().values().iterator().next();
        InteractionChain chain = manager.initChain(InteractionType.Secondary, context, root, false);
        Method init = InteractionContext.class.getDeclaredMethod(
                "initEntry", InteractionChain.class, InteractionEntry.class, Ref.class);
        init.setAccessible(true);
        init.invoke(context, chain, new InteractionEntry(0, 0, 0), ref);
        return context;
    }

    private static void release(InteractionContext context) throws Exception {
        InteractionManager manager = (InteractionManager) field(InteractionContext.class, "interactionManager").get(context);
        Field bufferField = InteractionManager.class.getDeclaredField("commandBuffer");
        bufferField.setAccessible(true);
        @SuppressWarnings("unchecked")
        CommandBuffer<EntityStore> buffer = (CommandBuffer<EntityStore>) bufferField.get(manager);
        bufferField.set(manager, null);
        consume(buffer);
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    @SuppressWarnings("unchecked")
    private static CommandBuffer<EntityStore> takeBuffer(Store<EntityStore> store) throws Exception {
        Method take = Store.class.getDeclaredMethod("takeCommandBuffer");
        take.setAccessible(true);
        return (CommandBuffer<EntityStore>) take.invoke(store);
    }

    private static void consume(CommandBuffer<EntityStore> buffer) throws Exception {
        Method consume = CommandBuffer.class.getDeclaredMethod("consume");
        consume.setAccessible(true);
        consume.invoke(buffer);
    }

    private static void place(World world, Store<EntityStore> store, Ref<EntityStore> ref, Vector3i position) {
        Store<ChunkStore> chunks = world.getChunkStore().getStore();
        Ref<ChunkStore> section = world.getChunkStore().getChunkSectionReferenceAtBlock(position.x, position.y, position.z);
        require(section != null && section.isValid(), "the section at " + position + " must be loaded");
        boolean placed = BlockPlaceUtils.placeBlock(
                ref, new ItemStack("Teleporter", 1, null), "Teleporter", SimpleItemContainer.getNewContainer((short) 1),
                new Vector3i(0, 1, 0), position, new BlockRotation(Rotation.None, Rotation.None, Rotation.None),
                (byte) 0, false, section, chunks, store, true, false, true);
        require(placed, "A must place a teleporter at " + position);
    }

    private static void onWorld(World world, Check check) throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            check.run();
            return null;
        });
        world.execute(task);
        task.get(60, TimeUnit.SECONDS);
    }

    private interface Check {
        void run() throws Exception;
    }

    private record Fake(PlayerRef player, Handler handler) {}

    private static Fake join(World world, String name, int id) throws Exception {
        UUID uuid = new UUID(0x5050_4D45_4DL, id);
        Handler handler = new Handler(uuid, name);
        Holder<EntityStore> holder = EntityStore.REGISTRY.newHolder();
        ChunkTracker tracker = new ChunkTracker();
        PlayerRef ref = new PlayerRef(holder, uuid, name, "en_US", handler, tracker);
        handler.setPlayerRef(ref);
        tracker.setDefaultMaxSectionsPerSecond(ref);
        holder.putComponent(PlayerRef.getComponentType(), ref);
        holder.putComponent(ChunkTracker.getComponentType(), tracker);
        holder.putComponent(UUIDComponent.getComponentType(), new UUIDComponent(uuid));
        holder.ensureComponent(PositionDataComponent.getComponentType());
        holder.ensureComponent(MovementAudioComponent.getComponentType());
        holder.ensureComponent(Invulnerable.getComponentType());
        holder.putComponent(EntityModule.get().getPlayerSettingsComponentType(), PlayerSettings.defaults());
        Player player = holder.ensureAndGetComponent(Player.getComponentType());
        player.init(uuid, ref);
        player.setClientViewRadius(2);
        holder.addComponent(EntityViewer.getComponentType(), new EntityViewer(player.getViewRadius() * ChunkUtil.SIZE, handler));
        holder.putComponent(TransformComponent.getComponentType(),
                new TransformComponent(new Vector3d(SPAWN_X + id, SPAWN_Y, SPAWN_Z), new Rotation3f(0f, 0f, 0f)));
        holder.putComponent(HeadRotation.getComponentType(), new HeadRotation(new Rotation3f(0f, 0f, 0f)));
        Thread pump = new Thread(() -> {
            while (handler.pump) {
                handler.clientReady();
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "per-player-memories-pump-" + id);
        pump.setDaemon(true);
        pump.start();
        CompletableFuture<PlayerRef> joined = world.addPlayer(ref, null, false, false);
        joined.get(120, TimeUnit.SECONDS);
        return new Fake(ref, handler);
    }

    private static final class Handler extends GamePacketHandler {
        final List<FormattedMessage> messages = new CopyOnWriteArrayList<>();
        volatile boolean pump = true;

        private static final ChannelConnection CHANNEL = (ChannelConnection) Proxy.newProxyInstance(
                Handler.class.getClassLoader(), new Class<?>[] {ChannelConnection.class}, (proxy, method, args) -> {
                    Class<?> type = method.getReturnType();
                    if (type == boolean.class) return !method.getName().equals("isFromSameOrigin");
                    if (type == String.class) return "synthetic";
                    if (type == CompletableFuture.class) return CompletableFuture.completedFuture(null);
                    if (type == SocketAddress.class) return new InetSocketAddress("127.0.0.1", 1);
                    if (method.getName().equals("execute")) {
                        ((Runnable) args[0]).run();
                        return null;
                    }
                    if (type.isPrimitive() && type != void.class) return 0;
                    return null;
                });

        Handler(UUID uuid, String name) {
            super(CHANNEL, null, new PlayerAuthentication(uuid, name));
        }

        void clientReady() {
            CompletableFuture<Void> future = this.clientReadyForChunksFuture;
            if (future != null) {
                this.clientReadyForChunksFutureStack = null;
                this.clientReadyForChunksFuture = null;
                future.complete(null);
            }
        }

        @Override
        public ChannelConnection getChannel() {
            return CHANNEL;
        }

        @Override
        public ChannelConnection getChannel(NetworkChannel channel) {
            return CHANNEL;
        }

        @Override
        public String getIdentifier() {
            return "per-player-memories-synthetic";
        }

        @Override
        public void write(ToClientPacket... packets) {}

        @Override
        public void write(ToClientPacket[] packets, ToClientPacket packet) {}

        @Override
        public void write(ToClientPacket packet) {}

        @Override
        public void writeNoCache(ToClientPacket packet) {
            if (packet instanceof ServerMessage message && message.message != null) messages.add(message.message);
        }

        @Override
        public boolean writePacket(ToClientPacket packet, boolean cache) {
            return true;
        }

        @Override
        public void tryFlush() {}

        @Override
        public void disconnect(Message message) {}

        @Override
        public void disconnect(FormattedMessage message) {}

        @Override
        protected void disconnect0(FormattedMessage message) {}

        @Override
        public boolean isLocalConnection() {
            return true;
        }

        @Override
        public boolean isLANConnection() {
            return true;
        }

        @Override
        public String getSniHostname() {
            return null;
        }

        @Override
        public boolean stillActive() {
            return true;
        }
    }
}
