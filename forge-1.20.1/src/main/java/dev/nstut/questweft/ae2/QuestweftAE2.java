package dev.nstut.questweft.ae2;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.pathing.ControllerState;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.me.cells.BasicCellInventory;
import appeng.parts.automation.ExportBusPart;
import appeng.parts.automation.ImportBusPart;
import appeng.parts.p2p.P2PTunnelPart;
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.Metrics.Failure;
import dev.nstut.questweft.api.Processing;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.function.ToLongFunction;

@Mod("questweft_ae2")
public final class QuestweftAE2 {
    public QuestweftAE2(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        bus.addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ProviderRules.register();
            Processing.register("questweft_ae2:cpu_assembly", "minecraft:item/quartz");
            Processing.register("questweft_ae2:assembly", "minecraft:item/quartz");
            Processing.register("questweft_ae2:requested_assembly", "minecraft:item/quartz");
            Processing.register("questweft_ae2:completed_job", "minecraft:item/redstone");
            Processing.registerUnits("questweft_ae2:delivered_items", "minecraft:item/chest");
            Processing.registerUnits("questweft_ae2:assembled_items", "minecraft:item/quartz");
            Processing.registerFluidJobs("questweft_ae2:fluid_jobs", "minecraft:item/water_bucket");
            Processing.registerFluid("questweft_ae2:delivered_fluid", "minecraft:item/water_bucket");
            Processing.registerFluid("questweft_ae2:completed_fluid", "minecraft:item/water_bucket");
            grid("imported_fluid", "water_bucket", g -> BusTraffic.read(g, ImportBusPart.class, true));
            grid("exported_fluid", "water_bucket", g -> BusTraffic.read(g, ExportBusPart.class, true));
            grid("wireless_clients", "ender_pearl", QuestweftAE2::wireless);
            Metrics.register("questweft_ae2:external_targets", "minecraft:item/chest",
                    (Metrics.MultiProbe)(target, filter, seen) -> {
                        if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
                        var owner = resolve(target);
                        return owner == null ? -1 : externalTargets(owner.getGrid(), seen);
                    }, QuestweftAE2::networkIdentity);
            grid("p2p_channels", "ender_eye", g -> tunnels(g, true));
            grid("peak_channel_percent", "string", Channels::peak);
            grid("adhoc_free", "string", g -> {
                var path = g.getPathingService();
                if (path.getControllerState() != ControllerState.NO_CONTROLLER) return -1;
                var mode = path.getChannelMode();
                return Channels.free(mode, mode.getAdHocNetworkChannels(), path.getUsedChannels());
            });
            grid("online", "redstone", g -> 1);
            grid("controller", "comparator", g ->
                    g.getPathingService().getControllerState() == ControllerState.CONTROLLER_ONLINE ? 1 : 0);
            grid("channels", "string", g -> Channels.used(g.getPathingService().getChannelMode(),
                    g.getPathingService().getUsedChannels()));
            Metrics.register("questweft_ae2:local_channels", "minecraft:item/string", (target, filter) -> {
                if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
                var node = resolve(target);
                if (node == null) return -1;
                return Channels.free(node.getGrid().getPathingService().getChannelMode(),
                        node.getMaxChannels(), node.getUsedChannels());
            }, target -> target);
            grid("devices", "redstone", g -> java.util.stream.StreamSupport.stream(g.getNodes().spliterator(), false).filter(IGridNode::isActive).count());
            grid("cpu_count", "quartz", g -> g.getCraftingService().getCpus().size());
            grid("cpu_bytes", "quartz", g -> g.getCraftingService().getCpus().stream()
                    .mapToLong(ICraftingCPU::getAvailableStorage).max().orElse(0));
            grid("coprocessors", "quartz", g -> g.getCraftingService().getCpus().stream()
                    .mapToLong(ICraftingCPU::getCoProcessors).sum());
            grid("jobs", "clock_00", g -> g.getCraftingService().getCpus().stream().filter(ICraftingCPU::isBusy).count());
            filtered("item_stock", "iron_ingot", (g, id) -> BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != net.minecraft.world.item.Items.AIR).map(AEItemKey::of)
                    .map(i -> g.getStorageService().getCachedInventory().get(i)).orElse(-1L));
            filtered("fluid_stock", "water_bucket", (g, id) -> BuiltInRegistries.FLUID.getOptional(id).filter(f -> f != net.minecraft.world.level.material.Fluids.EMPTY).map(AEFluidKey::of)
                    .map(f -> g.getStorageService().getCachedInventory().get(f)).orElse(-1L));
            filtered("patterns", "paper", (g, id) -> BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != net.minecraft.world.item.Items.AIR).map(AEItemKey::of)
                    .map(i -> (long) g.getCraftingService().getCraftingFor(i).size()).orElse(-1L));
            grid("power", "redstone", g -> (long) g.getEnergyService().getStoredPower());
            grid("power_capacity", "redstone", g -> (long) g.getEnergyService().getMaxStoredPower());
            grid("consumption", "redstone", g -> (long) (1000 * g.getEnergyService().getAvgPowerUsage()));
            grid("wireless", "ender_pearl", g -> g.getActiveMachines(WirelessAccessPointBlockEntity.class).size());
            grid("importers", "hopper", g -> g.getActiveMachines(ImportBusPart.class).size());
            grid("exporters", "hopper", g -> g.getActiveMachines(ExportBusPart.class).size());
            grid("imported_items", "hopper", g -> BusTraffic.read(g, ImportBusPart.class));
            grid("exported_items", "hopper", g -> BusTraffic.read(g, ExportBusPart.class));
            grid("p2p", "ender_eye", g -> tunnels(g, false));
            for (var key : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"})
                Metrics.register("questweft_ae2:" + key, "minecraft:item/amethyst_shard", (target, filter) -> {
                    var node = resolve(target);
                    if (node == null) return -1;
                    var item = MediumFilter.parse(filter);
                    if (!filter.isEmpty() && item == null) return Metrics.unavailable(Failure.FILTER);
                    var grid = node.getGrid();
                    return samples.get(grid, node.getLevel().getGameTime(), key + "/" + filter,
                            () -> cells(grid, key, item));
                }, QuestweftAE2::networkIdentity);
        });
    }

    private static long wireless(IGrid grid) {
        return wireless(grid, grid.getPivot().getLevel().getServer().getPlayerList().getPlayers());
    }

    static long wireless(IGrid grid, java.util.Collection<net.minecraft.server.level.ServerPlayer> clients) {
        long count = 0;
        for (var player : clients) {
            if (!(player.containerMenu instanceof appeng.menu.AEBaseMenu menu)
                    || !(menu.getTarget() instanceof dev.nstut.questweft.ae2.mixin.WirelessSession session)) continue;
            var point = session.questweft$accessPoint();
            var node = point == null ? null : point.getActionableNode();
            if (node != null && node.isActive() && node.getGrid() == grid) count++;
        }
        return count;
    }

    static long externalTargets(IGrid grid) {
        return externalTargets(grid, new java.util.HashSet<>());
    }

    // A loaded target can expose the same physical storage through several proxy blocks.
    private static long externalTargets(IGrid grid, java.util.Set<Object> seen) {
        var targets = new java.util.HashSet<Object>();
        var positions = new java.util.HashSet<net.minecraft.core.GlobalPos>();
        for (var bus : grid.getActiveMachines(appeng.parts.storagebus.StorageBusPart.class)) {
            if (bus.getInternalHandler() == null || bus.getInternalHandler() instanceof appeng.me.storage.NullInventory) continue;
            var level = bus.getGridNode().getLevel();
            var pos = bus.getBlockEntity().getBlockPos().relative(bus.getSide());
            var face = bus.getSide().getOpposite();
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            var endpoint = chunk == null ? null : chunk.getBlockEntity(pos);
            if (endpoint == null || endpoint.isRemoved()
                    || !positions.add(net.minecraft.core.GlobalPos.of(level.dimension(), pos))) continue;
            Object view = endpoint.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, face)
                    .resolve().orElse(null);
            if (view == null) view = endpoint.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, face)
                    .resolve().orElse(null);
            var backing = view == null ? endpoint : dev.nstut.questweft.api.StockIdentity.resolve(endpoint, view);
            if (backing == null || backing instanceof BlockEntity block && block.isRemoved()) return -1;
            targets.add(backing);
        }
        if (targets.isEmpty()) return 0;
        targets.removeAll(seen);
        if (targets.isEmpty()) return -2;
        seen.addAll(targets);
        return targets.size();
    }

    // An ME output owns both its ordinary node and an external node on the carried grid.
    // Charge the link and its utilization to the tunnel network only.
    static long tunnels(IGrid grid, boolean channels) {
        long total = 0;
        for (var node : grid.getNodes()) {
            if (!(node.getOwner() instanceof P2PTunnelPart<?> tunnel)
                    || tunnel.getGridNode() != node || !node.isActive() || !tunnel.isOutput()) continue;
            var input = tunnel.getInput();
            if (input == null || !input.isActive()) continue;
            if (!channels) {
                total++;
            } else if (tunnel instanceof appeng.parts.p2p.MEP2PTunnelPart me) {
                var carried = me.getExternalFacingNode();
                if (carried == null || !carried.isActive()) continue;
                long used = Channels.used(carried.getGrid().getPathingService().getChannelMode(), carried.getUsedChannels());
                if (used < 0) return -1;
                total += used;
            }
        }
        return total;
    }

    private static IGridNode resolve(BlockEntity target) {
        if (!(target.getLevel() instanceof ServerLevel level) || target.isRemoved()
                || level.getChunkSource().getChunkNow(target.getBlockPos().getX() >> 4,
                        target.getBlockPos().getZ() >> 4) == null) return null;
        IGridNode result = null;
        for (var side : Direction.values()) {
            var node = GridHelper.getExposedNode(level, target.getBlockPos(), side);
            if (node == null) continue;
            // A multipart bridge can expose separate grids on different faces.
            if (result != null && result != node) return null;
            result = node;
        }
        if (result == null) return null;
        return result.isActive() ? result : Metrics.absent(Failure.NETWORK);
    }

    static long cells(IGrid grid, String key, MediumFilter filter) {
        var totals = new CellTotals<>(filter == null ? null : filter.item());
        for (var drive : grid.getActiveMachines(DriveBlockEntity.class)) {
            for (int i = 0; i < drive.getCellCount(); i++) {
                if (filter != null && !filter.matches(drive.getInternalInventory().getStackInSlot(i))) continue;
                var cell = drive.getOriginalCellInventory(i);
                if (cell == null) continue;
                if (cell instanceof BasicCellInventory basic) {
                    totals.include(drive.getCellItem(i), basic.getTotalBytes(), basic.getUsedBytes());
                } else {
                    totals.include(drive.getCellItem(i), 0, 0);
                }
            }
        }
        return totals.read(key);
    }

    private final TickSamples<IGrid> samples = new TickSamples<>();

    private static IGrid networkIdentity(BlockEntity target) {
        var node = resolve(target);
        return node == null ? null : node.getGrid();
    }

    private void grid(String name, String icon, ToLongFunction<IGrid> read) {
        Metrics.register("questweft_ae2:" + name, "minecraft:item/" + icon, (target, filter) -> {
            if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            var node = resolve(target);
            if (node == null) return -1;
            var grid = node.getGrid();
            return samples.get(grid, node.getLevel().getGameTime(), name, () -> read.applyAsLong(grid));
        }, QuestweftAE2::networkIdentity);
    }

    private interface Filtered {
        long read(IGrid network, ResourceLocation id);
    }

    private void filtered(String name, String icon, Filtered read) {
        Metrics.register("questweft_ae2:" + name, "minecraft:item/" + icon, (target, filter) -> {
            var id = ResourceLocation.tryParse(filter);
            var node = resolve(target);
            if (node == null) return -1;
            if (id == null) return Metrics.unavailable(Failure.FILTER);
            var grid = node.getGrid();
            long value = samples.get(grid, node.getLevel().getGameTime(), name + "/" + id, () -> read.read(grid, id));
            return value < 0 ? Metrics.unavailable(Failure.FILTER) : value;
        }, QuestweftAE2::networkIdentity);
    }
}
