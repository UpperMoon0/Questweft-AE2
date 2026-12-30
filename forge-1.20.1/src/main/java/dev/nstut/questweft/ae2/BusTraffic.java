package dev.nstut.questweft.ae2;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.parts.automation.IOBusPart;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;

/** Gross item and fluid movements in separate windows. Never publish these to the processing API. */
public final class BusTraffic {
    private static final Map<IOBusPart, TransferWindow> WINDOWS = new WeakHashMap<>();
    private static final Map<IOBusPart, TransferWindow> FLUIDS = new WeakHashMap<>();
    private BusTraffic() {}

    public static void record(IActionSource source, AEKey key, long amount, Class<? extends IOBusPart> expected) {
        if (amount <= 0 || source.player().isPresent()) return;
        boolean fluid = key instanceof appeng.api.stacks.AEFluidKey;
        if (!fluid && !(key instanceof AEItemKey)) return;
        var machine = source.machine().orElse(null);
        if (!(machine instanceof IOBusPart bus) || !expected.isInstance(bus)
                || !(bus.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var node = bus.getGridNode();
        if (node == null || !node.isActive()) return;
        (fluid ? FLUIDS : WINDOWS).computeIfAbsent(bus, ignored -> new TransferWindow()).add(node.getGrid(), level.getGameTime(), amount);
    }

    static <T extends IOBusPart> long read(IGrid grid, Class<T> type) {
        return read(grid, type, false);
    }

    static <T extends IOBusPart> long read(IGrid grid, Class<T> type, boolean fluid) {
        long total = 0;
        for (T bus : grid.getActiveMachines(type)) {
            var window = (fluid ? FLUIDS : WINDOWS).get(bus);
            if (window == null) continue;
            long amount = window.read(grid, bus.getLevel().getGameTime());
            if (amount < 0 || amount > Long.MAX_VALUE - total) return -1;
            total += amount;
        }
        return total;
    }
}
