package com.xytronix.perplayermemories.early;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.codec.codecs.map.MapCodec;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Resource;
import com.hypixel.hytale.component.ResourceType;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.interaction.components.PlacedByInteractionComponent;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.ChunkSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

public final class PlayerPlacements implements Resource<ChunkStore> {

    public static final String ID = "PerPlayerMemories_PlayerPlacements";

    private static final MapCodec<long[], HashMap<String, long[]>> BLOCKS =
            new MapCodec<>(Codec.LONG_ARRAY, HashMap::new, false);

    public static final BuilderCodec<PlayerPlacements> CODEC = BuilderCodec.builder(
                    PlayerPlacements.class, PlayerPlacements::new)
            .append(
                    new KeyedCodec<>("Players", new MapCodec<>(BLOCKS, HashMap::new, false)),
                    PlayerPlacements::decode,
                    PlayerPlacements::encode)
            .add()
            .build();

    private static volatile ResourceType<ChunkStore, PlayerPlacements> resourceType;

    private final Map<UUID, Map<String, LongOpenHashSet>> players = new HashMap<>();

    public static void setResourceType(ResourceType<ChunkStore, PlayerPlacements> type) {
        resourceType = type;
    }

    @Nullable
    public static ResourceType<ChunkStore, PlayerPlacements> resourceType() {
        return resourceType;
    }

    public static void track(
            ComponentAccessor<ChunkStore> accessor, Ref<ChunkStore> ref, @Nullable UUID placer, boolean placed) {
        ResourceType<ChunkStore, PlayerPlacements> type = resourceType;
        if (type == null || placer == null) return;
        BlockModule.BlockStateInfo info = accessor.getComponent(ref, BlockModule.BlockStateInfo.getComponentType());
        if (info == null) return;
        Ref<ChunkStore> sectionRef = info.getSectionRef();
        if (sectionRef == null || !sectionRef.isValid()) return;
        ChunkSection section = accessor.getComponent(sectionRef, ChunkSection.getComponentType());
        if (section == null) return;
        int index = info.getIndex();
        int localX = ChunkUtil.xFromIndex(index),
                localY = ChunkUtil.yFromIndex(index),
                localZ = ChunkUtil.zFromIndex(index);
        long position = pack(
                ChunkUtil.worldCoordFromLocalCoord(section.getX(), localX),
                ChunkUtil.worldCoordFromLocalCoord(section.getY(), localY),
                ChunkUtil.worldCoordFromLocalCoord(section.getZ(), localZ));
        PlayerPlacements placements = accessor.getResource(type);
        if (!placed) {
            placements.remove(placer, position);
            return;
        }
        BlockSection blocks = accessor.getComponent(sectionRef, BlockSection.getComponentType());
        BlockType blockType =
                blocks == null ? null : BlockType.getAssetMap().getAsset(blocks.get(localX, localY, localZ));
        if (blockType != null) placements.add(placer, blockType.getId(), position);
    }

    public synchronized int count(ChunkStore chunkStore, UUID placer, String blockName) {
        Map<String, LongOpenHashSet> blocks = players.get(placer);
        LongOpenHashSet positions = blocks == null ? null : blocks.get(blockName);
        if (positions == null) return 0;
        var store = chunkStore.getStore();
        for (LongIterator iterator = positions.iterator(); iterator.hasNext(); ) {
            long position = iterator.nextLong();
            int x = x(position), y = y(position), z = z(position);
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) continue;
            BlockSection section = store.getComponent(sectionRef, BlockSection.getComponentType());
            if (section == null) continue;
            BlockType blockType = BlockType.getAssetMap().getAsset(section.get(x, y, z));
            if (blockType == null || !blockName.equals(blockType.getId())) {
                iterator.remove();
                continue;
            }
            Ref<ChunkStore> blockRef = BlockModule.getBlockEntity(store, sectionRef, x, y, z);
            if (blockRef == null) continue;
            PlacedByInteractionComponent placedBy =
                    store.getComponent(blockRef, PlacedByInteractionComponent.getComponentType());
            if (placedBy == null || !placer.equals(placedBy.getWhoPlacedUuid())) iterator.remove();
        }
        return positions.size();
    }

    private synchronized void add(UUID placer, String blockName, long position) {
        players.computeIfAbsent(placer, ignored -> new HashMap<>())
                .computeIfAbsent(blockName, ignored -> new LongOpenHashSet())
                .add(position);
    }

    private synchronized void remove(UUID placer, long position) {
        Map<String, LongOpenHashSet> blocks = players.get(placer);
        if (blocks == null) return;
        blocks.values().removeIf(positions -> positions.remove(position) && positions.isEmpty());
        if (blocks.isEmpty()) players.remove(placer);
    }

    private static void decode(PlayerPlacements placements, @Nullable Map<String, Map<String, long[]>> saved) {
        if (saved == null) return;
        for (Map.Entry<String, Map<String, long[]>> player : saved.entrySet()) {
            UUID placer;
            try {
                placer = UUID.fromString(player.getKey());
            } catch (IllegalArgumentException invalid) {
                continue;
            }
            for (Map.Entry<String, long[]> block : player.getValue().entrySet()) {
                if (block.getValue().length == 0) continue;
                placements
                        .players
                        .computeIfAbsent(placer, ignored -> new HashMap<>())
                        .put(block.getKey(), new LongOpenHashSet(block.getValue()));
            }
        }
    }

    private static Map<String, Map<String, long[]>> encode(PlayerPlacements placements) {
        synchronized (placements) {
            Map<String, Map<String, long[]>> saved = new HashMap<>();
            for (Map.Entry<UUID, Map<String, LongOpenHashSet>> player : placements.players.entrySet()) {
                Map<String, long[]> blocks = new HashMap<>();
                for (Map.Entry<String, LongOpenHashSet> block :
                        player.getValue().entrySet()) {
                    blocks.put(block.getKey(), block.getValue().toLongArray());
                }
                saved.put(player.getKey().toString(), blocks);
            }
            return saved;
        }
    }

    static long pack(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38 | ((long) z & 0x3FFFFFFL) << 12 | (y & 0xFFFL);
    }

    static int x(long position) {
        return (int) (position >> 38);
    }

    static int z(long position) {
        return (int) (position << 26 >> 38);
    }

    static int y(long position) {
        return (int) (position << 52 >> 52);
    }

    @Override
    public synchronized Resource<ChunkStore> clone() {
        PlayerPlacements copy = new PlayerPlacements();
        for (Map.Entry<UUID, Map<String, LongOpenHashSet>> player : players.entrySet()) {
            Map<String, LongOpenHashSet> blocks = new HashMap<>();
            for (Map.Entry<String, LongOpenHashSet> block : player.getValue().entrySet()) {
                blocks.put(block.getKey(), new LongOpenHashSet(block.getValue()));
            }
            copy.players.put(player.getKey(), blocks);
        }
        return copy;
    }
}
