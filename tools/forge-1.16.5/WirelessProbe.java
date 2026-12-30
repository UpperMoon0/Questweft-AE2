package dev.nstut.questweft.ae2;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Disposable loopback server only. Requires an actual logged-in Forge client. */
@Mod.EventBusSubscriber(modid = "questweft_ae2", value = Dist.DEDICATED_SERVER)
public final class WirelessProbe {
    private static final int OPEN = 230;
    private static int tick;
    private static Metrics.Probe users;
    private static TileEntity active, other;

    private static TileEntity place(ServerWorld world, BlockPos pos, String path) {
        world.setBlockAndUpdate(pos, Registry.BLOCK.get(new ResourceLocation("appliedenergistics2", path)).defaultBlockState());
        return world.getBlockEntity(pos);
    }

    private static void expect(ServerPlayerEntity player, int expected) {
        long main = users.read(active, ""), rival = users.read(other, "");
        System.out.println("WIRELESS ae2 tick=" + tick + " player=" + player.getUUID()
                + " menu=" + player.containerMenu.getClass().getSimpleName() + " active=" + main + " other=" + rival);
        if (main != expected || rival != 0) throw new AssertionError("ae2 wireless count");
    }

    @SubscribeEvent public static void run(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("questweft.wireless")) return;
        net.minecraft.server.MinecraftServer server = net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer();
        if (!server.isDedicatedServer() || server.usesAuthentication()) throw new AssertionError("Offline only");
        ServerPlayerEntity player = server.getPlayerList().getPlayerByName("WeftA");
        if (player == null) return;
        ServerWorld world = player.getLevel();
        if (++tick == 1) {
            ServerQuestFile file = ServerQuestFile.INSTANCE;
            Quest quest = new Quest(new Chapter(file, file.defaultChapterGroup));
            Task task = TaskType.createTask(quest, "questweft_ae2:wireless_users");
            java.lang.reflect.Field field = task.getClass().getDeclaredField("probe");
            field.setAccessible(true);
            users = (Metrics.Probe)field.get(task);
            BlockPos pos = player.blockPosition().east(3).above();
            active = place(world, pos, "security_station");
            ((appeng.tile.misc.SecurityStationTileEntity)active).getProxy().setOwner(player);
            ((appeng.tile.grid.AENetworkTileEntity)place(world, pos.east(), "creative_energy_cell")).getProxy().setOwner(player);
            appeng.tile.networking.WirelessTileEntity point = (appeng.tile.networking.WirelessTileEntity)
                    place(world, pos.east(2), "wireless_access_point");
            point.setOrientation(Direction.EAST, Direction.UP);
            point.getProxy().setOwner(player);
            other = place(world, pos.east(6), "creative_energy_cell");
            ((appeng.tile.networking.WirelessTileEntity)place(world, pos.east(7), "wireless_access_point"))
                    .setOrientation(Direction.EAST, Direction.UP);
        }
        if (tick == OPEN - 10) expect(player, 0);
        if (tick == OPEN) {
            ItemStack stack = new ItemStack(Registry.ITEM.get(new ResourceLocation("appliedenergistics2", "wireless_terminal")));
            appeng.items.tools.powered.WirelessTerminalItem terminal = (appeng.items.tools.powered.WirelessTerminalItem)stack.getItem();
            terminal.injectAEPower(stack, 100000, appeng.api.config.Actionable.MODULATE);
            long key = ((appeng.tile.misc.SecurityStationTileEntity)active).getSecurityKey();
            terminal.setEncryptionKey(stack, Long.toString(key), "");
            player.setItemInHand(Hand.MAIN_HAND, stack);
            player.inventoryMenu.broadcastChanges();
            stack.getItem().use(world, player, Hand.MAIN_HAND);
            System.out.println("WIRELESS ae2 opened=" + player.containerMenu.getClass().getName());
        }
        if (tick == OPEN + 10 || tick == OPEN + 30) expect(player, 1);
        if (tick == OPEN + 40) player.closeContainer();
        if (tick == OPEN + 50) {
            expect(player, 0);
            System.out.println("WIRELESS ae2 PASS");
        }
    }
}
