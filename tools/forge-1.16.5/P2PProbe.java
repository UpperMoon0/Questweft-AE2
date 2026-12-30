package dev.nstut.questweft.ae2;

import appeng.api.definitions.IParts;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.parts.IPartHost;
import appeng.api.util.AEColor;
import appeng.api.util.AEPartLocation;
import appeng.core.Api;
import appeng.me.cache.P2PCache;
import appeng.parts.p2p.MEP2PTunnelPart;
import appeng.parts.p2p.P2PTunnelPart;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Disposable server fixture only. No synthetic grids or substituted probes. */
@Mod.EventBusSubscriber(modid = "questweft_ae2", value = Dist.DEDICATED_SERVER)
public final class P2PProbe {
    private static int ticks;
    private static MEP2PTunnelPart input, output;
    private static TileEntity carrier, payload;
    private static Metrics.Probe links, channels;

    private static Metrics.Probe probe(String name) throws Exception {
        ServerQuestFile file = ServerQuestFile.INSTANCE;
        Quest quest = new Quest(new Chapter(file, file.defaultChapterGroup));
        Task task = TaskType.createTask(quest, LegacyMetrics.ID + ":" + name);
        Field field = task.getClass().getDeclaredField("probe");
        field.setAccessible(true);
        return (Metrics.Probe)field.get(task);
    }

    private static TileEntity place(ServerWorld world, BlockPos pos, String block) {
        world.setBlockAndUpdate(pos, Registry.BLOCK.get(new ResourceLocation("appliedenergistics2", block)).defaultBlockState());
        return world.getBlockEntity(pos);
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static int oldCount(IGrid grid) {
        int total = 0;
        for (IGridNode node : grid.getNodes()) {
            if (!node.isActive() || !(node.getMachine() instanceof P2PTunnelPart)) continue;
            P2PTunnelPart<?> part = (P2PTunnelPart<?>)node.getMachine();
            P2PTunnelPart<?> source = part.getInput();
            if (part.isOutput() && source != null && source.getGridNode() != null && source.getGridNode().isActive())
                total++;
        }
        return total;
    }

    @SubscribeEvent public static void tick(TickEvent.WorldTickEvent event) throws Exception {
        if (Boolean.getBoolean("questweft.wireless")) return;
        if (!(event.world instanceof ServerWorld) || event.phase != TickEvent.Phase.END
                || event.world.dimension() != World.OVERWORLD) return;
        ServerWorld world = (ServerWorld)event.world;
        ticks++;
        if (ticks == 1) {
            links = probe("p2p");
            channels = probe("p2p_channels");
            BlockPos center = world.getSharedSpawnPos().above(16);
            carrier = place(world, center.west(), "creative_energy_cell");
            place(world, center.above(), "creative_energy_cell");
            payload = place(world, center.below(), "drive");
            IPartHost host = (IPartHost)place(world, center, "cable_bus");
            IParts parts = Api.instance().definitions().parts();
            host.addPart(parts.cableGlass().stack(AEColor.TRANSPARENT, 1), AEPartLocation.INTERNAL, null, Hand.MAIN_HAND);
            host.addPart(parts.p2PTunnelME().stack(1), AEPartLocation.UP, null, Hand.MAIN_HAND);
            host.addPart(parts.p2PTunnelME().stack(1), AEPartLocation.DOWN, null, Hand.MAIN_HAND);
            input = (MEP2PTunnelPart)host.getPart(AEPartLocation.UP);
            output = (MEP2PTunnelPart)host.getPart(AEPartLocation.DOWN);
            check(input != null && output != null, "ME tunnel placement");
        }
        if (ticks == 80) {
            check(links.read(carrier, "") == 0, "Unpaired tunnel");
            Method mode = P2PTunnelPart.class.getDeclaredMethod("setOutput", boolean.class);
            mode.setAccessible(true);
            mode.invoke(output, true);
            P2PCache cache = input.getGridNode().getGrid().getCache(P2PCache.class);
            cache.updateFreq(input, (short)123);
            cache.updateFreq(output, (short)123);
        }
        if (ticks == 200 || ticks == 300 || ticks == 400) {
            IGrid inner = output.getGridNode().getGrid();
            IGrid outer = output.getExternalFacingNode().getGrid();
            boolean paired = ticks != 300;
            check(inner != outer && output.getGridNode().isActive(), "Distinct carrier and payload grids");
            long a = links.read(carrier, ""), b = links.read(payload, "");
            long ac = channels.read(carrier, ""), bc = channels.read(payload, "");
            System.out.println("P2P_CHECK tick=" + ticks + " prior=" + oldCount(inner) + "/" + oldCount(outer)
                    + " outputs=" + a + "/" + b + " channels=" + ac + "/" + bc);
            check(a == (paired ? 1 : 0) && b == 0 && bc == 0, "Wrong owner");
            if (paired) {
                check(oldCount(inner) == 1 && oldCount(outer) == 1, "Baseline did not reproduce");
                check(ac > 0, "Expected payload channel usage");
            } else check(ac == 0, "Detached channel count");
            if (ticks == 400) System.out.println("P2P_CHECK PASS");
            else inner.<P2PCache>getCache(P2PCache.class).updateFreq(output, (short)(paired ? 456 : 123));
        }
    }
}
