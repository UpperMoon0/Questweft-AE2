package dev.nstut.questweft.ae2;

import appeng.api.networking.pathing.ChannelMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChannelsTest {
    @Test void disabledChannelsAreUnavailableEvenForZeroThresholds() {
        assertEquals(-1, Channels.used(ChannelMode.INFINITE, 0));
        assertEquals(-1, Channels.free(ChannelMode.INFINITE, Integer.MAX_VALUE, 2));
    }

    @Test void localCapacityComesFromBoundedNodeRatherThanGridTotals() {
        for (var mode : ChannelMode.values()) {
            if (mode == ChannelMode.INFINITE) continue;
            int max = mode.getAdHocNetworkChannels();
            assertEquals(max - 3, Channels.free(mode, max, 3));
            assertEquals(0, Channels.free(mode, max, max));
            assertEquals(-1, Channels.free(mode, max, max + 1));
            assertEquals(-1, Channels.free(mode, max, -1));
        }
    }
}
