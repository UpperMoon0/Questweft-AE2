package dev.nstut.questweft.ae2;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEFluidKey;
import appeng.parts.automation.IOBusPart;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;

/** Separate gross item and fluid movements. Never publish these to the processing API. */
public final class BusTraffic {
    private static final Map<IOBusPart, TransferWindow> WINDOWS = new WeakHashMap<>();
    private static final Map<IOBusPart, TransferWindow> FLUIDS = new WeakHashMap<>();
    private BusTraffic() {}

    public static void record(IActionSource source, AEKey key, long amount, Class<? extends IOBusPart> expected) {
        if (amount <= 0 || (!(key instanceof AEItemKey) && !(key instanceof AEFluidKey)) || source.player().isPresent()) return;
        var machine = source.machine().orElse(null);
        if (!(machine instanceof IOBusPart bus) || !expected.isInstance(bus)
                || !(bus.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var node = bus.getGridNode();
        if (node == null || !node.isActive()) return;
        (key instanceof AEFluidKey ? FLUIDS : WINDOWS).computeIfAbsent(bus, ignored -> new TransferWindow()).add(node.getGrid(), level.getGameTime(), amount);
    }

    static <T extends IOBusPart> long read(IGrid grid, Class<T> type) {
        return read(grid, type, WINDOWS);
    }

    static <T extends IOBusPart> long fluid(IGrid grid, Class<T> type) {
        return read(grid, type, FLUIDS);
    }

    private static <T extends IOBusPart> long read(IGrid grid, Class<T> type, Map<IOBusPart, TransferWindow> histories) {
        long total = 0;
        for (T bus : grid.getActiveMachines(type)) {
            var window = histories.get(bus);
            if (window == null) continue;
            long amount = window.read(grid, bus.getLevel().getGameTime());
            if (amount < 0 || amount > Long.MAX_VALUE - total) return -1;
            total += amount;
        }
        return total;
    }
}
