package dev.nstut.questweft.ae2;

import appeng.api.networking.pathing.ChannelMode;

final class Channels {
    private Channels() {}

    static long used(ChannelMode mode, int used) {
        return mode == ChannelMode.INFINITE || used < 0 ? -1 : used;
    }

    static long free(ChannelMode mode, int capacity, int used) {
        if (used(mode, used) < 0 || capacity < used) return -1;
        return capacity - used;
    }
}
