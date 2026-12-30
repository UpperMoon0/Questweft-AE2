package dev.nstut.questweft.sharedfixture;

import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.common.support.direction.DefaultDirectionType;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.ExternalStock;
import dev.nstut.questweft.api.StockIdentity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Disposable dedicated-server trial. The only stock is the barrel at CENTER. */
@Mod("sharedcheck")
public final class SharedBacking {
    private static final BlockPos CENTER = new BlockPos(1608, 110, 1608);
    private static final String AE = "questweft_ae2:", RS = "questweft_refined_storage:";
    private int tick, unloaded;
    private TeamData owner, rival;
    private Task ae, rs, targets, uptime;
    private Quest quest;

    public SharedBacking() {
        NeoForge.EVENT_BUS.addListener(this::step);
    }

    private void link(BlockEntity endpoint, TeamData team) throws Exception {
        var type = Class.forName("dev.nstut.questweft.Bindings");
        var of = type.getDeclaredMethod("of", MinecraftServer.class);
        var add = type.getDeclaredMethod("add", UUID.class, BlockEntity.class);
        of.setAccessible(true);
        add.setAccessible(true);
        if (!(boolean)add.invoke(of.invoke(null, endpoint.getLevel().getServer()), team.getTeamId(), endpoint))
            throw new AssertionError("Link failed " + endpoint);
    }

    private Task create(ServerLevel level, long id, String key, int duration) {
        var task = TaskTypes.TYPES.get(ResourceLocation.parse(key)).createTask(id, quest);
        var tag = new CompoundTag();
        tag.putString("scope", "LINKED");
        tag.putString("filter", key.endsWith("stock") ? "minecraft:diamond" : "");
        tag.putLong("threshold", duration == 0 ? 100 : 1);
        tag.putInt("duration", duration);
        task.readData(tag, level.registryAccess());
        task.onCreated();
        return task;
    }

    private void barrel(ServerLevel level) {
        level.setBlockAndUpdate(CENTER, Blocks.BARREL.defaultBlockState());
        ((BarrelBlockEntity)level.getBlockEntity(CENTER)).setItem(0, new ItemStack(Items.DIAMOND, 17));
    }

