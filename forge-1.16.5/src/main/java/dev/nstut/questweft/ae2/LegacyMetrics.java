package dev.nstut.questweft.ae2;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.channels.IFluidStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEFluidStack;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import appeng.api.networking.*;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.util.AEPartLocation;

@Mod(LegacyMetrics.ID)
public final class LegacyMetrics {
    static final String ID = "questweft_ae2";

    public LegacyMetrics() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(LegacyMetrics::register);
    }

    private static void register() {
        Metrics.register(ID + ":item_stock", "minecraft:item/iron_ingot", (tile, filter) -> {
            IGrid net = network(tile);
            if (net == null || !StockFilter.item(filter)) return -1;
            Item item = ForgeRegistries.ITEMS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.ITEMS.getValue(new ResourceLocation(filter)) : null;
            if (item == null) return -1;
            ItemStack query = new ItemStack(item);
            IItemStorageChannel channel = appeng.core.Api.instance().storage().getStorageChannel(IItemStorageChannel.class);
            IAEItemStack key = channel.createStack(query);
            if (key == null) return -1;
            IAEItemStack result = net.<IStorageGrid>getCache(IStorageGrid.class)
                    .getInventory(channel).getStorageList().findPrecise(key);
            return result == null ? 0L : result.getStackSize();
        }, LegacyMetrics::network);
        Metrics.register(ID + ":fluid_stock", "minecraft:item/water_bucket", (tile, filter) -> {
            IGrid net = network(tile);
            if (net == null || !StockFilter.fluid(filter)) return -1;
            net.minecraft.fluid.Fluid fluid = ForgeRegistries.FLUIDS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.FLUIDS.getValue(new ResourceLocation(filter)) : null;
            if (fluid == null) return -1;
            FluidStack query = new FluidStack(fluid, 1);
            IFluidStorageChannel channel = appeng.core.Api.instance().storage().getStorageChannel(IFluidStorageChannel.class);
            IAEFluidStack key = channel.createStack(query);
            if (key == null) return -1;
            IAEFluidStack result = net.<IStorageGrid>getCache(IStorageGrid.class)
                    .getInventory(channel).getStorageList().findPrecise(key);
            return result == null ? 0L : result.getStackSize();
        }, LegacyMetrics::network);
        shared("online", g -> 1);
        shared("devices", g -> g.getNodes().size());
        shared("power", g -> (long)g.<IEnergyGrid>getCache(IEnergyGrid.class).getStoredPower());
        shared("power_capacity", g -> (long)g.<IEnergyGrid>getCache(IEnergyGrid.class).getMaxStoredPower());
        shared("consumption", g -> (long)(1000D * g.<IEnergyGrid>getCache(IEnergyGrid.class).getAvgPowerUsage()));
        shared("cpu_count", g -> g.<ICraftingGrid>getCache(ICraftingGrid.class).getCpus().size());
        shared("cpu_bytes", g -> g.<ICraftingGrid>getCache(ICraftingGrid.class).getCpus().stream()
                .mapToLong(cpu -> cpu.getAvailableStorage()).max().orElse(0));
        shared("coprocessors", g -> g.<ICraftingGrid>getCache(ICraftingGrid.class).getCpus().stream()
                .mapToLong(cpu -> cpu.getCoProcessors()).sum());
        shared("jobs", g -> g.<ICraftingGrid>getCache(ICraftingGrid.class).getCpus().stream()
                .filter(cpu -> cpu.isBusy()).count());
    }

    private static IGrid network(TileEntity tile) {
        if (!(tile instanceof IGridHost)) return null;
        IGridNode node = ((IGridHost)tile).getGridNode(AEPartLocation.INTERNAL);
        return node == null || !node.isActive() ? null : node.getGrid();
    }

    private static void shared(String name, java.util.function.ToLongFunction<IGrid> probe) {
        Metrics.register(ID + ":" + name, "minecraft:item/quartz", (tile, filter) -> {
            IGrid grid = network(tile);
            return filter.isEmpty() && grid != null ? probe.applyAsLong(grid) : -1;
        }, LegacyMetrics::network);
    }
}
