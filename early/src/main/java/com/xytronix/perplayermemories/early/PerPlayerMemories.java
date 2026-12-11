package com.xytronix.perplayermemories.early;

import com.hypixel.hytale.builtin.adventure.memories.MemoriesGameplayConfig;
import com.hypixel.hytale.builtin.adventure.memories.MemoriesPlugin;
import com.hypixel.hytale.builtin.adventure.memories.memories.Memory;
import com.hypixel.hytale.codec.ExtraInfo;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.asset.type.gameplay.GameplayConfig;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.BsonUtil;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javax.annotation.Nullable;
import org.bson.BsonArray;
import org.bson.BsonDocument;
import org.bson.BsonInt32;
import org.bson.BsonValue;

public final class PerPlayerMemories {

    private static final HytaleLogger LOGGER = HytaleLogger.get("PerPlayerMemories");
    private static final String DIRECTORY = "PerPlayerMemories";
    private static final String FILE = "PlayerMemories.json";
    private static final ThreadLocal<UUID> PAGE_VIEWER = new ThreadLocal<>();

    private static final class Own {
        final Set<Memory> known = new LinkedHashSet<>();
        final List<BsonDocument> unknown = new ArrayList<>();
    }

    private static Path file;
    private static int floorCount;
    private static Map<UUID, Own> players;
    private static ScheduledFuture<?> pendingSave;
    private static boolean dirty;

    private PerPlayerMemories() {}

    @Nullable
    public static UUID player(@Nullable Ref<EntityStore> ref, @Nullable ComponentAccessor<EntityStore> accessor) {
        if (ref == null || accessor == null || !ref.isValid()) return null;
        PlayerRef playerRef = accessor.getComponent(ref, PlayerRef.getComponentType());
        return playerRef == null ? null : playerRef.getUuid();
    }

    public static synchronized boolean record(UUID player, Collection<Memory> memories) {
        load();
        boolean changed =
                players.computeIfAbsent(player, ignored -> new Own()).known.addAll(memories);
        if (changed) changed();
        return changed;
    }

    public static synchronized Set<Memory> recorded(UUID player) {
        load();
        Own own = players.get(player);
        return own == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(own.known));
    }

    public static synchronized boolean has(UUID player, Memory memory) {
        load();
        Own own = players.get(player);
        return own != null && own.known.contains(memory);
    }

    public static synchronized int ownCount(UUID player) {
        load();
        Own own = players.get(player);
        return own == null ? 0 : own.known.size();
    }

    public static synchronized int floorCount() {
        load();
        return floorCount;
    }

    public static synchronized int counted(UUID player) {
        int own = ownCount(player);
        return MemoriesOptions.sharedFloor() ? Math.max(own, floorCount) : own;
    }

    public static int level(UUID player, GameplayConfig gameplayConfig) {
        MemoriesGameplayConfig config = MemoriesGameplayConfig.get(gameplayConfig);
        if (config == null) return 1;
        int[] amountPerLevel = config.getMemoriesAmountPerLevel();
        if (amountPerLevel == null) return 1;
        int count = counted(player);
        for (int i = amountPerLevel.length - 1; i >= 0; i--) {
            if (count >= amountPerLevel[i]) return i + 2;
        }
        return 1;
    }

    public static synchronized int reset(UUID player) {
        load();
        Own removed = players.remove(player);
        if (removed == null) return 0;
        changed();
        return removed.known.size();
    }

    public static void setPageViewer(@Nullable UUID player) {
        if (player == null) PAGE_VIEWER.remove();
        else PAGE_VIEWER.set(player);
    }

    @Nullable
    public static UUID pageViewer() {
        return PAGE_VIEWER.get();
    }

    public static void flush() {
        ScheduledFuture<?> pending;
        synchronized (PerPlayerMemories.class) {
            pending = pendingSave;
            pendingSave = null;
        }
        if (pending != null) pending.cancel(false);
        write();
    }

    private static void changed() {
        dirty = true;
        if (pendingSave == null) {
            pendingSave = SaveScheduler.get().schedule(PerPlayerMemories::scheduledWrite, 1, TimeUnit.SECONDS);
        }
    }

    private static void scheduledWrite() {
        synchronized (PerPlayerMemories.class) {
            pendingSave = null;
        }
        write();
    }

    private static void write() {
        Path target;
        BsonDocument document;
        synchronized (PerPlayerMemories.class) {
            if (!dirty || players == null) return;
            dirty = false;
            target = file;
            document = snapshot();
        }
        try {
            BsonUtil.writeDocument(target, document, true).join();
        } catch (RuntimeException failure) {
            synchronized (PerPlayerMemories.class) {
                dirty = true;
            }
            LOGGER.atSevere().withCause(failure).log("Failed to save per-player memories to %s", target);
        }
    }

    public static synchronized void open() {
        load();
    }

    private static void load() {
        if (players != null) return;
        file = Universe.get().getPath().resolve(DIRECTORY).resolve(FILE);
        players = new HashMap<>();
        BsonDocument document = BsonUtil.readDocument(file, true).join();
        if (document == null) {
            floorCount = MemoriesPlugin.get().getRecordedMemories().size();
            LOGGER.atInfo().log(
                    "Per-player memories start on this universe. The shared pool holds %d recorded memories, the"
                            + " floor every player gets with Migration SharedAsFloor",
                    floorCount);
            changed();
            return;
        }
        BsonValue floor = document.get("FloorCount");
        floorCount = floor != null && floor.isNumber() ? floor.asNumber().intValue() : 0;
        BsonValue saved = document.get("Players");
        if (saved == null || !saved.isDocument()) return;
        int unknown = 0;
        for (Map.Entry<String, BsonValue> entry : saved.asDocument().entrySet()) {
            UUID player;
            try {
                player = UUID.fromString(entry.getKey());
            } catch (IllegalArgumentException invalid) {
                LOGGER.atWarning().log("Ignoring per-player memories under %s, which is not a UUID", entry.getKey());
                continue;
            }
            if (!entry.getValue().isArray()) continue;
            Own own = new Own();
            for (BsonValue value : entry.getValue().asArray()) {
                if (!value.isDocument()) continue;
                Memory memory = decode(value.asDocument());
                if (memory != null) {
                    own.known.add(memory);
                } else {
                    own.unknown.add(value.asDocument());
                    unknown++;
                }
            }
            players.put(player, own);
        }
        if (unknown > 0) {
            LOGGER.atWarning().log("Keeping %d per-player memories that have no registered memory provider", unknown);
        }
    }

    @Nullable
    private static Memory decode(BsonDocument document) {
        try {
            Memory memory = Memory.CODEC.decode(document, new ExtraInfo());
            return memory == null || memory.getClass().getSimpleName().equals("UnknownMemory") ? null : memory;
        } catch (RuntimeException failure) {
            return null;
        }
    }

    private static BsonDocument snapshot() {
        BsonDocument saved = new BsonDocument();
        for (Map.Entry<UUID, Own> entry : players.entrySet()) {
            BsonArray memories = new BsonArray();
            for (Memory memory : entry.getValue().known) memories.add(Memory.CODEC.encode(memory, new ExtraInfo()));
            for (BsonDocument memory : entry.getValue().unknown) memories.add(memory);
            saved.put(entry.getKey().toString(), memories);
        }
        BsonDocument document = new BsonDocument();
        document.put("FloorCount", new BsonInt32(floorCount));
        document.put("Players", saved);
        return document;
    }
}
