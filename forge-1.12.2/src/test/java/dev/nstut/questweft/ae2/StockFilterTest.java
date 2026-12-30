package dev.nstut.questweft.ae2;

import org.junit.Test;
import static org.junit.Assert.*;

public class StockFilterTest {
    @Test public void rejectAmbiguousItems() {
        assertTrue(StockFilter.item("minecraft:iron_ingot"));
        assertFalse(StockFilter.item(""));
        assertFalse(StockFilter.item("air"));
        assertFalse(StockFilter.item("minecraft:air"));
        assertFalse(StockFilter.item("test:one:two"));
        assertFalse(StockFilter.item("test:with space"));
    }

    @Test public void cellRequiresAHandledTypeOrTheWildcard() {
        java.util.function.Predicate<String> handled = "test:cell"::equals;
        assertTrue(StockFilter.cell("", handled));
        assertTrue(StockFilter.cell("test:cell", handled));
        assertFalse(StockFilter.cell("minecraft:diamond", handled));
        assertFalse(StockFilter.cell("test:missing", handled));
        assertFalse(StockFilter.cell("minecraft:air", id -> true));
        assertFalse(StockFilter.cell("broken", id -> true));
    }

    @Test public void requireValidFluidId() {
        assertTrue(StockFilter.fluid("test:molten_iron"));
        assertFalse(StockFilter.fluid(""));
        assertFalse(StockFilter.fluid("minecraft:empty"));
        assertFalse(StockFilter.fluid("test:"));
        assertTrue(StockFilter.fluid("water"));
    }
}
