package com.xytronix.perplayermemories;

import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.RefChangeSystem;
import com.hypixel.hytale.component.system.RefSystem;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.interaction.blocktrack.TrackedPlacement;
import com.hypixel.hytale.server.core.modules.interaction.components.PlacedByInteractionComponent;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.xytronix.perplayermemories.early.PlayerPlacements;
import javax.annotation.Nullable;

public final class PlayerPlacementSystems {

    private PlayerPlacementSystems() {}

    private static Query<ChunkStore> query() {
        return Query.and(
                PlacedByInteractionComponent.getComponentType(),
                TrackedPlacement.getComponentType(),
                BlockModule.BlockStateInfo.getComponentType());
    }

    public static final class Placed extends RefChangeSystem<ChunkStore, PlacedByInteractionComponent> {
        private final Query<ChunkStore> query = query();

        @Override
        public Query<ChunkStore> getQuery() {
            return query;
        }

        @Override
        public ComponentType<ChunkStore, PlacedByInteractionComponent> componentType() {
            return PlacedByInteractionComponent.getComponentType();
        }

        @Override
        public void onComponentAdded(
                Ref<ChunkStore> ref,
                PlacedByInteractionComponent placedBy,
                Store<ChunkStore> store,
                CommandBuffer<ChunkStore> buffer) {
            PlayerPlacements.track(buffer, ref, placedBy.getWhoPlacedUuid(), true);
        }

        @Override
        public void onComponentSet(
                Ref<ChunkStore> ref,
                @Nullable PlacedByInteractionComponent oldPlacedBy,
                PlacedByInteractionComponent placedBy,
                Store<ChunkStore> store,
                CommandBuffer<ChunkStore> buffer) {
            if (oldPlacedBy != null) PlayerPlacements.track(buffer, ref, oldPlacedBy.getWhoPlacedUuid(), false);
            PlayerPlacements.track(buffer, ref, placedBy.getWhoPlacedUuid(), true);
        }

        @Override
        public void onComponentRemoved(
                Ref<ChunkStore> ref,
                PlacedByInteractionComponent placedBy,
                Store<ChunkStore> store,
                CommandBuffer<ChunkStore> buffer) {
            PlayerPlacements.track(buffer, ref, placedBy.getWhoPlacedUuid(), false);
        }
    }

    public static final class Lifecycle extends RefSystem<ChunkStore> {
        private final Query<ChunkStore> query = query();

        @Override
        public Query<ChunkStore> getQuery() {
            return query;
        }

        @Override
        public void onEntityAdded(
                Ref<ChunkStore> ref, AddReason reason, Store<ChunkStore> store, CommandBuffer<ChunkStore> buffer) {
            if (reason != AddReason.LOAD) return;
            PlacedByInteractionComponent placedBy =
                    buffer.getComponent(ref, PlacedByInteractionComponent.getComponentType());
            if (placedBy != null) PlayerPlacements.track(buffer, ref, placedBy.getWhoPlacedUuid(), true);
        }

        @Override
        public void onEntityRemove(
                Ref<ChunkStore> ref, RemoveReason reason, Store<ChunkStore> store, CommandBuffer<ChunkStore> buffer) {
            if (reason != RemoveReason.REMOVE) return;
            PlacedByInteractionComponent placedBy =
                    buffer.getComponent(ref, PlacedByInteractionComponent.getComponentType());
            if (placedBy != null) PlayerPlacements.track(buffer, ref, placedBy.getWhoPlacedUuid(), false);
        }
    }
}
