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
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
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

    public static IAEStack<?> acceptFluid(IMEMonitor<appeng.api.storage.data.IAEFluidStack> inventory,
                                           IAEStack<?> input, Actionable mode, IActionSource actor, AEBasePart bus) {
        long offered = input.getStackSize();
        IAEStack<?> remainder = inventory.injectItems((appeng.api.storage.data.IAEFluidStack)input, mode, actor);
        if (mode == Actionable.MODULATE) record(bus, offered, remainder == null ? 0 : remainder.getStackSize());
        return remainder;
    }

    public static int deliverFluid(IFluidHandler destination, FluidStack input, boolean commit, AEBasePart bus) {
        int offered = input.amount;
        int accepted = destination.fill(input, commit);
        if (commit && accepted > 0 && accepted <= offered) record(bus, offered, offered - accepted);
        return accepted;
    }

    public static ItemStack deliver(InventoryAdaptor destination, ItemStack input, AEBasePart bus) {
        int offered = input.getCount();
        ItemStack remainder = destination.addItems(input);
        record(bus, offered, remainder.getCount());
        return remainder;
    }

    private static void record(AEBasePart bus, long offered, long refused) {
        if (refused < 0 || refused >= offered) return;
        IGridNode node = bus.getGridNode();
        if (node == null || !node.isActive()) return;
        WINDOWS.computeIfAbsent(bus, key -> new TransferWindow())
                .add(node.getGrid(), bus.getTile().getWorld().getTotalWorldTime(), offered - refused);
    }

    static long read(IGrid grid, Class<? extends AEBasePart> type) {
        long total = 0;
        for (IGridNode node : grid.getNodes()) {
            if (!node.isActive() || !type.isInstance(node.getMachine())) continue;
            AEBasePart bus = type.cast(node.getMachine());
            TransferWindow history = WINDOWS.get(bus);
            if (history == null) continue;
            long value = history.read(grid, bus.getTile().getWorld().getTotalWorldTime());
            if (value < 0 || value > Long.MAX_VALUE - total) return -1;
            total += value;
        }
        return total;
    }
}
