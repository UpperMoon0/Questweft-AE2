package dev.nstut.questweft.ae2;

import appeng.api.networking.pathing.ControllerState;
import appeng.api.networking.pathing.IPathingGrid;
import appeng.api.implementations.tiles.IWirelessAccessPoint;
import appeng.api.storage.ICellInventoryHandler;
import appeng.api.storage.IStorageChannel;
import appeng.core.AEConfig;
import appeng.core.features.AEFeature;
import appeng.me.cache.PathGridCache;
import appeng.me.GridNode;
import appeng.me.storage.DriveWatcher;
import appeng.tile.storage.TileDrive;
import appeng.parts.p2p.PartP2PTunnel;
import appeng.parts.automation.PartImportBus;
import appeng.parts.automation.PartExportBus;
import appeng.parts.AEBasePart;
import appeng.parts.misc.PartStorageBus;
import appeng.fluids.parts.PartFluidStorageBus;
import appeng.api.storage.data.IAEStack;
import appeng.me.storage.MEInventoryHandler;
import appeng.container.implementations.ContainerWirelessTerm;
import appeng.helpers.WirelessTerminalGuiObject;
import net.minecraft.util.EnumFacing;
import net.minecraft.entity.player.EntityPlayerMP;
import appeng.fluids.parts.PartFluidImportBus;
import appeng.fluids.parts.PartFluidExportBus;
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
import dev.nstut.questweft.api.Objective;
import dev.nstut.questweft.api.Objective.Picker;
import dev.nstut.questweft.api.Objective.Problem;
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
        dev.nstut.questweft.api.Processing.register(event, ID + ":assembly", "minecraft:items/quartz");
        dev.nstut.questweft.api.Processing.register(event, ID + ":requested_assembly", "minecraft:items/quartz");
        dev.nstut.questweft.api.Processing.register(event, ID + ":completed_job", "minecraft:items/redstone");
        Objective.register(ID + ":item_stock", Picker.ITEM, "items", LegacyMetrics::status);
        Objective.register(ID + ":patterns", Picker.ITEM, "patterns", LegacyMetrics::status);
        Objective.register(ID + ":fluid_stock", Picker.TEXT, "mB", LegacyMetrics::status);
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
            return SAMPLES.get(net, tile.getWorld().getTotalWorldTime(), "item/" + filter,
                    () -> stock(net, channel, key, false));
        }, LegacyMetrics::network);
        Metrics.register(event, ID + ":fluid_stock", "minecraft:items/bucket_water", (tile, filter) -> {
            IGrid net = network(tile);
            if (net == null || !StockFilter.fluid(filter)) return -1;
            FluidStack query = FluidRegistry.getFluidStack(filter, 1);
            if (query == null) return -1;
            IFluidStorageChannel channel = appeng.api.AEApi.instance().storage().getStorageChannel(IFluidStorageChannel.class);
            IAEFluidStack key = channel.createStack(query);
            if (key == null) return -1;
            return SAMPLES.get(net, tile.getWorld().getTotalWorldTime(), "fluid/" + filter,
                    () -> stock(net, channel, key, true));
        }, LegacyMetrics::network);
        shared(event, "controller", g -> g.<IPathingGrid>getCache(IPathingGrid.class).getControllerState() == ControllerState.CONTROLLER_ONLINE ? 1 : 0);
        shared(event, "channels", LegacyMetrics::channels);
        shared(event, "peak_channel_use", grid -> cables(grid, true));
        shared(event, "least_free_channels", grid -> cables(grid, false));
        Metrics.register(event, ID + ":local_channels", "minecraft:items/quartz", (tile, filter) -> {
            if (!filter.isEmpty() || network(tile) == null || !AEConfig.instance().isFeatureEnabled(AEFeature.CHANNELS)) return -1;
            IGridNode node = ((IGridHost)tile).getGridNode(AEPartLocation.INTERNAL);
            if (!(node instanceof GridNode)) return -1;
            java.util.Set<GridFlags> flags = node.getGridBlock().getFlags();
            return TickSamples.free(flags.contains(GridFlags.CANNOT_CARRY), flags.contains(GridFlags.DENSE_CAPACITY),
                    ((GridNode)node).usedChannels());
        }, tile -> tile);
        shared(event, "external_targets", LegacyMetrics::targets);
        shared(event, "wireless_clients", LegacyMetrics::clients);
        shared(event, "wireless", g -> count(g, m -> m instanceof IWirelessAccessPoint));
        shared(event, "importers", g -> count(g, m -> m instanceof PartImportBus || m instanceof PartFluidImportBus));
        shared(event, "exporters", g -> count(g, m -> m instanceof PartExportBus || m instanceof PartFluidExportBus));
        shared(event, "p2p", LegacyMetrics::linkedOutputs);
        for (String key : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"}) {
            Metrics.register(event, ID + ":" + key, "minecraft:items/quartz", (tile, filter) -> {
                IGrid grid = network(tile);
                if (grid == null) return -1;
                MediumFilter selection = MediumFilter.parse(filter);
                if (selection == null || !StockFilter.cell(selection.id, LegacyMetrics::registeredCell)) return -1;
                Item item = selection.id.isEmpty() ? null : ForgeRegistries.ITEMS.getValue(new ResourceLocation(selection.id));
                return SAMPLES.get(grid, tile.getWorld().getTotalWorldTime(), key + "/" + filter,
                        () -> cells(grid, key, item, selection));
            }, LegacyMetrics::network);
        }
        Metrics.register(event, ID + ":patterns", "minecraft:items/quartz", (tile, filter) -> {
            IGrid grid = network(tile);
            if (grid == null || !StockFilter.item(filter)) return -1;
            ResourceLocation id = new ResourceLocation(filter);
            if (!ForgeRegistries.ITEMS.containsKey(id)) return -1;
            ItemStack query = new ItemStack(ForgeRegistries.ITEMS.getValue(id));
            IAEItemStack key = appeng.api.AEApi.instance().storage().getStorageChannel(IItemStorageChannel.class).createStack(query);
            if (key == null) return -1;
            return grid.<ICraftingGrid>getCache(ICraftingGrid.class).getCraftingFor(key, null, 0, tile.getWorld()).size();
        }, LegacyMetrics::network);
        shared(event, "imported_fluid", g -> Traffic.read(g, PartFluidImportBus.class));
        shared(event, "exported_fluid", g -> Traffic.read(g, PartFluidExportBus.class));
        shared(event, "imported_items", g -> Traffic.read(g, PartImportBus.class));
        shared(event, "exported_items", g -> Traffic.read(g, PartExportBus.class));
        shared(event, "online", g -> 1);
        Objective.flag(ID + ":online");
        shared(event, "devices", g -> count(g, m -> true));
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

    private static long cables(IGrid grid, boolean utilization) {
        if (!AEConfig.instance().isFeatureEnabled(AEFeature.CHANNELS)) return -1;
        CableLoad load = new CableLoad();
        for (IGridNode node : grid.getNodes()) {
            if (!node.isActive() || !(node.getMachine() instanceof appeng.parts.networking.PartCable)
                    || node.hasFlag(GridFlags.CANNOT_CARRY)) continue;
            if (!(node instanceof GridNode)) return -1;
            load.include(node.hasFlag(GridFlags.DENSE_CAPACITY), ((GridNode)node).usedChannels());
        }
        return load.read(utilization);
    }

    private static long channels(IGrid grid) {
        IPathingGrid path = grid.getCache(IPathingGrid.class);
        if (!(path instanceof PathGridCache) || !AEConfig.instance().isFeatureEnabled(AEFeature.CHANNELS)) return -1;
        return ((PathGridCache)path).getChannelsInUse();
    }

    private static long linkedOutputs(IGrid grid) {
        long total = 0;
        for (IGridNode node : grid.getNodes()) {
            if (!(node.getMachine() instanceof PartP2PTunnel)) continue;
            PartP2PTunnel<?> tunnel = (PartP2PTunnel<?>)node.getMachine();
            // ME tunnels also publish an external-facing node on the transported
            // grid. Only the carrier node owns the frequency and the output.
            if (!tunnel.isOutput() || node != tunnel.getGridNode() || !node.isActive()) continue;
            PartP2PTunnel<?> input = tunnel.getInput();
            IGridNode source = input == null ? null : input.getGridNode();
            if (source != null && source.isActive() && source.getGrid() == grid) total++;
        }
        return total;
    }

    private static long count(IGrid grid, java.util.function.Predicate<IGridHost> matches) {
        long total = 0;
        for (IGridNode node : grid.getNodes()) {
            if (node.isActive() && matches.test(node.getMachine())) total++;
        }
        return total;
    }

    private static long clients(IGrid grid) {
        long total = 0;
        for (EntityPlayerMP player : grid.getPivot().getWorld().getMinecraftServer().getPlayerList().getPlayers()) {
            if (!(player.openContainer instanceof ContainerWirelessTerm)) continue;
            ContainerWirelessTerm terminal = (ContainerWirelessTerm) player.openContainer;
            if (!terminal.isValidContainer() || !(terminal.getTarget() instanceof WirelessTerminalGuiObject)) continue;
            WirelessTerminalGuiObject gui = (WirelessTerminalGuiObject)terminal.getTarget();
            if (!gui.rangeCheck()) continue;
            IGridNode node = gui.getActionableNode();
            if (node != null && node.isActive() && node.getGrid() == grid) total++;
        }
        return total;
    }

    private static TileEntity target(AEBasePart bus) {
        TileEntity host = bus.getTile();
        return host == null || host.isInvalid() ? null
                : ExternalViews.target(host.getWorld(), host.getPos().offset(bus.getSide().getFacing()));
    }

    private static long targets(IGrid grid) {
        java.util.Set<TileEntity> targets = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (IGridNode node : grid.getNodes()) {
            if (!node.isActive() || !(node.getMachine() instanceof PartStorageBus
                    || node.getMachine() instanceof PartFluidStorageBus)) continue;
            TileEntity target = target((AEBasePart)node.getMachine());
            if (target != null && !target.isInvalid()) targets.add(target);
        }
        return targets.size();
    }

    private static <T extends IAEStack<T>> long visible(MEInventoryHandler<T> handler, IStorageChannel<T> channel, T key) {
        if (handler == null || !handler.getAccess().hasPermission(appeng.api.config.AccessRestriction.READ)) return -1;
        T result = handler.getAvailableItems(channel.createList()).findPrecise(key);
        return result == null ? 0 : result.getStackSize();
    }

    private static <T extends IAEStack<T>> long stock(IGrid grid, IStorageChannel<T> channel, T key, boolean fluid) {
        T result = grid.<IStorageGrid>getCache(IStorageGrid.class).getInventory(channel).getStorageList().findPrecise(key);
        ExternalViews views = new ExternalViews();
        for (IGridNode node : grid.getNodes()) {
            if (!node.isActive() || !(fluid ? node.getMachine() instanceof PartFluidStorageBus
                    : node.getMachine() instanceof PartStorageBus)) continue;
            AEBasePart bus = (AEBasePart)node.getMachine();
            TileEntity tile = target(bus);
            if (tile == null) return -1;
            EnumFacing face = bus.getSide().getFacing().getOpposite();
            views.add(tile, face, fluid, () -> {
                if (fluid) return visible(((PartFluidStorageBus)bus).getInternalHandler(),
                        appeng.api.AEApi.instance().storage().getStorageChannel(IFluidStorageChannel.class), (IAEFluidStack)key);
                return visible(((PartStorageBus)bus).getInternalHandler(),
                        appeng.api.AEApi.instance().storage().getStorageChannel(IItemStorageChannel.class), (IAEItemStack)key);
            });
        }
        return views.stock(result == null ? 0 : result.getStackSize());
    }

    private static boolean registeredCell(String filter) {
        ResourceLocation id = new ResourceLocation(filter);
        if (!ForgeRegistries.ITEMS.containsKey(id)) return false;
        Item item = ForgeRegistries.ITEMS.getValue(id);
        return item != null && appeng.api.AEApi.instance().registries().cell().isCellHandled(new ItemStack(item));
    }

    private static long cells(IGrid grid, String metric, Item item, MediumFilter selection) {
        CellTotals<Item> totals = new CellTotals<>(item);
        IStorageChannel<?>[] channels = {
                appeng.api.AEApi.instance().storage().getStorageChannel(IItemStorageChannel.class),
                appeng.api.AEApi.instance().storage().getStorageChannel(IFluidStorageChannel.class)
        };
        for (IGridNode node : grid.getNodes()) {
            if (!(node.getMachine() instanceof TileDrive) || !node.isActive()) continue;
            TileDrive drive = (TileDrive)node.getMachine();
            for (IStorageChannel<?> channel : channels) {
                for (Object handler : drive.getCellArray(channel)) {
                    if (!(handler instanceof DriveWatcher)) continue;
                    Object inventory = ((DriveWatcher<?>)handler).getInternal();
                    if (inventory instanceof ICellInventoryHandler) {
                        ICellInventoryHandler<?> cell = (ICellInventoryHandler<?>)inventory;
                        if (cell.getCellInv() != null) {
                            ItemStack stack = cell.getCellInv().getItemStack();
                            if (!selection.matches(stack.getTagCompound())) continue;
                            totals.include(stack.getItem(),
                                    cell.getCellInv().getTotalBytes(), cell.getCellInv().getUsedBytes());
                            continue;
                        }
                    }
                    totals.include(null, 0, 0);
                }
            }
        }
        return totals.read(metric);
    }

    private static IGrid network(TileEntity tile) {
        // rv6 can reactivate an old grid after chunk unload while the detached
        // drive still reports isInvalid() == false. Never follow that endpoint.
        if (!(tile instanceof IGridHost) || tile.isInvalid() || tile.getWorld() == null
                || !tile.getWorld().isBlockLoaded(tile.getPos(), false)
                || tile.getWorld().getTileEntity(tile.getPos()) != tile) return null;
        IGridNode node = ((IGridHost)tile).getGridNode(AEPartLocation.INTERNAL);
        return node == null || !node.isActive() ? null : node.getGrid();
    }

    private static Problem status(TileEntity tile) {
        return tile instanceof IGridHost && network(tile) == null ? Problem.OFFLINE : Problem.FILTER;
    }

    @SubscribeEvent
    public static void endTick(net.minecraftforge.fml.common.gameevent.TickEvent.ServerTickEvent event) {
        if (event.phase == net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END) SAMPLES.clear();
    }

    private static final TickSamples<IGrid> SAMPLES = new TickSamples<>();

    private static void shared(RegistryEvent.Register<TaskType> event, String name, java.util.function.ToLongFunction<IGrid> probe) {
        Objective.register(ID + ":" + name, Picker.NONE, name.endsWith("_fluid") ? "mB" : name.equals("online") ? "online"
                : name.equals("peak_channel_use") ? "%" : name.equals("least_free_channels") ? "channels" : "",
                LegacyMetrics::status);
        Metrics.register(event, ID + ":" + name, "minecraft:items/quartz", (tile, filter) -> {
            IGrid grid = network(tile);
            return filter.isEmpty() && grid != null
                    ? SAMPLES.get(grid, tile.getWorld().getTotalWorldTime(), name, () -> probe.applyAsLong(grid)) : -1;
        }, LegacyMetrics::network);
    }
}
