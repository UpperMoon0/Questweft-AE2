package dev.nstut.questweft.acceptance;

import com.feed_the_beast.ftbquests.quest.*;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import dev.nstut.questweft.api.Metrics;
import java.util.HashMap;
import java.util.Map;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.fluids.*;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import appeng.api.AEApi;
import appeng.api.definitions.IBlocks;
import appeng.api.parts.IPartHost;
import appeng.api.util.AEColor;
import appeng.api.util.AEPartLocation;
import appeng.parts.automation.PartExportBus;
import appeng.tile.storage.TileDrive;

/** Disposable physical transfer and registered probe checks. Never distribute. */
@Mod(modid="traffictrial", version="0.0.1", serverSideOnly=true, dependencies="required-after:questweft_ae2")
@Mod.EventBusSubscriber(modid="traffictrial")
public final class TrafficTrial {
    private static final BlockPos ROOT = new BlockPos(8, 100, 8);
    private static final Map<String, Metrics.Probe> probes = new HashMap<>();
    private static TileEntityChest input, output;
    private static TileEntity target, original;
    private static int tick;
    private static long imports, exports;

    static long read(String id, String filter) throws Exception {
        if (!probes.containsKey(id)) {
            Quest quest = new Quest(new Chapter(ServerQuestFile.INSTANCE));
            Object task = TaskType.createTask(quest, "questweft_ae2:" + id);
            if (id.equals("peak_channel_use")) {
                com.feed_the_beast.ftbquests.quest.task.Task loaded = ServerQuestFile.INSTANCE.getTask(0x007a2003);
                check(loaded != null && loaded.getType() == ((com.feed_the_beast.ftbquests.quest.task.Task)task).getType(), "chapter type");
                net.minecraft.nbt.NBTTagCompound data = new net.minecraft.nbt.NBTTagCompound();
                loaded.writeData(data);
                check(data.getLong("threshold") == 25 && data.getInteger("duration") == 100
                        && filter.equals(data.getString("filter")), "imported fields");
                System.out.println("TRIAL chapter task=" + loaded.getCodeString() + " " + data);
                task = loaded;
            }
            java.lang.reflect.Field field = task.getClass().getDeclaredField("probe");
            field.setAccessible(true);
            probes.put(id, (Metrics.Probe)field.get(task));
        }
        return probes.get(id).read(target, filter);
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
    }

    private static ItemStack diamonds(int count) { return new ItemStack(Items.DIAMOND, count); }

    private static TileEntityChest chest(WorldServer world, BlockPos pos) {
        world.setBlockState(pos, Blocks.CHEST.getDefaultState());
        return (TileEntityChest)world.getTileEntity(pos);
    }

    private static void installFluids(WorldServer world) {
        IBlocks blocks = AEApi.instance().definitions().blocks();
        world.setBlockState(ROOT, blocks.energyCellCreative().maybeBlock().get().getDefaultState());
        world.setBlockState(ROOT.north(), blocks.drive().maybeBlock().get().getDefaultState());
        target = world.getTileEntity(ROOT.north());
        check(((TileDrive)target).getInternalInventory().insertItem(0,
                AEApi.instance().definitions().items().fluidCell1k().maybeStack(1).get(), false).isEmpty(), "cell");
        for (boolean inbound : new boolean[]{true, false}) {
            BlockPos pos = inbound ? ROOT.west() : ROOT.east();
            AEPartLocation side = inbound ? AEPartLocation.WEST : AEPartLocation.EAST;
            world.setBlockState(pos, blocks.multiPart().maybeBlock().get().getDefaultState());
            IPartHost host = (IPartHost)world.getTileEntity(pos);
            ItemStack cable = AEApi.instance().definitions().parts().cableGlass().stack(AEColor.TRANSPARENT, 1);
            check(host.addPart(cable, AEPartLocation.INTERNAL, null, null) != null, "cable");
            ItemStack bus = (inbound ? AEApi.instance().definitions().parts().fluidImportBus()
                    : AEApi.instance().definitions().parts().fluidExportBus()).maybeStack(1).get();
            check(host.addPart(bus, side, null, null) != null, "bus");
            if (!inbound) ((appeng.fluids.parts.PartFluidExportBus)host.getPart(side)).getConfig()
                    .setFluidInSlot(0, appeng.fluids.util.AEFluidStack.fromFluidStack(water(1000)));
        }
    }