    private void prepare(ServerLevel level) throws Exception {
        level.setChunkForced(100, 100, true);
        level.getChunkAt(CENTER);
        var file = ServerQuestFile.INSTANCE;
        var chapter = new Chapter(72031, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        quest = new Quest(72032, chapter);
        quest.onCreated();
        owner = file.getOrCreateTeamData(new UUID(0, 721));
        rival = file.getOrCreateTeamData(new UUID(0, 722));
        ae = create(level, 72033, AE + "item_stock", 0);
        rs = create(level, 72034, RS + "item_stock", 0);
        targets = create(level, 72035, "questweft:external_targets", 0);
        uptime = create(level, 72036, "questweft:external_targets", 500);
        barrel(level);
        link(level.getBlockEntity(CENTER), owner);
        for (var side : Direction.values()) {
            var mount = CENTER.relative(side);
            var power = CENTER.relative(side, 2);
            if (side.getAxis() == Direction.Axis.X || side == Direction.DOWN) {
                level.setBlockAndUpdate(power, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
                var host = PartHelper.getOrPlacePartHost(level, mount, true, null);
                host.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, null);
                host.addPart(AEParts.STORAGE_BUS.asItem(), side.getOpposite(), null);
            } else {
                var blocks = BuiltInRegistries.BLOCK;
                var direction = DefaultDirectionType.FACE_CLICKED.getProperty();
                level.setBlockAndUpdate(power, blocks.get(ResourceLocation.parse("refinedstorage:creative_controller")).defaultBlockState());
                level.setBlockAndUpdate(mount, blocks.get(ResourceLocation.parse("refinedstorage:external_storage"))
                        .defaultBlockState().setValue(direction, side.getOpposite()));
            }
            link(level.getBlockEntity(power), side.getAxis() == Direction.Axis.Y ? rival : owner);
        }
    }

    private void guards(ServerLevel level) {
        var endpoint = level.getBlockEntity(CENTER.west(2));
        var left = CENTER.offset(4, 0, 4);
        var proxy = left.south(2);
        level.setBlock(left, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.CHEST_TYPE, ChestType.LEFT), 18);
        level.setBlock(left.east(), Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.CHEST_TYPE, ChestType.RIGHT), 18);
        level.setBlockAndUpdate(proxy, Blocks.DROPPER.defaultBlockState());
        var canonical = new java.util.concurrent.atomic.AtomicReference<BlockEntity>();
        StockIdentity.register(DropperBlockEntity.class, (block, view) -> canonical.get());
        class Probe {
            final Set<Object> seen = new HashSet<>();
            long read(BlockPos at, java.util.function.LongSupplier amount) {
                return Metrics.inspect(endpoint, candidate -> true, () -> {
                    var scan = new ExternalStock(endpoint, seen);
                    scan.mount(level, at, Direction.UP, false, amount);
                    return scan.stock(() -> 17);
                }).value();
            }
        }
        var probe = new Probe();
        canonical.set(level.getBlockEntity(proxy));
        for (var pos : List.of(proxy, left, CENTER.east(2), CENTER.north(2))) {
            if (probe.read(pos, () -> { throw new AssertionError("Read through an unverified chain"); }) != -3)
                throw new AssertionError("Invalid mount accepted " + pos);
        }
        if (probe.read(CENTER, () -> probe.read(CENTER, () -> 17)) != -3)
            throw new AssertionError("Recursive mount accepted");
        canonical.set(level.getBlockEntity(CENTER));
        if (probe.read(proxy, () -> 17) != 17 || probe.read(CENTER, () -> 17) != 0
                || probe.read(CENTER, () -> 16) != -3) throw new AssertionError("Canonical backing check");
        System.out.println("Shared guards passed for proxy, cycle, reentry, paired chest, network endpoints and disagreement");
    }

    private void check(ServerLevel level) {
        var networks = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var side : Direction.values()) {
            var entity = level.getBlockEntity(CENTER.relative(side, 2));
            boolean me = side.getAxis() == Direction.Axis.X || side == Direction.DOWN;
            var network = Metrics.identity(ResourceLocation.parse((me ? AE : RS) + "online"), entity);
            long quantity = me ? ((appeng.api.networking.IGrid)network).getStorageService()
                    .getCachedInventory().get(AEItemKey.of(Items.DIAMOND))
                    : ((Network)network).getComponent(StorageNetworkComponent.class).get(new ItemResource(Items.DIAMOND));
            System.out.println("Upstream " + side + " diamonds=" + quantity);
            if (quantity != 17 || !networks.add(network)) throw new AssertionError("Expected six independent mounts");
        }
        if (owner.getProgress(ae) != 17 || owner.getProgress(rs) != 17 || owner.getProgress(targets) != 1
                || owner.getProgress(uptime) < 20) throw new AssertionError("Shared quantity or streak");
    }

    private void step(ServerTickEvent.Post event) {
        var server = event.getServer();
        var level = server.overworld();
        if (++tick < 30) return;
        try {
            if (tick == 30) prepare(level);
            if (tick == 161) {
                var barrel = (BarrelBlockEntity)level.getBlockEntity(CENTER);
                if (barrel.removeItem(0, 12).getCount() != 12) throw new AssertionError("Withdrawal");
            }
            if (tick == 200) level.removeBlock(CENTER, false);
            if (tick == 241) barrel(level);
            for (var task : List.of(ae, rs, targets, uptime)) {
                var measure = task.getClass().getDeclaredMethod("measure", TeamData.class, MinecraftServer.class);
                measure.setAccessible(true);
                measure.invoke(task, owner, server);
                measure.invoke(task, rival, server);
                if (rival.getProgress(task) != 0) throw new AssertionError("Rival credited " + task);
            }
            if (tick % 20 == 0) System.out.printf("Shared tick=%d ae=%d rs=%d targets=%d uptime=%d rival=0%n",
                    tick, owner.getProgress(ae), owner.getProgress(rs), owner.getProgress(targets), owner.getProgress(uptime));
            if (tick == 160 || tick == 320) check(level);
            if (tick == 240 && (owner.getProgress(uptime) != 0 || owner.getProgress(targets) != 0
                    || owner.getProgress(ae) != 0 || owner.getProgress(rs) != 0)) throw new AssertionError("Stale backing credit");
            if (tick >= 161 && tick < 200) {
                if (owner.getProgress(ae) > 5 || owner.getProgress(rs) > 5)
                    throw new AssertionError("Stale high after shrink " + owner.getProgress(ae) + "/" + owner.getProgress(rs));
                if (((BarrelBlockEntity)level.getBlockEntity(CENTER)).getItem(0).getCount() != 5)
                    throw new AssertionError("Probe changed storage");
                if (tick == 199 && (owner.getProgress(ae) != 5 || owner.getProgress(rs) != 5))
                    throw new AssertionError("Shrink did not settle");
            }
            if (tick == 160) guards(level);
            if (tick == 320) level.setChunkForced(100, 100, false);
            if (tick > 320 && unloaded == 0 && level.getChunkSource().getChunkNow(100, 100) == null) {
                unloaded = tick;
                System.out.println("Shared chunk unloaded tick=" + tick);
            }
            if (unloaded == 0 && tick > 1100) throw new AssertionError("Chunk retained");
            if (unloaded != 0 && tick == unloaded + 40) {
                if (level.getChunkSource().getChunkNow(100, 100) != null || owner.getProgress(ae) != 0
                        || owner.getProgress(rs) != 0 || owner.getProgress(targets) != 0 || owner.getProgress(uptime) != 0)
                    throw new AssertionError("Observer reloaded or retained missing endpoints");
                level.setChunkForced(100, 100, true);
                level.getChunkAt(CENTER);
            }
            if (unloaded != 0 && tick == unloaded + 220) {
                check(level);
                if (owner.getProgress(uptime) > 180) throw new AssertionError("Streak bridged unload");
                System.out.println("SHARED_PASS");
                server.halt(false);
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            server.halt(false);
        }
    }
}
