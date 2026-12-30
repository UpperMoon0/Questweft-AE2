package dev.nstut.questweft.acceptance;

import appeng.api.AEApi;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.parts.IPartHost;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.AEColor;
import appeng.api.util.AEPartLocation;
import com.feed_the_beast.ftbquests.quest.*;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import com.mojang.authlib.GameProfile;
import com.raoulvdberge.refinedstorage.RSBlocks;
import com.raoulvdberge.refinedstorage.api.network.INetwork;
import com.raoulvdberge.refinedstorage.apiimpl.network.node.NetworkNodeExternalStorage;
import com.raoulvdberge.refinedstorage.tile.TileNode;
import dev.nstut.questweft.api.Metrics;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod(modid="proxytrial", version="0.0.1", serverSideOnly=true,
        dependencies="required-after:questweft_ae2;required-after:questweft_refined_storage")
@Mod.EventBusSubscriber(modid="proxytrial")
public final class SharedChest {
    private static final BlockPos BOX = new BlockPos(7,95,7);
    private static TileEntity ae, rs;
    private static FakePlayer builder;
    private static int tick;
    private static boolean success = true;

    private static void check(boolean pass, String reason) {
        if (!pass) throw new AssertionError(reason);
    }

    private static TileEntity place(WorldServer world, BlockPos pos, Block block, int meta) {
        world.setBlockState(pos, block.getStateFromMeta(meta));
        block.onBlockPlacedBy(world, pos, world.getBlockState(pos), builder, new ItemStack(block, 1, meta));
        return world.getTileEntity(pos);
    }

    private static void storage(WorldServer world, EnumFacing side) {
        TileNode<?> tile = (TileNode<?>)place(world, BOX.offset(side), RSBlocks.EXTERNAL_STORAGE, 0);
        NetworkNodeExternalStorage node = (NetworkNodeExternalStorage)tile.getNode();
        node.setDirection(side.getOpposite());
        node.markDirty();
    }

    private static void bus(WorldServer world, EnumFacing side) {
        appeng.api.IAppEngApi api = AEApi.instance();
        BlockPos pos = BOX.offset(side);
        world.setBlockState(pos, api.definitions().blocks().multiPart().maybeBlock().get().getDefaultState());
        IPartHost host = (IPartHost)world.getTileEntity(pos);
        ItemStack cable = api.definitions().parts().cableGlass().stack(AEColor.TRANSPARENT, 1);
        check(host.addPart(cable, AEPartLocation.INTERNAL, null, null) != null, "cable");
        check(host.addPart(api.definitions().parts().storageBus().maybeStack(1).get(),
                AEPartLocation.fromFacing(side.getOpposite()), null, null) != null, "storage bus");
    }

    private static long probe(TileEntity tile, String key, String filter) throws Exception {
        String prefix = tile == ae ? "questweft_ae2:" : "questweft_refined_storage:";
        Object task = TaskType.createTask(new Quest(new Chapter(ServerQuestFile.INSTANCE)), prefix + key);
        java.lang.reflect.Field field = task.getClass().getDeclaredField("probe");
        field.setAccessible(true);
        return ((Metrics.Probe)field.get(task)).read(tile, filter);
    }

    private static void sample(WorldServer world, int expected, boolean aeConnected, boolean rsConnected) throws Exception {
        ItemStack query = new ItemStack(Items.DIAMOND);
        IGrid grid = ((IGridHost)ae).getGridNode(AEPartLocation.INTERNAL).getGrid();
        IItemStorageChannel channel = AEApi.instance().storage().getStorageChannel(IItemStorageChannel.class);
        IAEItemStack onGrid = grid.<IStorageGrid>getCache(IStorageGrid.class)
                .getInventory(channel).getStorageList().findPrecise(channel.createStack(query));
        ItemStack onNetwork = ((INetwork)rs).getItemStorageCache().getList().get(query);
        int actual = ((TileEntityChest)world.getTileEntity(BOX)).getStackInSlot(0).getCount();
        long me = probe(ae, "item_stock", "minecraft:diamond"), refined = probe(rs, "item_stock", "minecraft:diamond");
        long meTargets = probe(ae, "external_targets", ""), rsTargets = probe(rs, "external_targets", "");
        check(probe(ae, "wireless_clients", "") == 0 && probe(rs, "wireless_clients", "") == 0, "idle sessions");
        System.out.println("PROXIES tick=" + tick + " chest=" + actual + " meNative=" + (onGrid == null ? 0 : onGrid.getStackSize())
                + " rsNative=" + (onNetwork == null ? 0 : onNetwork.getCount()) + " me=" + me + " rs=" + refined
                + " meTargets=" + meTargets + " rsTargets=" + rsTargets);
        success &= meTargets == (aeConnected ? 1 : 0) && rsTargets == (rsConnected ? 1 : 0);
        success &= actual == expected && me == (aeConnected ? expected : 0) && refined == (rsConnected ? expected : 0);
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || !new java.io.File("fresh-proxies").exists()) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (!server.isDedicatedServer() || server.isServerInOnlineMode()) return;
        WorldServer world = server.getWorld(0);
        switch (++tick) {
            case 1:
                world.getChunk(BOX);
                builder = new FakePlayer(world, new GameProfile(UUID.nameUUIDFromBytes(
                        "OfflinePlayer:WeftProxy".getBytes(StandardCharsets.UTF_8)), "WeftProxy"));
                world.setBlockState(BOX, Blocks.CHEST.getDefaultState());
                ((TileEntityChest)world.getTileEntity(BOX)).setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 13));
                BlockPos corner = BOX.north().west();
                world.setBlockState(corner, AEApi.instance().definitions().blocks().drive().maybeBlock().get().getDefaultState());
                world.setBlockState(corner.up(), AEApi.instance().definitions().blocks().energyCellCreative().maybeBlock().get().getDefaultState());
                ae = world.getTileEntity(corner);
                rs = place(world, BOX.south().east(), RSBlocks.CONTROLLER, 1);
                bus(world, EnumFacing.WEST);
                storage(world, EnumFacing.EAST);
                break;
            case 140:
                sample(world,13,true,true);
                bus(world, EnumFacing.NORTH);
                storage(world, EnumFacing.SOUTH);
                break;
            case 250:
                sample(world,13,true,true);
                ((TileEntityChest)world.getTileEntity(BOX)).decrStackSize(0, 6);
                break;
            case 360:
                sample(world,7,true,true);
                world.setBlockToAir(BOX.north());
                world.setBlockToAir(BOX.south());
                break;
            case 470:
                sample(world,7,true,true);
                world.setBlockToAir(BOX.west());
                break;
            case 580:
                sample(world,7,false,true);
                world.setBlockToAir(BOX.east());
                break;
            case 690:
                sample(world,7,false,false);
                check(success, "shared stock");
                System.out.println("PROXIES PASS");
                server.initiateShutdown();
        }
    }
}
