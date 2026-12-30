package dev.nstut.questweft.ae2;

import appeng.api.networking.pathing.ChannelMode;

final class Channels {
    private Channels() {}

    static long peak(appeng.api.networking.IGrid grid) {
        var mode = grid.getPathingService().getChannelMode();
        if (mode == ChannelMode.INFINITE) return -1;
        long percent = -1;
        for (var node : grid.getNodes()) {
            if (!node.isActive() || !(node.getOwner() instanceof appeng.parts.networking.CablePart)) continue;
            int capacity = node.getMaxChannels();
            int channels = node.getUsedChannels();
            if (capacity <= 0 || free(mode, capacity, channels) < 0) return -1;
            percent = Math.max(percent, channels * 100L / capacity);
        }
        return percent;
    }

    static long used(ChannelMode mode, int used) {
        return mode == ChannelMode.INFINITE || used < 0 ? -1 : used;
    }

    static long free(ChannelMode mode, int capacity, int used) {
        if (used(mode, used) < 0 || capacity < used) return -1;
        return capacity - used;
    }
}
