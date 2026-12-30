package dev.nstut.questweft.ae2;

import appeng.api.networking.pathing.ChannelMode;
import appeng.api.networking.IGrid;
import appeng.parts.networking.CablePart;
import appeng.parts.p2p.MEP2PTunnelPart;

final class Channels {
    private Channels() {}

    // A grid has no single routing-independent free-channel count. Report its busiest cable.
    static long peak(IGrid grid) {
        var mode = grid.getPathingService().getChannelMode();
        if (mode == ChannelMode.INFINITE) return -1;
        long peak = -1;
        for (var node : grid.getNodes()) {
            if (!(node.getOwner() instanceof CablePart) || !node.isActive()) continue;
            int capacity = node.getMaxChannels(), used = node.getUsedChannels();
            if (capacity <= 0 || free(mode, capacity, used) < 0) return -1;
            peak = Math.max(peak, used * 100L / capacity);
        }
        return peak;
    }

    // ME outputs also own an outer node on the carried grid. Only the actual tunnel
    // node belongs to the transport grid and represents a linked output.
    static long linked(IGrid grid) {
        long linked = 0;
        for (var node : grid.getNodes()) {
            if (!node.isActive() || !(node.getOwner() instanceof appeng.parts.p2p.P2PTunnelPart<?> part)
                    || node != part.getGridNode() || !part.isOutput()) continue;
            var input = part.getInput();
            if (input != null && input.isActive()) linked++;
        }
        return linked;
    }

    static long tunnels(IGrid grid) {
        long carried = 0;
        for (var node : grid.getNodes()) {
            if (!node.isActive() || !(node.getOwner() instanceof MEP2PTunnelPart tunnel) || !tunnel.isOutput()
                    || node != tunnel.getGridNode() || tunnel.getInput() == null || !tunnel.getInput().isActive()) continue;
            var outer = tunnel.getExternalFacingNode();
            if (outer == null || !outer.isActive()) continue;
            long count = used(outer.getGrid().getPathingService().getChannelMode(), outer.getUsedChannels());
            if (count < 0 || count > Long.MAX_VALUE - carried) return -1;
            carried += count;
        }
        return carried;
    }

    static long used(ChannelMode mode, int used) {
        return mode == ChannelMode.INFINITE || used < 0 ? -1 : used;
    }

    static long free(ChannelMode mode, int capacity, int used) {
        if (used(mode, used) < 0 || capacity < used) return -1;
        return capacity - used;
    }
}
