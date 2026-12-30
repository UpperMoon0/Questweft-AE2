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
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.StackFilter;
import dev.nstut.questweft.api.Metrics.Failure;
import dev.nstut.questweft.api.Processing;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.function.ToLongFunction;

@Mod("questweft_ae2")
public final class QuestweftAE2 {
    public QuestweftAE2(IEventBus bus) {
        bus.addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ProviderRules.register();
            Processing.register("questweft_ae2:assembly", "minecraft:item/quartz");
            Processing.register("questweft_ae2:requested_assembly", "minecraft:item/quartz");
            Processing.registerOutput("questweft_ae2:completed_job", "minecraft:item/redstone", false, true);
            Processing.registerOutput("questweft_ae2:completed_fluid_job", "minecraft:item/bucket", true, true);
            Processing.registerOutput("questweft_ae2:delivered_item", "minecraft:item/chest", false);
            Processing.registerOutput("questweft_ae2:delivered_fluid", "minecraft:item/water_bucket", true);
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
            Metrics.externalTargets((target, filter, seen) -> stock(target, null, false, seen));
            for (boolean fluid : new boolean[]{false, true}) {
                String name = fluid ? "fluid_stock" : "item_stock";
                Metrics.register("questweft_ae2:" + name, fluid ? "minecraft:item/water_bucket" : "minecraft:item/iron_ingot",
                        (Metrics.MultiProbe)(target, filter, seen) -> stock(target, filter, fluid, seen), QuestweftAE2::networkIdentity);
            }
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
            grid("imported_fluid", "water_bucket", g -> BusTraffic.fluid(g, ImportBusPart.class));
            grid("exported_fluid", "bucket", g -> BusTraffic.fluid(g, ExportBusPart.class));
            grid("peak_channel_percent", "string", g -> Channels.peak(g));
            grid("p2p_channels", "ender_eye", g -> Channels.tunnels(g));
            grid("wireless_users", "ender_pearl", QuestweftAE2::wirelessUsers);
            grid("p2p", "ender_eye", Channels::linked);
            for (var key : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"})
                Metrics.register("questweft_ae2:" + key, "minecraft:item/amethyst_shard", (target, filter) -> {
                    var node = resolve(target);
                    if (node == null) return -1;
                    return cellReading(node.getGrid(), node.getLevel().getGameTime(), key, filter);
                }, QuestweftAE2::networkIdentity);
        });
    }

    // Only open, connected wireless terminal menus count. Carrying a terminal is insufficient.
    private static long wirelessUsers(IGrid grid) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return -1;
        long users = 0;
        for (var player : server.getPlayerList().getPlayers()) {
            if (player.hasDisconnected() || !(player.containerMenu instanceof appeng.menu.AEBaseMenu menu)
                    || !(menu.getTarget() instanceof appeng.helpers.WirelessTerminalMenuHost<?> host)
                    || !host.getLinkStatus().connected()) continue;
            var node = host.getActionableNode();
            if (node != null && node.isActive() && node.getGrid() == grid) users++;
        }
        return users;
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

    static boolean handled(net.minecraft.world.item.Item item) {
        return appeng.api.storage.StorageCells.isCellHandled(item.getDefaultInstance());
    }

    private long cellReading(IGrid grid, long tick, String key, String filter) {
        var requested = StackFilter.parse(filter);
        if (!filter.isEmpty() && (requested == null || !handled(requested.item())))
            return Metrics.unavailable(Failure.FILTER);
        return samples.get(grid, tick, key + "/" + filter, () -> cells(grid, key, requested));
    }

    static long cells(IGrid grid, String key, StackFilter requested) {
        if (requested != null && !handled(requested.item())) return Metrics.unavailable(Failure.FILTER);
        var totals = new CellTotals<>(requested == null ? null : requested.item());
        for (var drive : grid.getActiveMachines(DriveBlockEntity.class)) {
            for (int i = 0; i < drive.getCellCount(); i++) {
                if (requested != null && !requested.matches(drive.getInternalInventory().getStackInSlot(i))) continue;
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

    private static long stock(BlockEntity target, String filter, boolean fluid, java.util.Set<Object> seen) {
        var node = resolve(target);
        if (node == null) return -1;
        var grid = node.getGrid();
        var id = filter == null ? null : ResourceLocation.tryParse(filter);
        appeng.api.stacks.AEKey key = id == null ? null : fluid
                ? BuiltInRegistries.FLUID.getOptional(id).filter(f -> f != net.minecraft.world.level.material.Fluids.EMPTY)
                        .map(AEFluidKey::of).orElse(null)
                : BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != net.minecraft.world.item.Items.AIR)
                        .map(AEItemKey::of).orElse(null);
        if (filter != null && key == null) return Metrics.unavailable(Failure.FILTER);
        var scan = new dev.nstut.questweft.api.ExternalStock(target, seen);
        var buses = grid.getActiveMachines(appeng.parts.storagebus.StorageBusPart.class);
        for (var bus : buses) {
            var face = bus.getSide();
            var pos = bus.getBlockEntity().getBlockPos().relative(face);
            // AE2 exposes the configured, filtered inventory only when actually mounted.
            bus.mountInventories((view, priority) -> scan.mount(bus.getGridNode().getLevel(), pos, face.getOpposite(),
                    fluid, key == null ? null : () -> view.getAvailableStacks().get(key)));
        }
        if (key == null) return scan.targets();
        return scan.stock(() -> {
            var storage = grid.getStorageService();
            // No cached aggregate from a bus which was detached earlier in this tick.
            long amount = storage.getInventory().getAvailableStacks().get(key);
            if (amount <= 0 || buses.isEmpty()) return amount;
            long available = storage.getInventory().extract(key, amount, appeng.api.config.Actionable.SIMULATE,
                    new appeng.me.helpers.BaseActionSource());
            return available == amount ? amount : -1;
        });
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
