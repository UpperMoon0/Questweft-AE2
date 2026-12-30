package dev.nstut.questweft.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.IMEInventory;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEStack;
import appeng.parts.AEBasePart;
import appeng.util.InventoryAdaptor;
import net.minecraft.item.ItemStack;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.storage.data.IAEItemStack;
import appeng.util.Platform;
import java.util.Map;
import java.util.WeakHashMap;

public final class Traffic {
    private static final Map<AEBasePart, TransferWindow> WINDOWS = new WeakHashMap<>();
    private Traffic() {}

    public static IAEStack<?> powered(IEnergySource source, IMEInventory<IAEItemStack> inventory,
                                      IAEStack<?> input, IActionSource actor, AEBasePart bus) {
        long offered = input.getStackSize();
        IAEItemStack remainder = Platform.poweredInsert(source, inventory, (IAEItemStack)input, actor);
        record(bus, offered, remainder == null ? 0 : remainder.getStackSize());
        return remainder;
    }

    // The unpowered retry receives only the rejected portion of poweredInsert.
    public static IAEStack<?> retry(IMEMonitor<IAEItemStack> inventory, IAEStack<?> input,
                                    Actionable mode, IActionSource actor, AEBasePart bus) {
        long offered = input.getStackSize();
        IAEItemStack remainder = inventory.injectItems((IAEItemStack)input, mode, actor);
        if (mode == Actionable.MODULATE) record(bus, offered, remainder == null ? 0 : remainder.getStackSize());
        return remainder;
    }

    public static ItemStack deliver(InventoryAdaptor destination, ItemStack input, AEBasePart bus) {
        int offered = input.getCount();
        ItemStack remainder = destination.addItems(input);
        record(bus, offered, remainder.getCount());
        return remainder;
    }

    public static void fluid(AEBasePart bus, int offered, int moved) {
        if (moved > 0 && moved <= offered) record(bus, offered, offered - moved);
    }

    private static void record(AEBasePart bus, long offered, long refused) {
        if (refused < 0 || refused >= offered) return;
        IGridNode node = bus.getGridNode();
        if (node == null || !node.isActive()) return;
        WINDOWS.computeIfAbsent(bus, key -> new TransferWindow())
                .add(node.getGrid(), bus.getTile().getLevel().getGameTime(), offered - refused);
    }

    static long read(IGrid grid, Class<? extends AEBasePart> type) {
        long total = 0;
        for (IGridNode node : grid.getNodes()) {
            if (!node.isActive() || !type.isInstance(node.getMachine())) continue;
            AEBasePart bus = type.cast(node.getMachine());
            TransferWindow history = WINDOWS.get(bus);
            if (history == null) continue;
            long value = history.read(grid, bus.getTile().getLevel().getGameTime());
            if (value < 0 || value > Long.MAX_VALUE - total) return -1;
            total += value;
        }
        return total;
    }
}
