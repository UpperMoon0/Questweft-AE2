package dev.nstut.questweft.ae2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class TickSamplesTest {
    @Test void isolatesNetworksFiltersAndTicks() {
        var samples = new TickSamples<Object>();
        var network = new Object();
        assertEquals(20, samples.get(network, 4, "iron", () -> 20));
        for (int i = 0; i < 10000; i++) {
            assertEquals(20, samples.get(network, 4, "iron", () -> { throw new AssertionError(); }));
        }
        assertEquals(12, samples.get(network, 4, "gold", () -> 12));
        assertEquals(37, samples.get(new Object(), 4, "iron", () -> 37));
        assertEquals(-1, samples.get(network, 5, "iron", () -> -1));
        assertEquals(5, samples.get(network, 1, "iron", () -> 5));
    }

    @Test void twoAnchorsCanSplitAndRejoinWithoutRetainingOldMeasurements() {
        var samples = new TickSamples<Object>();
        var first = new Object();
        var second = new Object();
        assertEquals(80, samples.get(first, 5, "items", () -> 80));
        assertEquals(80, samples.get(first, 5, "items", () -> { throw new AssertionError(); }));
        assertEquals(30, samples.get(first, 6, "items", () -> 30));
        assertEquals(45, samples.get(second, 6, "items", () -> 45));
        assertEquals(75, samples.get(second, 7, "items", () -> 75));
        assertEquals(75, samples.get(second, 7, "items", () -> { throw new AssertionError(); }));
    }

    @Test void utilizationFailsClosedAndNeverRoundsUp() {
        assertEquals(-1, TickSamples.percent(0, 0));
        assertEquals(-1, TickSamples.percent(2, 1));
        assertEquals(-1, TickSamples.percent(-1, 1));
        assertEquals(0, TickSamples.percent(0, 12));
        assertEquals(66, TickSamples.percent(2, 3));
        assertEquals(99, TickSamples.percent(Long.MAX_VALUE - 1, Long.MAX_VALUE));
        assertEquals(100, TickSamples.percent(Long.MAX_VALUE, Long.MAX_VALUE));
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
