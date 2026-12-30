package dev.nstut.questweft;

import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.items.tools.powered.WirelessTerminalItem;
import com.refinedmods.refinedstorage.common.grid.WirelessGridItem;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import java.net.InetAddress;
import java.nio.file.*;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import com.refinedmods.refinedstorage.common.support.direction.DefaultDirectionType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("questweft")
@PrefixGameTestTemplate(false)
public final class WirelessSession {
    private static final Path ROOT = Path.of(System.getProperty("questweft.radio"));
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;
    private ServerLevel level;
    private ServerPlayer player;
    private TeamData owner, other;
    private MeasurementTask ae, rs;
    private BlockPos access, controller;
    private int time;
    private long opened;

    @GameTest(template = "empty", timeoutTicks = 25000)
    public static void radio(GameTestHelper test) throws Exception {
        var run = new WirelessSession();
        run.level = test.getLevel();
        var server = run.level.getServer();
        if (!(server instanceof GameTestServer)) throw new IllegalStateException();
        server.getPlayerList().setViewDistance(3);
        server.getPlayerList().setSimulationDistance(3);
        server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), 25686);
        System.out.println("RADIO_READY");
        test.onEachTick(() -> {
            java.util.concurrent.locks.LockSupport.parkNanos(45000000L);
            try { run.step(test); }
            catch (Exception e) { throw new IllegalStateException(e); }
        });
    }

    private void block(BlockPos pos, String id) {
        level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow().defaultBlockState());
    }

    private MeasurementTask task(Quest quest, String key, long id) {
        var task = (MeasurementTask)TaskTypes.TYPES.get(ResourceLocation.parse(key + ":wireless_users")).createTask(id, quest);
        var tag = new CompoundTag();
        tag.putLong("threshold", 10);
        tag.putString("scope", "LINKED");
        task.readData(tag, level.registryAccess());
        task.onCreated();
        return task;
    }

    private void prepare(GameTestHelper test) {
        var file = ServerQuestFile.INSTANCE;
        player = level.getServer().getPlayerList().getPlayerByName("WeftA");
        test.assertTrue(player.getUUID().equals(UUID.nameUUIDFromBytes("OfflinePlayer:WeftA"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8))), "Unexpected login");
        owner = file.getTeamData(player).orElseThrow();
        other = file.getOrCreateTeamData(new UUID(0, 251));
        var chapter = new Chapter(87301, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(87302, chapter);
        quest.onCreated();
        ae = task(quest, "questweft_ae2", 87303);
        rs = task(quest, "questweft_refined_storage", 87304);
        var stand = test.absolutePos(new BlockPos(3, 6, 3));
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            level.setBlockAndUpdate(stand.offset(x, -1, z), Blocks.STONE.defaultBlockState());
        player.teleportTo(stand.getX() + .5, stand.getY(), stand.getZ() + .5);
        access = stand.west(2);
        controller = stand.east(2);
        block(access, "ae2:wireless_access_point");
        var ap = (WirelessAccessPointBlockEntity)level.getBlockEntity(access);
        var battery = access.relative(ap.getGridConnectableSides(ap.getOrientation()).iterator().next());
        block(battery, "ae2:creative_energy_cell");
        block(controller, "refinedstorage:creative_controller");
        var transmitter = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:wireless_transmitter")).orElseThrow();
        level.setBlockAndUpdate(controller.above(), transmitter.defaultBlockState()
                .setValue(DefaultDirectionType.FACE_CLICKED.getProperty(), Direction.DOWN));
        var bindings = Bindings.of(level.getServer());
        test.assertTrue(bindings.add(owner.getTeamId(), level.getBlockEntity(battery))
                && bindings.add(owner.getTeamId(), level.getBlockEntity(controller)), "Owner link");
        block(battery.south(4), "ae2:creative_energy_cell");
        block(controller.south(4), "refinedstorage:creative_controller");
        test.assertTrue(bindings.add(other.getTeamId(), level.getBlockEntity(battery.south(4)))
                && bindings.add(other.getTeamId(), level.getBlockEntity(controller.south(4))), "Other link");
    }

    private void hold(boolean me) {
        var terminal = new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(
                me ? "ae2:wireless_terminal" : "refinedstorage:creative_wireless_grid")).orElseThrow());
        player.setItemInHand(HAND, terminal);
        if (me) {
            var item = (WirelessTerminalItem)terminal.getItem();
            item.injectAEPower(terminal, item.getAEMaxPower(terminal), appeng.api.config.Actionable.MODULATE);
            WirelessTerminalItem.LINKABLE_HANDLER.link(terminal, GlobalPos.of(level.dimension(), access));
        } else {
            var item = (WirelessGridItem)terminal.getItem();
            item.useOn(new UseOnContext(player, HAND, new BlockHitResult(Vec3.atCenterOf(controller),
                    Direction.UP, controller, false)));
            if (!item.isBound(terminal)) throw new AssertionError("RS terminal not bound");
        }
        player.inventoryMenu.broadcastChanges();
    }

    private void sample(GameTestHelper test, int expectedAE, int expectedRS) {
        if (player.containerMenu instanceof com.refinedmods.refinedstorage.common.grid.WirelessGridContainerMenu) {
            var menu = (dev.nstut.questweft.refined_storage.mixin.MenuAccess)player.containerMenu;
            var grid = menu.questweft$grid();
            System.out.println("RS live grid " + grid.getClass());
            var context = ((dev.nstut.questweft.refined_storage.mixin.WirelessAccess)grid).questweft$context();
            var endpoint = level.getBlockEntity(controller);
            var identity = dev.nstut.questweft.api.Metrics.identity(ResourceLocation.parse("questweft_refined_storage:online"), endpoint);
            System.out.println("RS context active=" + context.isActive() + " sameNetwork="
                    + (context.resolveNetwork(false).orElse(null) == identity) + " endpoint=" + identity
                    + " item=" + player.getItemInHand(HAND) + " pos=" + player.position());
        }
        for (var task : new MeasurementTask[]{ae, rs}) {
            task.measure(owner, level.getServer());
            task.measure(other, level.getServer());
            test.assertTrue(other.getProgress(task) == 0, "Other network credited");
        }
        long a = owner.getProgress(ae), b = owner.getProgress(rs);
        System.out.printf("Radio tick=%d menu=%s AE=%d RS=%d other=0%n", time, player.containerMenu.getClass().getName(), a, b);
        test.assertTrue(a == expectedAE && b == expectedRS, "Wrong session count");
    }

    private void step(GameTestHelper test) {
        if (!Files.exists(ROOT.resolve("ready"))) return;
        // GameTest ticks can run faster than the display. Keep the live menu open
        // until the client acknowledges rendering it, with an independent timeout.
        if ((time == 199 || time == 379) && System.nanoTime() - opened < 30_000_000_000L
                && !Files.exists(ROOT.resolve(time == 199 ? "ae" : "rs"))) return;
        switch (++time) {
            case 1 -> prepare(test);
            case 120 -> hold(true);
            case 300 -> hold(false);
            case 140, 320 -> {
                sample(test, 0, 0);
                opened = System.nanoTime();
                player.getItemInHand(HAND).use(level, player, HAND);
            }
            case 200, 380 -> {
                boolean me = time == 200;
                sample(test, me ? 1 : 0, me ? 0 : 1);
                test.assertTrue(Files.exists(ROOT.resolve(me ? "ae" : "rs")), "Missing client screen");
                player.closeContainer();
            }
            case 240 -> sample(test, 0, 0);
            case 420 -> {
                sample(test, 0, 0);
                System.out.println("RADIO_PASS");
                test.succeed();
            }
        }
    }
}
