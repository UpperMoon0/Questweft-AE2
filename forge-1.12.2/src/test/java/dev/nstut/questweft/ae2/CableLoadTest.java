package dev.nstut.questweft.ae2;

import org.junit.Test;
import static org.junit.Assert.*;

public class CableLoadTest {
    @Test public void mixedLinksUseIndependentExtrema() {
        CableLoad load = new CableLoad();
        assertEquals(-1, load.read(true));
        load.include(false, 3);
        load.include(true, 26);
        assertEquals(81, load.read(true));
        assertEquals(5, load.read(false));
        load.include(false, 8);
        assertEquals(100, load.read(true));
        assertEquals(0, load.read(false));
    }

    @Test public void invalidCableInvalidatesWholeSample() {
        CableLoad load = new CableLoad();
        load.include(false, 9);
        load.include(true, 0);
        assertEquals(-1, load.read(true));
        assertEquals(-1, load.read(false));
    }
}