    static void build(WorldServer world) {
        IBlocks blocks = AEApi.instance().definitions().blocks();
        world.setBlockState(ROOT, blocks.energyCellCreative().maybeBlock().get().getDefaultState());
        world.setBlockState(ROOT.north(), blocks.drive().maybeBlock().get().getDefaultState());
        target = world.getTileEntity(ROOT.north());
        check(((TileDrive)target).getInternalInventory().insertItem(0,
                AEApi.instance().definitions().items().cell1k().maybeStack(1).get(), false).isEmpty(), "cell");
        for (boolean inbound : new boolean[]{true, false}) {
            BlockPos pos = inbound ? ROOT.west() : ROOT.east();
            AEPartLocation side = inbound ? AEPartLocation.WEST : AEPartLocation.EAST;
            world.setBlockState(pos, blocks.multiPart().maybeBlock().get().getDefaultState());
            IPartHost host = (IPartHost)world.getTileEntity(pos);
            ItemStack cable = AEApi.instance().definitions().parts().cableGlass().stack(AEColor.TRANSPARENT, 1);
            check(host.addPart(cable, AEPartLocation.INTERNAL, null, null) != null, "cable");
            ItemStack bus = (inbound ? AEApi.instance().definitions().parts().importBus()
                    : AEApi.instance().definitions().parts().exportBus()).maybeStack(1).get();
            check(host.addPart(bus, side, null, null) != null, "bus");
            for (int i = 0; i < 3; i++) {
                ItemStack card = AEApi.instance().definitions().materials().cardSpeed().maybeStack(1).get();
                check((inbound ? ((appeng.parts.automation.PartImportBus)host.getPart(side)).getInventoryByName("upgrades")
                        : ((PartExportBus)host.getPart(side)).getInventoryByName("upgrades")).insertItem(i, card, false).isEmpty(), "speed");
            }
            if (!inbound) ((PartExportBus)host.getPart(side)).getInventoryByName("config").insertItem(0, diamonds(1), false);
        }
    }

    static void inspect(WorldServer world) throws Exception {
        long use = read("peak_channel_use", ""), free = read("least_free_channels", "");
        System.out.println("TRIAL cable utilization=" + use + " free=" + free);
        check(free >= 0 && free <= 8 && use == (8 - free) * 100 / 8, "cable reading");
    }

    private static void verify(int count, int sent, int received) throws Exception {
        int stored = 0;
        for (int i = 0; i < output.getSizeInventory(); i++) {
            ItemStack stack = output.getStackInSlot(i);
            if (stack.getItem() == Items.DIAMOND) stored += stack.getCount();
        }
        long stock = read("item_stock", "minecraft:diamond");
        System.out.println("TRIAL tick=" + tick + " output=" + stored + " stock=" + stock
                + " importedTicks=" + imports + " exportedTicks=" + exports);
        check(input.isEmpty() && count == stored && stock == (count == 0 ? 9 : 70 - count), "item conservation");
        check(imports == 20L * received && exports == 20L * sent, "trailing windows");
    }

    private static final BlockPos RIGHT = ROOT.east(2);
    private static TileDrive retired;

    private static void bridge(WorldServer world) {
        IBlocks blocks = AEApi.instance().definitions().blocks();
        world.setBlockState(ROOT.east(), blocks.multiPart().maybeBlock().get().getDefaultState());
        IPartHost host = (IPartHost)world.getTileEntity(ROOT.east());
        ItemStack cable = AEApi.instance().definitions().parts().cableGlass().stack(AEColor.TRANSPARENT, 1);
        check(host.addPart(cable, AEPartLocation.INTERNAL, null, null) != null, "bridge");
    }

    private static void drive(WorldServer world, BlockPos pos, boolean filled) {
        world.setBlockState(pos, AEApi.instance().definitions().blocks().drive().maybeBlock().get().getDefaultState());
        TileDrive drive = (TileDrive)world.getTileEntity(pos);
        if (filled) {
            ItemStack stack = AEApi.instance().definitions().items().cell1k().maybeStack(1).get();
            if (pos.equals(ROOT)) stack.setStackDisplayName("Alpha");
            check(drive.getInternalInventory().insertItem(0, stack, false).isEmpty(), "cell");
        }
    }

