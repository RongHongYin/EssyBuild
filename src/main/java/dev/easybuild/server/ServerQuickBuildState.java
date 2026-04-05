package dev.easybuild.server;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import dev.easybuild.ShapeMode;
import dev.easybuild.network.EasyBuildStateSyncPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/**
 * Server-side copy of quick-build mode and two-corner progress, updated from {@link EasyBuildStateSyncPayload}.
 * Chain ordinals match {@link dev.easybuild.client.ShapeBuildState.BuildChainKind}.
 */
public final class ServerQuickBuildState {
    public static final int CHAIN_NONE = 0;
    public static final int CHAIN_BREAK = 1;
    public static final int CHAIN_PLACE = 2;

    public record Snapshot(ShapeMode mode, @Nullable BlockPos start, int chainKindOrdinal) {
        public boolean hasStart() {
            return start != null;
        }

        /** Session started with attack / break selection. */
        public boolean breakSelecting() {
            return chainKindOrdinal == CHAIN_BREAK;
        }

        /** Session started with use-item + block / placement selection. */
        public boolean placeSelecting() {
            return chainKindOrdinal == CHAIN_PLACE;
        }
    }

    private static final Snapshot DEFAULT = new Snapshot(ShapeMode.DISABLED, null, CHAIN_NONE);

    private static final Map<UUID, Snapshot> MAP = new ConcurrentHashMap<>();

    private ServerQuickBuildState() {
    }

    public static Snapshot get(ServerPlayer player) {
        return MAP.getOrDefault(player.getUUID(), DEFAULT);
    }

    public static void remove(ServerPlayer player) {
        MAP.remove(player.getUUID());
    }

    public static void applySync(ServerPlayer player, EasyBuildStateSyncPayload p) {
        ShapeMode mode = ShapeMode.fromNetworkId(p.modeId());
        @Nullable BlockPos start = p.hasStart() ? p.anchorPos() : null;
        int src = p.hasStart() ? clampChain(p.anchorSourceOrdinal()) : CHAIN_NONE;
        MAP.put(player.getUUID(), new Snapshot(mode, start, src));
    }

    public static void clearPlacementStart(ServerPlayer player) {
        Snapshot s = get(player);
        MAP.put(player.getUUID(), new Snapshot(s.mode, null, CHAIN_NONE));
    }

    private static int clampChain(int ord) {
        if (ord < CHAIN_NONE || ord > CHAIN_PLACE) {
            return CHAIN_NONE;
        }
        return ord;
    }
}
