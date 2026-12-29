package dev.nstut.questweft.ae2;

import org.junit.Test;
import static org.junit.Assert.*;

public class TickSamplesTest {
    @Test public void endTickDropsLiveNetworkWithoutWaitingForAnotherRead() {
        TickSamples<Object> samples = new TickSamples<>();
        Object network = new Object();
        assertEquals(1, samples.get(network, 8, "online", () -> 1));
        samples.clear();
        assertEquals(0, samples.get(network, 8, "online", () -> 0));
    }

    @Test public void invalidAndOverflowingTotalsRemainUnavailable() {
        assertEquals(-1, TickSamples.add(20, -1));
        assertEquals(-1, TickSamples.add(-1, 20));
        assertEquals(-1, TickSamples.add(Long.MAX_VALUE, 1));
        assertEquals(6, TickSamples.add(1, 5));
    }

    @Test public void utilizationRoundsDownAndHandlesLargeValues() {
        assertEquals(66, TickSamples.percent(2, 3));
        assertEquals(99, TickSamples.percent(Long.MAX_VALUE - 1, Long.MAX_VALUE));
        assertEquals(-1, TickSamples.percent(0, 0));
        assertEquals(-1, TickSamples.percent(4, 3));
    }

    @Test public void largeNetworkSharesOneReadPerMetricAndTick() {
        TickSamples<Object> samples = new TickSamples<>();
        Object first = new Object(), other = new Object();
        int[] reads = {0};
        for (int link = 0; link < 10000; link++) {
            assertEquals(1, samples.get(first, 10, "devices", () -> ++reads[0]));
        }
        assertEquals(2, samples.get(other, 10, "devices", () -> ++reads[0]));
        assertEquals(3, samples.get(first, 10, "jobs", () -> ++reads[0]));
        assertEquals(4, samples.get(first, 11, "devices", () -> ++reads[0]));
    }

    @Test public void channelCapacityRequiresAValidCarryingNode() {
        assertEquals(-1, TickSamples.free(true, false, 0));
        assertEquals(-1, TickSamples.free(false, false, 10));
        assertEquals(0, TickSamples.free(false, false, 8));
        assertEquals(24, TickSamples.free(false, true, 8));
    }

    @Test public void cellTypeRestrictsCountsAndByteDenominator() {
        Object small = new Object(), large = new Object();
        CellTotals<Object> totals = new CellTotals<>(small);
        totals.include(large, 65536, 1);
        totals.include(null, 0, 0);
        assertEquals(-1, totals.read("cell_percent"));
        totals.include(small, 1024, 512);
        totals.include(small, 1024, 1024);
        assertEquals(2, totals.read("cells"));
        assertEquals(2048, totals.read("cell_capacity"));
        assertEquals(1536, totals.read("cell_used"));
        assertEquals(75, totals.read("cell_percent"));
    }

    @Test public void allCellsIncludeOpaqueHandlersAndGuardOverflow() {
        CellTotals<Object> totals = new CellTotals<>(null);
        totals.include(null, 0, 0);
        totals.include(new Object(), Long.MAX_VALUE, 1);
        totals.include(new Object(), 1, 0);
        assertEquals(3, totals.read("cells"));
        assertEquals(-1, totals.read("cell_capacity"));
        assertEquals(-1, totals.read("cell_percent"));
    }
}
