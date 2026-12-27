package dev.nstut.questweft.ae2;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fluids.FluidRegistry;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.channels.IFluidStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEFluidStack;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.tileentity.TileEntity;
import appeng.api.networking.*;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.util.AEPartLocation;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.RegistryEvent;
import com.feed_the_beast.ftbquests.quest.task.TaskType;

@Mod(modid = LegacyMetrics.ID, name = "Questweft AE2", useMetadata = true,
        acceptedMinecraftVersions = "[1.12.2]", dependencies = "required-after:questweft@[0.0.1,);required-after:appliedenergistics2")
@Mod.EventBusSubscriber(modid = LegacyMetrics.ID)
public final class LegacyMetrics {
    static final String ID = "questweft_ae2";

    @SubscribeEvent
    public static void register(RegistryEvent.Register<TaskType> event) {
        Metrics.register(event, ID + ":item_stock", "minecraft:items/iron_ingot", (tile, filter) -> {
            IGrid net = network(tile);
            if (net == null || !StockFilter.item(filter)) return -1;
            Item item = ForgeRegistries.ITEMS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.ITEMS.getValue(new ResourceLocation(filter)) : null;
            if (item == null) return -1;
            ItemStack query = new ItemStack(item);
            IItemStorageChannel channel = appeng.api.AEApi.instance().storage().getStorageChannel(IItemStorageChannel.class);
            IAEItemStack key = channel.createStack(query);
            if (key == null) return -1;
            IAEItemStack result = net.<IStorageGrid>getCache(IStorageGrid.class)
                    .getInventory(channel).getStorageList().findPrecise(key);
            return result == null ? 0L : result.getStackSize();
        }, LegacyMetrics::network);
        Metrics.register(event, ID + ":fluid_stock", "minecraft:items/bucket_water", (tile, filter) -> {
            IGrid net = network(tile);
            if (net == null || !StockFilter.fluid(filter)) return -1;
            FluidStack query = FluidRegistry.getFluidStack(filter, 1);
            if (query == null) return -1;
            IFluidStorageChannel channel = appeng.api.AEApi.instance().storage().getStorageChannel(IFluidStorageChannel.class);
            IAEFluidStack key = channel.createStack(query);
            if (key == null) return -1;
            IAEFluidStack result = net.<IStorageGrid>getCache(IStorageGrid.class)
                    .getInventory(channel).getStorageList().findPrecise(key);
            return result == null ? 0L : result.getStackSize();
        }, LegacyMetrics::network);
        shared(event, "online", g -> 1);
        shared(event, "devices", g -> g.getNodes().size());
        shared(event, "power", g -> (long)g.<IEnergyGrid>getCache(IEnergyGrid.class).getStoredPower());
        shared(event, "power_capacity", g -> (long)g.<IEnergyGrid>getCache(IEnergyGrid.class).getMaxStoredPower());
        shared(event, "consumption", g -> (long)(1000D * g.<IEnergyGrid>getCache(IEnergyGrid.class).getAvgPowerUsage()));
        shared(event, "cpu_count", g -> g.<ICraftingGrid>getCache(ICraftingGrid.class).getCpus().size());
        shared(event, "cpu_bytes", g -> g.<ICraftingGrid>getCache(ICraftingGrid.class).getCpus().stream()
                .mapToLong(cpu -> cpu.getAvailableStorage()).max().orElse(0));
        shared(event, "coprocessors", g -> g.<ICraftingGrid>getCache(ICraftingGrid.class).getCpus().stream()
                .mapToLong(cpu -> cpu.getCoProcessors()).sum());
        shared(event, "jobs", g -> g.<ICraftingGrid>getCache(ICraftingGrid.class).getCpus().stream()
                .filter(cpu -> cpu.isBusy()).count());
    }

    private static IGrid network(TileEntity tile) {
        if (!(tile instanceof IGridHost)) return null;
        IGridNode node = ((IGridHost)tile).getGridNode(AEPartLocation.INTERNAL);
        return node == null || !node.isActive() ? null : node.getGrid();
    }

    private static void shared(RegistryEvent.Register<TaskType> event, String name, java.util.function.ToLongFunction<IGrid> probe) {
        Metrics.register(event, ID + ":" + name, "minecraft:items/quartz", (tile, filter) -> {
            IGrid grid = network(tile);
            return filter.isEmpty() && grid != null ? probe.applyAsLong(grid) : -1;
        }, LegacyMetrics::network);
    }
}