    private static void inspectSide(WorldServer world, BlockPos pos, int expected) throws Exception {
        target = world.getTileEntity(pos);
        long count = read("cells", ""), capacity = read("cell_capacity", "");
        System.out.println("TRIAL topology tick=" + tick + " x=" + pos.getX() + " cells=" + count + " bytes=" + capacity);
        check(count == expected && capacity == 1024 * expected, "cell aggregate " + tick);
    }

    private static void filters() throws Exception {
        appeng.api.definitions.IItems items = AEApi.instance().definitions().items();
        String present = items.cell1k().maybeStack(1).get().getItem().getRegistryName().toString();
        String absent = items.fluidCell4k().maybeStack(1).get().getItem().getRegistryName().toString();
        String view = items.viewCell().maybeStack(1).get().getItem().getRegistryName().toString();
        for (String metric : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"}) {
            for (String invalid : new String[]{"minecraft:diamond", view, "minecraft:air", "test:absent", "bad!"}) {
                long value = read(metric, invalid);
                System.out.println("TRIAL " + metric + " " + invalid + "=" + value);
                check(value == -1, "invalid cell " + invalid);
            }
            long expected = metric.equals("cells") ? 2 : metric.equals("cell_capacity") ? 2048 : 0;
            check(read(metric, present) == expected && read(metric, "") == expected, "installed " + metric);
            check(read(metric, absent) == (metric.equals("cell_percent") ? -1 : 0), "absent " + metric);
        }
        String named = present + "{display:{Name:Alpha}}";
        check(read("cells", named) == 1 && read("cell_capacity", named) == 1024, "named cell");
        check(read("cells", present + "{display:{Name:Beta}}") == 0, "different cell");
        for (String metric : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"})
            check(read(metric, present + "{bad") == -1, "malformed NBT " + metric);
        System.out.println("TRIAL named cell Alpha=1 bytes=1024 Beta=0 malformed=-1");
        System.out.println("TRIAL valid installed=" + present + " absent=" + absent + " wildcard=all");
    }

    private static void topology(MinecraftServer server, WorldServer world) throws Exception {
        switch (tick) {
            case 1:
                world.getChunk(ROOT);
                for (BlockPos pos : new BlockPos[]{ROOT, RIGHT}) {
                    world.setBlockState(pos.south(), AEApi.instance().definitions().blocks()
                            .energyCellCreative().maybeBlock().get().getDefaultState());
                    drive(world, pos, true);
                }
                bridge(world);
                break;
            case 150:
                inspectSide(world, ROOT, 2);
                filters();
                inspectSide(world, RIGHT, 2);
                world.setBlockToAir(ROOT.east());
                break;
            case 250:
                inspectSide(world, ROOT, 1);
                inspectSide(world, RIGHT, 1);
                bridge(world);
                break;
            case 350:
                inspectSide(world, ROOT, 2);
                inspectSide(world, RIGHT, 2);
                retired = (TileDrive)target;
                world.setBlockToAir(RIGHT);
                break;
            case 450:
                inspectSide(world, ROOT, 1);
                drive(world, RIGHT, false);
                break;
            case 550:
                inspectSide(world, RIGHT, 1);
                check(target != retired, "replaced");
                target = retired;
                check(read("cells", "") == -1, "retired drive");
                System.out.println("TRIAL retired=-1");
                check(((TileDrive)world.getTileEntity(RIGHT)).getInternalInventory().insertItem(0,
                        AEApi.instance().definitions().items().cell1k().maybeStack(1).get(), false).isEmpty(), "new cell");
                break;
            case 650:
                inspectSide(world, ROOT, 2);
                inspectSide(world, RIGHT, 2);
                System.out.println("TRIAL PASS");
                server.initiateShutdown();
        }
    }

    private static final class Dock extends FluidTank implements ICapabilityProvider {
        Dock() { super(4000); }
        @Override public boolean hasCapability(Capability<?> capability, net.minecraft.util.EnumFacing side) {
            return capability == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY;
        }
        @Override public <T> T getCapability(Capability<T> capability, net.minecraft.util.EnumFacing side) {
            return hasCapability(capability, side) ? net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(this) : null;
        }
    }

    private static final Dock source = new Dock(), sink = new Dock();

    @SubscribeEvent public static void attach(net.minecraftforge.event.AttachCapabilitiesEvent<TileEntity> event) {
        if (!Boolean.getBoolean("fluids") || !(event.getObject() instanceof net.minecraft.tileentity.TileEntityNote)) return;
        event.addCapability(new net.minecraft.util.ResourceLocation("traffictrial:tank"), new ICapabilityProvider() {
            @Override public boolean hasCapability(Capability<?> cap, net.minecraft.util.EnumFacing side) {
                return source.hasCapability(cap, side);
            }
            @Override public <T> T getCapability(Capability<T> cap, net.minecraft.util.EnumFacing side) {
                Dock tank = event.getObject().getPos().equals(ROOT.west(2)) ? source : sink;
                return tank.getCapability(cap, side);
            }
        });
    }

    private static FluidStack water(int amount) { return new FluidStack(FluidRegistry.WATER, amount); }

    private static void auditFluids(int stored, int delivered, int received) throws Exception {
        long stock = read("fluid_stock", "water");
        System.out.println("TRIAL fluid tick=" + tick + " source=" + source.getFluidAmount() + " sink=" + sink.getFluidAmount()
                + " stored=" + stock + " importedMillibucketTicks=" + imports + " exportedMillibucketTicks=" + exports);
        check(stock == stored && sink.getFluidAmount() == 4000 && source.getFluidAmount() == 0, "fluid conservation");
        check(imports == 20L * received && exports == 20L * delivered, "fluid windows");
    }

    private static void fluidTrial(MinecraftServer server, WorldServer world) throws Exception {
        if (tick == 1) {
            world.getChunk(ROOT);
            world.setBlockState(ROOT.west(2), Blocks.NOTEBLOCK.getDefaultState());
            world.setBlockState(ROOT.east(2), Blocks.NOTEBLOCK.getDefaultState());
            sink.fill(water(4000), true);
            installFluids(world);
        }
        if (tick < 150) return;
        long in = read("imported_fluid", ""), out = read("exported_fluid", "");
        check(in >= 0 && out >= 0 && read("imported_items", "") == 0 && read("exported_items", "") == 0, "flow isolation");
        imports += in;
        exports += out;
        if (tick == 150) {
            source.fill(water(250), true);
        } else if (tick == 350) {
            auditFluids(250, 0, 250);
            sink.drain(125, true);
        } else if (tick == 550) {
            auditFluids(125, 125, 250);
            sink.drain(125, true);
        } else if (tick == 750) {
            auditFluids(0, 250, 250);
            source.fill(sink.drain(125, true), true);
        } else if (tick == 950) {
            auditFluids(0, 375, 375);
            System.out.println("TRIAL PASS");
            server.initiateShutdown();
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (!Boolean.getBoolean("trial") || event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        check(server.isDedicatedServer() && !server.isServerInOnlineMode()
                && new java.io.File("fresh-trial").exists(), "disposable only");
        WorldServer world = server.getWorld(0);
        if (Boolean.getBoolean("fluids")) {
            tick++;
            fluidTrial(server, world);
            return;
        }
        if (Boolean.getBoolean("topology")) {
            tick++;
            topology(server, world);
            return;
        }
        if (++tick == 1) {
            world.getChunk(ROOT);
            input = chest(world, ROOT.west(2));
            output = chest(world, ROOT.east(2));
            for (int i = 0; i < output.getSizeInventory(); i++)
                output.setInventorySlotContents(i, new ItemStack(Blocks.STONE, 64));
            build(world);
        }
        if (tick < 150) return;
        if (tick == 150) original = target;
        if (tick > 900 && tick < 920) return;
        if (!world.isBlockLoaded(ROOT, false)) {
            System.out.println("TRIAL chunk unloaded tick=" + tick + " stale=" + read("exporters", ""));
            check(read("exporters", "") == -1, "unloaded probe");
            world.getChunk(ROOT);
        }
        if (target != world.getTileEntity(ROOT.north())) {
            System.out.println("TRIAL detached endpoint tick=" + tick + " stale=" + read("exporters", ""));
            check(read("exporters", "") == -1, "stale probe");
            target = world.getTileEntity(ROOT.north());
            input = (TileEntityChest)world.getTileEntity(ROOT.west(2));
            output = (TileEntityChest)world.getTileEntity(ROOT.east(2));
        }
        if (tick > 1050) {
            if (tick == 1051 || tick == 1080 || tick == 1120 || tick == 1190) {
                long buses = read("exporters", "");
                long flow = read("exported_items", "");
                System.out.println("TRIAL host tick=" + tick + " tile=" + world.getTileEntity(ROOT.east())
                        + " exporters=" + buses + " devices=" + read("devices", "") + " flow=" + flow);
                appeng.api.networking.IGridNode endpoint = ((TileDrive)target).getGridNode(AEPartLocation.INTERNAL);
                for (appeng.api.networking.IGridNode n : endpoint.getGrid().getNodes()) {
                    if (!(n.getMachine() instanceof appeng.parts.AEBasePart)) continue;
                    appeng.parts.AEBasePart b = (appeng.parts.AEBasePart)n.getMachine();
                    TileEntity host = b.getTile();
                    System.out.println("TRIAL node=" + b.getClass().getSimpleName() + " active=" + n.isActive()
                            + " invalid=" + (host == null || host.isInvalid())
                            + " current=" + (host != null && world.getTileEntity(host.getPos()) == host));
                }
                check(world.getTileEntity(ROOT.east()) == null, "host still present");
                if (original != target) check(probes.get("exporters").read(original, "") == -1, "revived stale grid");
                if (tick >= 1120) check(buses == 0 && flow == 0, "stale exporter");
                if (tick == 1190) {
                    check(buses == 0 && flow == 0 && read("importers", "") == 1, "host removal");
                    IPartHost cable = (IPartHost)world.getTileEntity(ROOT.west());
                    cable.removePart(AEPartLocation.WEST, false);
                    check(cable.getPart(AEPartLocation.WEST) == null, "importer still installed");
                }
            }
            if (tick == 1330) {
                System.out.println("TRIAL importers after native removal=" + read("importers", ""));
                check(read("importers", "") == 0 && read("exporters", "") == 0, "stale bus");
                verify(70, 13, 13);
                System.out.println("TRIAL PASS");
                server.initiateShutdown();
            }
            return;
        }
        long in = read("imported_items", ""), out = read("exported_items", "");
        if (tick > 800 && tick < 1050 && target != original && in < 0 && out < 0) return;
        check(in >= 0 && out >= 0, "network offline");
        imports += in;
        exports += out;
        if (tick == 150) {
            inspect(world);
            check(output.getCapability(net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,
                    net.minecraft.util.EnumFacing.WEST).insertItem(0, diamonds(9), true).getCount() == 9, "full simulation");
            input.setInventorySlotContents(0, diamonds(9));
        } else if (tick == 400) {
            verify(0, 0, 9);
            output.setInventorySlotContents(0, diamonds(61));
            check(output.getCapability(net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,
                    net.minecraft.util.EnumFacing.WEST).insertItem(0, diamonds(9), true).getCount() == 6, "partial simulation");
        } else if (tick == 600) {
            verify(64, 3, 9);
            output.setInventorySlotContents(1, ItemStack.EMPTY);
        } else if (tick == 800) {
            verify(70, 9, 9);
            input.setInventorySlotContents(0, output.decrStackSize(0, 4));
        } else if (tick == 900) {
            verify(70, 13, 13);
            world.getChunkProvider().queueUnload(world.getChunk(ROOT));
        } else if (tick == 1050) {
            verify(70, 13, 13);
            check(read("exporters", "") == 1, "exporter absent");
            check(target != original, "chunk did not unload");
            System.out.println("TRIAL before removal fresh endpoint, detached reading=" + probes.get("exporters").read(original, ""));
            check(probes.get("exporters").read(original, "") == -1, "detached endpoint still active");
            check(world.setBlockToAir(ROOT.east()), "host removal failed");
        }
    }
}
