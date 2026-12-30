package dev.nstut.questweft.ae2;

import appeng.api.networking.pathing.ControllerState;
import appeng.api.networking.pathing.IPathingGrid;
import appeng.api.implementations.tiles.IWirelessAccessPoint;
import appeng.api.storage.cells.ICellInventoryHandler;
import appeng.api.storage.IStorageChannel;
import appeng.core.AEConfig;
import appeng.api.features.AEFeature;
import appeng.me.cache.PathGridCache;
import appeng.me.GridNode;
import appeng.me.storage.DriveWatcher;
import appeng.tile.storage.DriveTileEntity;
import appeng.parts.p2p.P2PTunnelPart;
import appeng.parts.automation.ImportBusPart;
import appeng.parts.automation.ExportBusPart;
import appeng.fluids.parts.FluidImportBusPart;
import appeng.fluids.parts.FluidExportBusPart;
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
import dev.nstut.questweft.api.Metrics.Failure;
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
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(PatternKey::commands);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(LegacyMetrics::register);
    }

    private static void register() {
        ProviderRules.register();
        dev.nstut.questweft.api.Processing.register(ID + ":assembly", "minecraft:item/quartz");
        dev.nstut.questweft.api.Processing.register(ID + ":requested_assembly", "minecraft:item/quartz");
        dev.nstut.questweft.api.Processing.register(ID + ":completed_job", "minecraft:item/redstone");
        dev.nstut.questweft.api.Processing.register(ID + ":accepted_output", "minecraft:item/hopper");
        Metrics.register(ID + ":item_stock", "minecraft:item/iron_ingot", (Metrics.MultiProbe)(tile, filter, seen) -> {
            IGrid net = network(tile);
            if (net == null) return -1;
            if (!StockFilter.item(filter)) return Metrics.unavailable(Failure.FILTER);
            Item item = ForgeRegistries.ITEMS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.ITEMS.getValue(new ResourceLocation(filter)) : null;
            if (item == null) return Metrics.unavailable(Failure.FILTER);
            if (scanTargets(net, 0, seen) < 0) return Metrics.unavailable(Failure.STRUCTURE);
            ItemStack query = new ItemStack(item);
            IItemStorageChannel channel = appeng.core.Api.instance().storage().getStorageChannel(IItemStorageChannel.class);
            IAEItemStack key = channel.createStack(query);
            if (key == null) return Metrics.unavailable(Failure.FILTER);
            IAEItemStack result = net.<IStorageGrid>getCache(IStorageGrid.class)
                    .getInventory(channel).getStorageList().findPrecise(key);
            return result == null ? 0L : result.getStackSize();
        }, LegacyMetrics::network);
        Metrics.register(ID + ":fluid_stock", "minecraft:item/water_bucket", (Metrics.MultiProbe)(tile, filter, seen) -> {
            IGrid net = network(tile);
            if (net == null) return -1;
            if (!StockFilter.fluid(filter)) return Metrics.unavailable(Failure.FILTER);
            net.minecraft.fluid.Fluid fluid = ForgeRegistries.FLUIDS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.FLUIDS.getValue(new ResourceLocation(filter)) : null;
            if (fluid == null) return Metrics.unavailable(Failure.FILTER);
            if (scanTargets(net, 1, seen) < 0) return Metrics.unavailable(Failure.STRUCTURE);
            FluidStack query = new FluidStack(fluid, 1);
            IFluidStorageChannel channel = appeng.core.Api.instance().storage().getStorageChannel(IFluidStorageChannel.class);
            IAEFluidStack key = channel.createStack(query);
            if (key == null) return Metrics.unavailable(Failure.FILTER);
            IAEFluidStack result = net.<IStorageGrid>getCache(IStorageGrid.class)
                    .getInventory(channel).getStorageList().findPrecise(key);
            return result == null ? 0L : result.getStackSize();
        }, LegacyMetrics::network);
        shared("controller", g -> g.<IPathingGrid>getCache(IPathingGrid.class).getControllerState() == ControllerState.CONTROLLER_ONLINE ? 1 : 0);
        shared("channels", LegacyMetrics::channels);
        Metrics.register(ID + ":local_channels", "minecraft:item/quartz", (tile, filter) -> {
            if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            if (network(tile) == null || !AEConfig.instance().isFeatureEnabled(AEFeature.CHANNELS)) return -1;
            IGridNode node = ((IGridHost)tile).getGridNode(AEPartLocation.INTERNAL);
            if (!(node instanceof GridNode)) return -1;
            java.util.Set<GridFlags> flags = node.getGridBlock().getFlags();
            return TickSamples.free(flags.contains(GridFlags.CANNOT_CARRY), flags.contains(GridFlags.DENSE_CAPACITY),
                    ((GridNode)node).usedChannels());
        }, tile -> tile);
        Metrics.register(ID + ":external_targets", "minecraft:item/redstone", (Metrics.MultiProbe)(tile, filter, seen) -> {
            if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            IGrid grid = network(tile);
            return grid == null ? -1 : scanTargets(grid, -1, seen);
        }, LegacyMetrics::network);
        shared("wireless_users", LegacyMetrics::wirelessUsers);
        shared("p2p_channels", LegacyMetrics::tunnelChannels);
        shared("channel_peak", LegacyMetrics::peakChannels);
        shared("wireless", g -> count(g, m -> m instanceof IWirelessAccessPoint));
        shared("importers", g -> count(g, m -> m instanceof ImportBusPart || m instanceof FluidImportBusPart));
        shared("exporters", g -> count(g, m -> m instanceof ExportBusPart || m instanceof FluidExportBusPart));
        shared("p2p", LegacyMetrics::linkedOutputs);
        for (String key : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"}) {
            Metrics.register(ID + ":" + key, "minecraft:item/quartz", (tile, filter) -> {
                IGrid grid = network(tile);
                if (grid == null) return -1;
                MediumFilter item = filter.isEmpty() ? null : MediumFilter.parse(filter);
                if (!filter.isEmpty() && (item == null || !appeng.core.Api.instance().registries().cell()
                        .isCellHandled(new ItemStack(item.item)))) return Metrics.unavailable(Failure.FILTER);
                return SAMPLES.get(grid, tile.getLevel().getGameTime(), key + "/" + filter,
                        () -> cells(grid, key, item));
            }, LegacyMetrics::network);
        }
        Metrics.register(ID + ":patterns", "minecraft:item/quartz", (tile, filter) -> {
            IGrid grid = network(tile);
            if (grid == null) return -1;
            if (!StockFilter.item(filter)) return Metrics.unavailable(Failure.FILTER);
            ResourceLocation id = new ResourceLocation(filter);
            if (!ForgeRegistries.ITEMS.containsKey(id)) return Metrics.unavailable(Failure.FILTER);
            ItemStack query = new ItemStack(ForgeRegistries.ITEMS.getValue(id));
            IAEItemStack key = appeng.core.Api.instance().storage().getStorageChannel(IItemStorageChannel.class).createStack(query);
            if (key == null) return Metrics.unavailable(Failure.FILTER);
            return grid.<ICraftingGrid>getCache(ICraftingGrid.class).getCraftingFor(key, null, 0, tile.getLevel()).size();
        }, LegacyMetrics::network);
        shared("imported_items", g -> Traffic.read(g, ImportBusPart.class));
        shared("exported_items", g -> Traffic.read(g, ExportBusPart.class));
        shared("imported_fluids", n -> Traffic.read(n, FluidImportBusPart.class));
        shared("exported_fluids", n -> Traffic.read(n, FluidExportBusPart.class));
        shared("online", g -> 1);
        shared("devices", g -> count(g, m -> true));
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

    private static long wirelessUsers(IGrid grid) {
        net.minecraft.server.MinecraftServer server = net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return -1;
        int users = 0;
        for (net.minecraft.entity.player.ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
            if (!(player.containerMenu instanceof appeng.container.me.items.WirelessTermContainer)) continue;
            Object target = ((appeng.container.me.items.WirelessTermContainer) player.containerMenu).getTarget();
            if (!(target instanceof appeng.helpers.WirelessTerminalGuiObject)) continue;
            IGridNode node = ((appeng.helpers.WirelessTerminalGuiObject) target).getActionableNode();
            if (node != null && node.isActive() && node.getGrid() == grid) users++;
        }
        return users;
    }

    private static long tunnelChannels(IGrid grid) {
        if (!AEConfig.instance().isFeatureEnabled(AEFeature.CHANNELS)) return -1;
        long total = 0;
        for (IGridNode node : grid.getNodes()) {
            if (!(node.getMachine() instanceof appeng.parts.p2p.MEP2PTunnelPart) || !linkedOutput(grid, node)) continue;
            appeng.parts.p2p.MEP2PTunnelPart tunnel = (appeng.parts.p2p.MEP2PTunnelPart) node.getMachine();
            IGridNode outside = tunnel.getExternalFacingNode();
            if (outside instanceof GridNode && outside.isActive())
                total += ((GridNode) outside).usedChannels();
        }
        return total;
    }

    private static long peakChannels(IGrid grid) {
        if (!AEConfig.instance().isFeatureEnabled(AEFeature.CHANNELS)) return -1;
        long peak = 0;
        for (IGridNode node : grid.getNodes()) {
            if (!node.isActive() || !(node instanceof GridNode) || node.hasFlag(GridFlags.CANNOT_CARRY)) continue;
            int capacity = node.hasFlag(GridFlags.DENSE_CAPACITY) ? 32 : 8;
            int used = ((GridNode) node).usedChannels();
            if (used >= 0 && used <= capacity) peak = Math.max(peak, TickSamples.percent(used, capacity));
        }
        return peak;
    }

    private static long channels(IGrid grid) {
        IPathingGrid path = grid.getCache(IPathingGrid.class);
        if (!(path instanceof PathGridCache) || !AEConfig.instance().isFeatureEnabled(AEFeature.CHANNELS)) return -1;
        return ((PathGridCache)path).getChannelsInUse();
    }

    private static long linkedOutputs(IGrid grid) {
        long total = 0;
        for (IGridNode node : grid.getNodes()) {
            if (linkedOutput(grid, node)) total++;
        }
        return total;
    }

    private static boolean linkedOutput(IGrid grid, IGridNode node) {
        if (!node.isActive() || !(node.getMachine() instanceof P2PTunnelPart)) return false;
        P2PTunnelPart<?> tunnel = (P2PTunnelPart<?>)node.getMachine();
        // An ME tunnel exposes the same part through its carrier and external proxies.
        if (node != tunnel.getGridNode() || node.getGrid() != grid || !tunnel.isOutput()) return false;
        P2PTunnelPart<?> input = tunnel.getInput();
        IGridNode source = input == null ? null : input.getGridNode();
        return source != null && source.isActive() && source.getGrid() == grid;
    }

    // Identify loaded endpoints by the actual block entity. Wrappers and bus faces can differ.
    static long externalTargets(IGrid network) {
        return scanTargets(network, -1, new java.util.HashSet<>());
    }

    // The upstream stock list is already aggregated. Once two live views of the
    // same kind share a target, subtracting a guessed amount could also overcredit
    // maximum or exact goals. Mark that stock unavailable until the alias is gone.
    private static long scanTargets(IGrid network, int kind, java.util.Set<Object> seen) {
        // The set spans all contributing networks in one SUM. Include dimension so equal
        // coordinates in different worlds remain independent. Defer publication until valid.
        java.util.Set<Object> targets = new java.util.HashSet<>();
        for (IGridNode node : network.getNodes()) {
            if (!node.isActive() || node.getGrid() != network
                    || (!(node.getMachine() instanceof appeng.parts.misc.StorageBusPart)
                    && !(node.getMachine() instanceof appeng.fluids.parts.FluidStorageBusPart))) continue;
            appeng.parts.AEBasePart bus = (appeng.parts.AEBasePart)node.getMachine();
            if (kind >= 0 && (bus instanceof appeng.fluids.parts.FluidStorageBusPart) != (kind == 1)) continue;
            TileEntity tile = bus.getTile();
            if (tile == null || tile.isRemoved() || !(tile.getLevel() instanceof net.minecraft.world.server.ServerWorld)
                    || bus.getSide().getFacing() == null) continue;
            net.minecraft.world.server.ServerWorld world = (net.minecraft.world.server.ServerWorld)tile.getLevel();
            net.minecraft.util.math.BlockPos pos = tile.getBlockPos().relative(bus.getSide().getFacing());
            net.minecraft.world.chunk.Chunk chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) {
                if (kind >= 0) return -1;
                continue;
            }
            TileEntity target = chunk.getBlockEntity(pos);
            if (target == null || target.isRemoved()) continue;
            Object key = ExternalBacking.key(world, target, kind >= 0);
            if (key == null) return -1;
            if (kind >= 0 && (!targets.add(key) || seen.contains(key))) return -1;
            if (kind < 0) targets.add(key);
        }
        int before = seen.size();
        seen.addAll(targets);
        int distinct = seen.size() - before;
        return kind < 0 && !targets.isEmpty() && distinct == 0 ? -2 : distinct;
    }

    private static long count(IGrid grid, java.util.function.Predicate<IGridHost> matches) {
        long total = 0;
        for (IGridNode node : grid.getNodes()) {
            if (node.isActive() && matches.test(node.getMachine())) total++;
        }
        return total;
    }

    private static long cells(IGrid grid, String metric, MediumFilter item) {
        CellTotals<Item> totals = new CellTotals<>(item == null ? null : item.item);
        IStorageChannel<?>[] channels = {
                appeng.core.Api.instance().storage().getStorageChannel(IItemStorageChannel.class),
                appeng.core.Api.instance().storage().getStorageChannel(IFluidStorageChannel.class)
        };
        for (IGridNode node : grid.getNodes()) {
            if (!(node.getMachine() instanceof DriveTileEntity) || !node.isActive()) continue;
            DriveTileEntity drive = (DriveTileEntity)node.getMachine();
            for (IStorageChannel<?> channel : channels) {
                for (Object handler : drive.getCellArray(channel)) {
                    if (!(handler instanceof DriveWatcher)) continue;
                    Object inventory = ((DriveWatcher<?>)handler).getInternal();
                    if (inventory instanceof ICellInventoryHandler) {
                        ICellInventoryHandler<?> cell = (ICellInventoryHandler<?>)inventory;
                        if (cell.getCellInv() != null) {
                            ItemStack stack = cell.getCellInv().getItemStack();
                            if (item != null && !item.matches(stack)) continue;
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
        if (!(tile instanceof IGridHost) || tile.isRemoved()
                || !(tile.getLevel() instanceof net.minecraft.world.server.ServerWorld)) return null;
        net.minecraft.util.math.BlockPos pos = tile.getBlockPos();
        net.minecraft.world.chunk.Chunk chunk = ((net.minecraft.world.server.ServerWorld)tile.getLevel())
                .getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || chunk.getBlockEntity(pos) != tile) return Metrics.absent(Failure.NETWORK);
        IGridNode node = ((IGridHost)tile).getGridNode(AEPartLocation.INTERNAL);
        return node == null || !node.isActive() ? Metrics.absent(Failure.NETWORK) : node.getGrid();
    }

    private static final TickSamples<IGrid> SAMPLES = new TickSamples<>();

    private static void shared(String name, java.util.function.ToLongFunction<IGrid> probe) {
        Metrics.register(ID + ":" + name, "minecraft:item/quartz", (tile, filter) -> {
            IGrid grid = network(tile);
            if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            return grid != null
                    ? SAMPLES.get(grid, tile.getLevel().getGameTime(), name, () -> probe.applyAsLong(grid)) : -1;
        }, LegacyMetrics::network);
    }
}
