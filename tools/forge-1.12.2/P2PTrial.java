package dev.nstut.questweft.acceptance;

import appeng.api.AEApi;
import appeng.api.definitions.IBlocks;
import appeng.api.networking.*;
import appeng.api.parts.IPartHost;
import appeng.api.util.AEColor;
import appeng.api.util.AEPartLocation;
import appeng.me.cache.P2PCache;
import appeng.parts.p2p.PartP2PTunnelME;
import com.feed_the_beast.ftbquests.quest.*;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Two powered grids see the same physical ME output through different nodes. */
@Mod(modid="p2ptrial", version="0.0.1", serverSideOnly=true, dependencies="required-after:questweft_ae2")
@Mod.EventBusSubscriber(modid="p2ptrial")
public final class P2PTrial {
    private static int tick;
    private static PartP2PTunnelME input, output;
    private static final BlockPos ROOT = new BlockPos(8, 100, 8);
    private static Metrics.Probe probe;

    static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    static PartP2PTunnelME mount(WorldServer world, boolean out) {
        IBlocks blocks = AEApi.instance().definitions().blocks();
        BlockPos pos = out ? ROOT.east() : ROOT.west();
        AEPartLocation face = out ? AEPartLocation.EAST : AEPartLocation.WEST;
        world.setBlockState(out ? ROOT.east(2) : ROOT.west(2), blocks.energyCellCreative().maybeBlock().get().getDefaultState());
        world.setBlockState(pos, blocks.multiPart().maybeBlock().get().getDefaultState());
        IPartHost host = (IPartHost)world.getTileEntity(pos);
        host.addPart(AEApi.instance().definitions().parts().cableGlass().stack(AEColor.TRANSPARENT, 1),
                AEPartLocation.INTERNAL, null, null);
        host.addPart(AEApi.instance().definitions().parts().p2PTunnelME().maybeStack(1).get(), face, null, null);
        PartP2PTunnelME part = (PartP2PTunnelME)host.getPart(face);
        NBTTagCompound tag = new NBTTagCompound();
        part.writeToNBT(tag);
        tag.setBoolean("output", out);
        part.readFromNBT(tag);
        return part;
    }

    private static long read(WorldServer world, BlockPos pos) {
        return probe.read(world.getTileEntity(pos), "");
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (!Boolean.getBoolean("trial") || event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        check(server.isDedicatedServer() && !server.isServerInOnlineMode()
                && new java.io.File("fresh-trial").exists(), "disposable only");
        WorldServer world = server.getWorld(0);
        if (++tick == 1) {
            world.getChunk(ROOT);
            world.setBlockState(ROOT, AEApi.instance().definitions().blocks().energyCellCreative().maybeBlock().get().getDefaultState());
            input = mount(world, false);
            output = mount(world, true);
            Object task = TaskType.createTask(new Quest(new Chapter(ServerQuestFile.INSTANCE)), "questweft_ae2:p2p");
            java.lang.reflect.Field field = task.getClass().getDeclaredField("probe");
            field.setAccessible(true);
            probe = (Metrics.Probe)field.get(task);
        } else if (tick == 110) {
            check(read(world, ROOT) == 0, "unpaired tunnel counted");
            P2PCache cache = output.getProxy().getP2P();
            cache.updateFreq(input, (short)123);
            cache.updateFreq(output, (short)123);
        } else if (tick == 250) {
            IGridNode internal = output.getGridNode(), external = output.getExternalFacingNode();
            IGrid carrier = internal.getGrid(), payload = external.getGrid();
            long own = read(world, ROOT), outer = read(world, ROOT.east(2));
            System.out.println("TRIAL P2P linked=" + (output.getInput() == input) + " distinct=" + (carrier != payload)
                    + " internal=" + internal.isActive() + " external=" + external.isActive()
                    + " carrier=" + own + " payload=" + outer);
            check(output.getInput() == input && carrier != payload && internal != external, "pair");
            check(internal.isActive() && external.isActive() && internal.getMachine() == output
                    && external.getMachine() == output, "both aliases must be active");
            check(((IGridHost)world.getTileEntity(ROOT.east(2))).getGridNode(AEPartLocation.INTERNAL).getGrid() == payload, "payload binding");
            check(own == 1 && outer == 0, "duplicate P2P");
            ((IPartHost)world.getTileEntity(ROOT.west())).removePart(AEPartLocation.WEST, false);
        } else if (tick == 370) {
            System.out.println("TRIAL P2P disconnected=" + read(world, ROOT));
            check(read(world, ROOT) == 0, "unpaired output counted");
            System.out.println("TRIAL PASS");
            server.initiateShutdown();
        }
    }
}
