package dev.nstut.questweft.ae2;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.GenericStack;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import com.google.common.collect.ImmutableSet;
import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.me.helpers.BaseActionSource;
import appeng.me.helpers.MachineSource;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.core.definitions.AEItems;
import appeng.api.stacks.AEItemKey;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import dev.nstut.questweft.api.EditorRules;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.TransientCraftingContainer;
import appeng.menu.AutoCraftingMenu;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@GameTestHolder("questweft_ae2")
public final class AssemblyGameTest {
    @GameTestGenerator
    public static List<TestFunction> tests() {
        return List.of(new TestFunction("assembly", "cpu_completion", "questweft_ae2:empty", 1100, 0, true, AssemblyGameTest::cpu));
    }

    // Test-only equivalent of a player linking the CPU without a connected client.
    private static boolean bind(MinecraftServer server, UUID team, BlockEntity machine) {
        return link(server, team, machine, "bind");
    }

    private static boolean link(MinecraftServer server, UUID team, BlockEntity machine, String method) {
        try {
            var bindings = Class.forName("dev.nstut.questweft.Bindings");
            var of = bindings.getDeclaredMethod("of", MinecraftServer.class);
            var bind = bindings.getDeclaredMethod(method, UUID.class, BlockEntity.class);
            of.setAccessible(true);
            bind.setAccessible(true);
            return (boolean)bind.invoke(of.invoke(null, server), team, machine);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static ItemStack pattern(GameTestHelper test, int height, net.minecraft.world.item.Item ingredient) {
        ItemStack[] matrix = new ItemStack[9];
        Arrays.fill(matrix, ItemStack.EMPTY);
        var grid = new TransientCraftingContainer(new AutoCraftingMenu(), 3, 3);
        for (int i = 0; i < height; i++) {
            matrix[3 * i] = new ItemStack(ingredient);
            grid.setItem(3 * i, matrix[3 * i]);
        }
        var level = test.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
        return PatternDetailsHelper.encodeCraftingPattern(recipe, matrix,
                recipe.assemble(grid, level.registryAccess()), false, false);
    }

    private static appeng.api.parts.IPartHost cable(GameTestHelper test, BlockPos pos) {
        var host = appeng.api.parts.PartHelper.getOrPlacePartHost(test.getLevel(), test.absolutePos(pos), true, null);
        test.assertTrue(host != null && host.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT),
                null, null) != null, "Cable placement");
        return host;
    }

    private static void verifyCellFilters(GameTestHelper test, dev.ftb.mods.ftbquests.quest.Quest quest,
            dev.ftb.mods.ftbquests.quest.TeamData team, net.minecraft.server.level.ServerPlayer player,
            net.minecraft.world.level.block.entity.BlockEntity target) {
        long next = 53300;
        for (String event : List.of("completed_job", "delivered_items", "fluid_jobs", "delivered_fluid", "completed_fluid")) {
            var key = ResourceLocation.parse("questweft_ae2:" + event);
            boolean internal = event.startsWith("internal_");
            var settings = new net.minecraft.nbt.CompoundTag();
            settings.putString("recipe", "questweft:pattern/example");
            settings.putString("input", "minecraft:stick");
            settings.putString("output", "minecraft:water");
            var task = TaskTypes.TYPES.get(key).createTask(next++, quest);
            task.readData(settings);
            var saved = new net.minecraft.nbt.CompoundTag();
            task.writeData(saved);
            test.assertTrue(EditorRules.inputSupported(key) == internal && EditorRules.recipeSupported(key) != internal
                    && saved.getString("input").equals(internal ? "minecraft:stick" : "")
                    && saved.getString("recipe").equals(internal ? "" : "questweft:pattern/example")
                    && saved.getString("output").equals("minecraft:water"), "Unsupported selector on " + event);
        }
        var file = ServerQuestFile.INSTANCE;
        for (var metric : List.of("cells", "cell_capacity", "cell_used", "cell_percent")) {
            var type = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:" + metric));
            var rule = EditorRules.forMetric(ResourceLocation.parse("questweft_ae2:" + metric));
            String base = "ae2:item_storage_cell_1k";
            test.assertTrue(rule.problem("").isEmpty() == true
                    && rule.problem(base + "{Factory:1b}").isEmpty()
                    && rule.problem(base + "{Label:'@[[['}").isEmpty()
                    && !rule.problem(base + "{Factory:1b}junk").isEmpty()
                    && !rule.problem(base + "{A:".repeat(17) + "0" + "}".repeat(17)).isEmpty()
                    && !rule.problem("minecraft:iron_ingot").isEmpty(), "Editor medium rules " + metric);
            for (String comparison : List.of("EXACT", "MAXIMUM")) {
                var task = type.createTask(next++, quest);
                var settings = new net.minecraft.nbt.CompoundTag();
                settings.putLong("threshold", 0);
                settings.putString("comparison", comparison);
                settings.putString("filter", "minecraft:iron_ingot");
                task.readData(settings);
                task.onCreated();
                file.refreshIDMap();
                var probe = probe(task);
                for (String bad : List.of("minecraft:iron_ingot", "minecraft:iron_ingot{Factory:1b}",
                        "minecraft:air", "missing:unknown", "Bad ID", "ae2:item_storage_cell_1k{")) {
                    // Repeat in the same tick to include the shared network cache.
                    for (int i = 0; i < 2; i++) {
                        var value = Metrics.inspect(() -> probe.read(target, bad));
                        test.assertTrue(value.value() == -1 && value.reason() == Metrics.Failure.FILTER,
                                metric + " accepted invalid filter " + bad + " " + value);
                    }
                }
                task.submitTask(team, player, ItemStack.EMPTY);
                test.assertTrue(!team.isCompleted(task), metric + " invalid " + comparison + " zero passed");
                task.deleteSelf();
                var valid = type.createTask(next++, quest);
                settings.putString("filter", "ae2:item_storage_cell_4k");
                valid.readData(settings);
                valid.onCreated();
                file.refreshIDMap();
                valid.submitTask(team, player, ItemStack.EMPTY);
                test.assertTrue(team.isCompleted(valid) == !metric.endsWith("percent"),
                        metric + " valid absent medium " + comparison + " zero");
                valid.deleteSelf();
            }
        }
        file.refreshIDMap();
        System.out.println("Questweft AE2 order selector normalization and bounded SNBT editor checks passed");
        System.out.println("Questweft AE2 four cell metrics invalid FILTER twice, EXACT and MAXIMUM zero rejected, valid absent counts zero");
    }

    private static Metrics.Probe probe(dev.ftb.mods.ftbquests.quest.task.Task task) {
        try {
            var field = task.getClass().getDeclaredField("probe");
            field.setAccessible(true);
            return (Metrics.Probe)field.get(task);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static void cpu(GameTestHelper test) {
        var rule = EditorRules.forMetric(ResourceLocation.parse("questweft_ae2:item_stock"));
        test.assertTrue(rule.problem("minecraft:iron_ingot").isEmpty(), "Valid item target rejected");
        test.assertTrue(rule.problem("minecraft:air").equals("questweft.editor.item"), "Invalid item target accepted");
        test.assertTrue(rule.problem("minecraft:iron_ingot@up").equals("questweft.editor.unsided"), "Side accepted");
        var center = new BlockPos(1, 2, 1);
        var level = test.getLevel();
        test.setBlock(center.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        test.setBlock(center, AEBlocks.CONTROLLER.block());
        test.setBlock(center.west(), AEBlocks.DRIVE.block());
        test.setBlock(center.above(), AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.UP));
        test.setBlock(center.north(), AEBlocks.CRAFTING_STORAGE_1K.block());
        test.setBlock(center.east(), AEBlocks.PATTERN_PROVIDER.block());
        test.setBlock(center.east(2), AEBlocks.MOLECULAR_ASSEMBLER.block());
        // One multipart cable with two real inventory faces, on the same grid as the CPU.
        var junction = center.south();
        var host = appeng.api.parts.PartHelper.getOrPlacePartHost(level, test.absolutePos(junction), true, null);
        test.assertTrue(host != null, "No part host");
        var cable = host.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, null);
        var input = host.addPart(AEParts.IMPORT_BUS.asItem(), Direction.WEST, null);
        var output = host.addPart(AEParts.EXPORT_BUS.asItem(), Direction.EAST, null);
        test.assertTrue(cable != null && input != null && output != null, "Bus placement");
        test.setBlock(junction.west(), Blocks.BARREL);
        test.setBlock(junction.east(), Blocks.BARREL);
        var origin = (net.minecraft.world.Container)level.getBlockEntity(test.absolutePos(junction.west()));
        var sink = (net.minecraft.world.Container)level.getBlockEntity(test.absolutePos(junction.east()));
        var diamond = AEItemKey.of(Items.DIAMOND);
        output.getConfig().setStack(0, new appeng.api.stacks.GenericStack(diamond, 1));
        var cpu = (CraftingBlockEntity)level.getBlockEntity(test.absolutePos(center.north()));
        var assembler = level.getBlockEntity(test.absolutePos(center.east(2)));
        var drive = (DriveBlockEntity)level.getBlockEntity(test.absolutePos(center.west()));
        var provider = (PatternProviderBlockEntity)level.getBlockEntity(test.absolutePos(center.east()));
        var installed = AEItems.ITEM_CELL_1K.stack();
        installed.getOrCreateTag().putBoolean("Factory", true);
        drive.getInternalInventory().addItems(installed);
        drive.getInternalInventory().addItems(AEItems.FLUID_CELL_1K.stack());
        provider.getLogic().getPatternInv().addItems(pattern(test, 1, Items.OAK_LOG));
        provider.getLogic().getPatternInv().addItems(pattern(test, 2, Items.OAK_PLANKS));

        var externalPos = center.east().above();
        test.setBlock(externalPos, Blocks.BARREL);
        var receiver = (net.minecraft.world.Container)level.getBlockEntity(test.absolutePos(externalPos));
        provider.getLogic().getPatternInv().addItems(PatternDetailsHelper.encodeProcessingPattern(
                new GenericStack[]{new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1)}, new GenericStack[]{new GenericStack(AEItemKey.of(Items.EMERALD), 1)}));

        var water = appeng.api.stacks.AEFluidKey.of(net.minecraft.world.level.material.Fluids.WATER);
        provider.getLogic().getPatternInv().addItems(PatternDetailsHelper.encodeProcessingPattern(
                new GenericStack[]{new GenericStack(AEItemKey.of(Items.GOLD_INGOT), 1)}, new GenericStack[]{new GenericStack(water, 1000)}));

        var file = ServerQuestFile.INSTANCE;
        var chapter = new Chapter(53202, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(53201, chapter);
        quest.onCreated();
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var other = file.getOrCreateTeamData(UUID.randomUUID());
        test.assertTrue(bind(level.getServer(), team.getTeamId(), cpu), "CPU binding failed");
        var factory = file.getOrCreateTeamData(UUID.randomUUID());
        test.assertTrue(bind(level.getServer(), factory.getTeamId(), assembler), "Assembler binding failed");
        var type = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:completed_job"));
        var task = type.createTask(53204, quest);
        var intermediate = type.createTask(53205, quest);
        var tag = new CompoundTag();
        tag.putLong("count", 10);
        tag.putString("output", "minecraft:stick");
        var manufactured = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:assembled_items")).createTask(53210, quest);
        manufactured.readData(tag);
        manufactured.onCreated();
        var correlated = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:cpu_assembly")).createTask(53217, quest);
        correlated.readData(tag);
        correlated.onCreated();
        var allCrafts = correlated.getType().createTask(53218, quest);
        var every = new CompoundTag();
        every.putLong("count", 20);
        allCrafts.readData(every);
        allCrafts.onCreated();
        task.readData(tag);
        task.onCreated();
        tag.putString("output", "minecraft:oak_planks");
        intermediate.readData(tag);
        intermediate.onCreated();
        var external = type.createTask(53206, quest);
        tag.putString("output", "minecraft:emerald");
        external.readData(tag);
        external.onCreated();
        var delivered = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:delivered_items")).createTask(53207, quest);
        delivered.readData(tag);
        delivered.onCreated();
        var fluidDelivery = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:delivered_fluid")).createTask(53208, quest);
        var fluidOrder = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:completed_fluid")).createTask(53209, quest);
        tag.putLong("count", 2000);
        tag.putString("output", "minecraft:water");
        fluidDelivery.readData(tag);
        fluidDelivery.onCreated();
        fluidOrder.readData(tag);
        fluidOrder.onCreated();
        var fluidJobs = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:fluid_jobs")).createTask(53212, quest);
        fluidJobs.readData(tag);
        fluidJobs.onCreated();
        var gateQuest = new Quest(53213, chapter);
        gateQuest.onCreated();
        var followQuest = new Quest(53214, chapter);
        followQuest.onCreated();
        followQuest.addDependency(gateQuest);
        var gate = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:delivered_items")).createTask(53215, gateQuest);
        var follow = type.createTask(53216, followQuest);
        tag.putString("output", "minecraft:emerald");
        tag.putLong("count", 1);
        gate.readData(tag);
        gate.onCreated();
        follow.readData(tag);
        follow.onCreated();
        file.refreshIDMap();
        class RejectingRequester implements ICraftingRequester {
            ICraftingLink link;
            long refused;
            long limit;
            public appeng.api.networking.IGridNode getActionableNode() { return drive.getMainNode().getGrid().getPivot(); }
            public ImmutableSet<ICraftingLink> getRequestedJobs() { return link == null ? ImmutableSet.of() : ImmutableSet.of(link); }
            public void jobStateChange(ICraftingLink changed) {}
            public long insertCraftedItems(ICraftingLink request, appeng.api.stacks.AEKey key, long amount, Actionable action) {
                long accepted = Math.min(limit, amount);
                if (action == Actionable.MODULATE) refused += amount - accepted;
                return accepted;
            }
        }
        var reject = new RejectingRequester();
        test.onEachTick(new Runnable() {
            CraftingBlockEntity activeCpu = cpu;
            dev.ftb.mods.ftbquests.quest.task.Task madeGate, dispatchFollow;
            Quest firstQuest, nextQuest;
            boolean replaced;
            boolean interrupting;
            boolean submitted;
            boolean processing;
            boolean acceptedExternal;
            int phase;
            boolean retry;
            appeng.parts.p2p.MEP2PTunnelPart inbound;
            appeng.parts.p2p.MEP2PTunnelPart outbound;
            dev.ftb.mods.ftbquests.quest.task.Task uptime;
            final net.minecraft.server.level.ServerPlayer observer = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
            int age;
            java.util.concurrent.Future<appeng.api.networking.crafting.ICraftingPlan> future;
            @Override public void run() {
                if (phase == 4) {
                    if (++age == 35) {
                        var main = outbound.getGridNode().getGrid();
                        var service = appeng.me.service.P2PService.get(main);
                        short frequency = service.newFrequency();
                        try {
                            var set = appeng.parts.p2p.P2PTunnelPart.class.getDeclaredMethod("setOutput", boolean.class);
                            set.setAccessible(true);
                            set.invoke(outbound, true);
                        } catch (ReflectiveOperationException e) {
                            throw new AssertionError(e);
                        }
                        service.updateFreq(inbound, frequency);
                        service.updateFreq(outbound, frequency);
                    } else if (age == 115) {
                        var main = outbound.getGridNode().getGrid();
                        var carried = outbound.getExternalFacingNode().getGrid();
                        test.assertTrue(main != carried && outbound.getExternalFacingNode().isActive()
                                && outbound.getExternalFacingNode().getOwner() == outbound, "Expected a second active tunnel node");
                        long utilization = Channels.peak(main);
                        test.assertTrue(utilization > 0 && utilization <= 100 && Channels.peak(carried) == -1,
                                "Expected finite utilization on the cable grid only");
                        System.out.println("Questweft AE2 peak cable utilization " + utilization + "%");
                        long channels = QuestweftAE2.tunnels(main, true);
                        System.out.println("Questweft AE2 P2P outputs " + QuestweftAE2.tunnels(main, false) + "/"
                                + QuestweftAE2.tunnels(carried, false) + " channels " + channels + "/" + QuestweftAE2.tunnels(carried, true));
                        test.assertTrue(QuestweftAE2.tunnels(main, false) == 1 && QuestweftAE2.tunnels(carried, false) == 0
                                && channels > 0 && QuestweftAE2.tunnels(carried, true) == 0, "P2P output attributed to both grids");
                        com.mojang.logging.LogUtils.getLogger().info("Questweft AE2 multistage CPU completion passed");
                        test.succeed();
                    }
                    return;
                }
                if (phase == 3) {
                    uptime.submitTask(team, observer, ItemStack.EMPTY);
                    if (++age == 50) {
                        test.assertTrue(team.getProgress(uptime) > 0, "Branch uptime never started");
                        var grid = activeCpu.getCluster().getGrid();
                        test.assertTrue(QuestweftAE2.cells(grid, "cells", null) == 3, "Missing branch cell");
                        test.assertTrue(QuestweftAE2.externalTargets(grid) == 1
                                && grid.getActiveMachines(appeng.parts.storagebus.StorageBusPart.class).size() == 2,
                                "Duplicate external barrel");
                        var secondBus = (appeng.api.parts.IPartHost)level.getBlockEntity(test.absolutePos(junction.east().south()));
                        test.assertTrue(secondBus.addPart(AEParts.STORAGE_BUS.asItem(), Direction.SOUTH, null) != null,
                                "Third storage bus placement");
                        test.setBlock(center.above(), Blocks.AIR);
                    } else if (age == 100) {
                        test.assertTrue(team.getProgress(uptime) == 0, "Island kept uptime");
                        var grid = activeCpu.getCluster().getGrid();
                        test.assertTrue(QuestweftAE2.cells(grid, "cells", null) == 2, "Split retained branch");
                        test.setBlock(junction.south(), Blocks.BEACON);
                        test.setBlock(junction.east().south(2), Blocks.BEACON);
                        cable(test, center.above());
                    } else if (age == 150) {
                        test.assertTrue(team.getProgress(uptime) > 0 && team.getProgress(uptime) <= 50, "Reconnected uptime");
                        var grid = activeCpu.getCluster().getGrid();
                        test.assertTrue(QuestweftAE2.cells(grid, "cells", null) == 3 && QuestweftAE2.externalTargets(grid) == 1,
                                "Rejoined drive or aliased external target");
                        long mounted = grid.getActiveMachines(appeng.parts.storagebus.StorageBusPart.class).stream()
                                .filter(bus -> bus.getInternalHandler() != null && !(bus.getInternalHandler() instanceof appeng.me.storage.NullInventory)).count();
                        test.assertTrue(mounted == 3, "Expected three mounted storage buses, got " + mounted);
                        System.out.println("Questweft AE2 three mounts on two distinct proxies sharing one physical inventory");
                        test.setBlock(junction.south(), Blocks.AIR);
                        test.setBlock(junction.east().south(2), Blocks.AIR);
                        test.setBlock(center.above(2), Blocks.AIR);
                    } else if (age == 200) {
                        test.assertTrue(team.getProgress(uptime) == 0 && other.getProgress(uptime) == 0, "Removed drive kept uptime");
                        uptime.deleteSelf();
                        quest.deleteSelf();
                        chapter.deleteSelf();
                        bind(level.getServer(), team.getTeamId(), null);
                        System.out.println("Questweft AE2 linked uptime reset on split and removal and restarted after reconnect");
                        var grid = activeCpu.getCluster().getGrid();
                        test.assertTrue(QuestweftAE2.cells(grid, "cells", null) == 2, "Removed drive retained");
                        test.assertTrue(QuestweftAE2.externalTargets(grid) == 0, "Removed external targets");
                        System.out.println("Questweft AE2 split merge removal 3/2/3/2 cells, two storage buses one barrel then zero");
                        var p = center.south(6);
                        test.setBlock(p.west(), AEBlocks.CREATIVE_ENERGY_CELL.block());
                        cable(test, p.east());
                        inbound = cable(test, p).addPart(AEParts.ME_P2P_TUNNEL.asItem(), Direction.UP, null);
                        outbound = cable(test, p.east(2)).addPart(AEParts.ME_P2P_TUNNEL.asItem(), Direction.UP, null);
                        test.setBlock(p.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
                        test.setBlock(p.east(2).above(), AEBlocks.DRIVE.block());
                        phase = 4;
                        age = 0;
                    }
                    return;
                }
                if (phase == 5) {
                    if (++age < 60) return;
                    var fresh = activeCpu.getCluster();
                    test.assertTrue(activeCpu != cpu && fresh != null && fresh.isActive() && !fresh.isBusy(),
                            "Replacement CPU inherited an active request");
                    var replacement = level.getBlockEntity(test.absolutePos(center.east(2)));
                    test.assertTrue(replacement != null && replacement != assembler && team.getProgress(task) == 0
                            && team.getProgress(allCrafts) == 0 && team.getProgress(correlated) == 0 && factory.getProgress(manufactured) == 0, "Interrupted job credited");
                    test.assertTrue(bind(level.getServer(), factory.getTeamId(), replacement)
                            && bind(level.getServer(), team.getTeamId(), activeCpu), "Replacement bindings");
                    System.out.println("Questweft AE2 replaced busy assembler and CPU before first result, no inherited job");
                    phase = 0;
                    age = 126;
                    future = null;
                    replaced = true;
                }
                if (++age < 100) return;
                var cluster = activeCpu.getCluster();
                test.assertTrue(cluster != null && cluster.isActive(), "CPU offline");
                var grid = cluster.getGrid();
                var source = new BaseActionSource();
                var storage = grid.getStorageService().getInventory();
                var result = AEItemKey.of(Items.STICK);
                var service = grid.getCraftingService();
                if (phase == 6) {
                    if (!future.isDone()) return;
                    try {
                        var plan = future.get();
                        test.assertTrue(!plan.simulation() && service.submitJob(plan, null, cluster, true, source).successful(),
                                "Same team dispatch submit");
                    } catch (Exception failed) {
                        throw new AssertionError(failed);
                    }
                    phase = 7;
                    return;
                }
                if (phase == 7) {
                    if (cluster.isBusy()) return;
                    test.assertTrue(team.getProgress(madeGate) == 1 && team.getProgress(dispatchFollow) == 1,
                            "First assembler operation unlocked its own dispatch " + team.getProgress(dispatchFollow));
                    System.out.println("Questweft AE2 same owner two stick crafts, dependent CPU task gained one");
                    madeGate.deleteSelf();
                    dispatchFollow.deleteSelf();
                    nextQuest.deleteSelf();
                    firstQuest.deleteSelf();
                    bind(level.getServer(), team.getTeamId(), null);
                    phase = 3;
                    age = 0;
                    test.setBlock(center.above(), Blocks.AIR);
                    cable(test, center.above());
                    test.setBlock(center.above(2), AEBlocks.DRIVE.block());
                    var branch = (DriveBlockEntity)level.getBlockEntity(test.absolutePos(center.above(2)));
                    branch.getInternalInventory().addItems(AEItems.ITEM_CELL_1K.stack());
                    test.assertTrue(bind(level.getServer(), team.getTeamId(), branch), "Branch binding failed");
                    uptime = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:online")).createTask(53211, quest);
                    var config = new CompoundTag();
                    config.putLong("threshold", 1);
                    config.putInt("duration", 200);
                    uptime.readData(config);
                    uptime.onCreated();
                    file.refreshIDMap();
                    test.setBlock(junction.south(), Blocks.BARREL);
                    cable(test, junction.east());
                    var second = cable(test, junction.east().south());
                    test.assertTrue(host.addPart(AEParts.STORAGE_BUS.asItem(), Direction.SOUTH, null) != null
                            && second.addPart(AEParts.STORAGE_BUS.asItem(), Direction.WEST, null) != null,
                            "External bus placement");
                    return;
                }
                if (age == 100) {
                    var cellId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(installed.getItem()).toString();
                    verifyCellFilters(test, quest, team, observer, drive);
                    var terminal = AEItems.WIRELESS_TERMINAL.stack();
                    var wireless = AEItems.WIRELESS_TERMINAL.asItem();
                    var access = test.absolutePos(center.above());
                    appeng.api.features.GridLinkables.get(wireless).link(terminal,
                            net.minecraft.core.GlobalPos.of(level.dimension(), access));
                    wireless.injectAEPower(terminal, 50000, Actionable.MODULATE);
                    observer.setPos(access.getX() + 0.5, access.getY(), access.getZ() + 1.5);
                    observer.getInventory().setItem(0, terminal);
                    test.assertTrue(QuestweftAE2.wireless(grid, List.of(observer)) == 0, "Idle terminal counted");
                    test.assertTrue(wireless.openFromInventory(observer, 0), "AE2 wireless open failed");
                    observer.containerMenu.broadcastChanges();
                    test.assertTrue(observer.containerMenu instanceof appeng.menu.me.common.MEStorageMenu, "Not a storage terminal " + observer.containerMenu);
                    var host = (appeng.helpers.WirelessTerminalMenuHost)((appeng.menu.AEBaseMenu)observer.containerMenu).getTarget();
                    test.assertTrue(host.getActionableNode() != null, "No wireless node, active AP count " + grid.getActiveMachines(appeng.blockentity.networking.WirelessAccessPointBlockEntity.class).size());
                    test.assertTrue(QuestweftAE2.wireless(grid, List.of(observer)) == 1, "Missing open wireless session");
                    observer.closeContainer();
                    observer.getInventory().setItem(0, ItemStack.EMPTY);
                    test.assertTrue(QuestweftAE2.wireless(grid, List.of(observer)) == 0, "Closed terminal counted");
                    System.out.println("Questweft AE2 wireless native menu 0/1/0 on powered access point");
                    var choices = EditorRules.choicesFor(ResourceLocation.parse("questweft_ae2:cells"));
                    test.assertTrue(choices.contains(cellId) && !choices.contains("minecraft:iron_ingot"), "Cell choices");
                    test.assertTrue(!EditorRules.forMetric(ResourceLocation.parse("questweft_ae2:peak_channel_percent"))
                            .problem(cellId).isEmpty(), "Peak accepts filter");
                    test.assertTrue(QuestweftAE2.cells(grid, "cells", MediumFilter.parse(cellId + "{Factory:1b}")) == 1
                            && QuestweftAE2.cells(grid, "cells", MediumFilter.parse(cellId + "{Factory:0b}")) == 0
                            && MediumFilter.parse(cellId + "{") == null, "Tagged cell filter");
                    test.assertTrue(input.getGridNode().isActive() && output.getGridNode().isActive(), "Buses offline");
                    for (int slot = 0; slot < sink.getContainerSize(); slot++)
                        sink.setItem(slot, new ItemStack(Items.STONE, 64));
                    origin.setItem(0, new ItemStack(Items.DIAMOND, 2));
                    for (int i = 0; i < 4; i++) input.tickingRequest(input.getGridNode(), 10);
                    test.assertTrue(origin.isEmpty() && storage.extract(diamond, 2, Actionable.SIMULATE, source) == 2, "Import");
                    output.tickingRequest(output.getGridNode(), 10);
                    test.assertTrue(storage.extract(diamond, 2, Actionable.SIMULATE, source) == 2, "Full endpoint");
                    sink.setItem(0, new ItemStack(Items.DIAMOND, 63));
                    output.tickingRequest(output.getGridNode(), 10);
                    output.tickingRequest(output.getGridNode(), 10);
                    test.assertTrue(sink.getItem(0).getCount() == 64 && storage.extract(diamond, 2, Actionable.SIMULATE, source) == 1,
                            "Partial export or retry");
                    sink.setItem(0, ItemStack.EMPTY);
                    output.tickingRequest(output.getGridNode(), 10);
                    test.assertTrue(sink.getItem(0).getCount() == 1, "Retry failed");
                    origin.setItem(0, sink.removeItem(0, 1));
                    input.tickingRequest(input.getGridNode(), 10);
                    output.tickingRequest(output.getGridNode(), 10);
                    test.assertTrue(sink.getItem(0).getCount() == 1 && storage.extract(diamond, 1, Actionable.SIMULATE, source) == 0,
                            "Circulation generated stock");
                    var from = TestTanks.of(origin);
                    var to = TestTanks.of(sink);
                    from.setFluid(water.toStack(1000));
                    to.setFluid(water.toStack(1000));
                    output.getConfig().setStack(0, new GenericStack(water, 1));
                    for (int i = 0; i < 16; i++) input.tickingRequest(input.getGridNode(), 10);
                    output.tickingRequest(output.getGridNode(), 10);
                    test.assertTrue(from.isEmpty() && storage.extract(water, 1000, Actionable.SIMULATE, source) == 1000, "Fluid import or full destination");
                    to.setFluid(water.toStack(750));
                    for (int i = 0; i < 4; i++) output.tickingRequest(output.getGridNode(), 10);
                    test.assertTrue(to.getFluidAmount() == 1000 && storage.extract(water, 1000, Actionable.SIMULATE, source) == 750, "Partial fluid export");
                    to.setFluid(net.minecraftforge.fluids.FluidStack.EMPTY);
                    for (int i = 0; i < 16; i++) output.tickingRequest(output.getGridNode(), 10);
                    test.assertTrue(to.getFluidAmount() == 750, "Fluid export retry");
                    return;
                }
                if (age == 101) {
                    long imports = BusTraffic.read(grid, appeng.parts.automation.ImportBusPart.class);
                    long exports = BusTraffic.read(grid, appeng.parts.automation.ExportBusPart.class);
                    test.assertTrue(imports == 3 && exports == 3, "Bus counts " + imports + " / " + exports);
                    test.assertTrue(team.getProgress(task) == 0, "Gross traffic triggered job");
                    long fluidIn = BusTraffic.read(grid, appeng.parts.automation.ImportBusPart.class, true);
                    long fluidOut = BusTraffic.read(grid, appeng.parts.automation.ExportBusPart.class, true);
                    test.assertTrue(fluidIn == 1000 && fluidOut == 1000, "Fluid histories " + fluidIn + "/" + fluidOut);
                    System.out.println("Questweft AE2 fluid barrel full partial retry 1000 mB each direction and 3 items each");
                    host.removePart(input);
                    host.removePart(output);
                    sink.clearContent();
                    test.setBlock(junction.west(), Blocks.AIR);
                    test.setBlock(junction.east(), Blocks.AIR);
                    return;
                }
                if (age < 125) {
                    test.assertTrue(BusTraffic.read(grid, appeng.parts.automation.ImportBusPart.class) == 0
                            && BusTraffic.read(grid, appeng.parts.automation.ExportBusPart.class) == 0, "Orphan bus history");
                    return;
                }
                if (age == 125) System.out.println("Questweft AE2 physical barrel full partial retry circulation removal passed");
                if (future == null) {
                    test.assertTrue(storage.insert(AEItemKey.of(Items.OAK_LOG), 1, Actionable.MODULATE, source) == 1, "Input rejected");
                    test.assertTrue(storage.insert(result, 1, Actionable.MODULATE, source) == 1, "Manual insertion failed");
                    test.assertTrue(storage.extract(result, 1, Actionable.MODULATE, source) == 1 && team.getProgress(task) == 0,
                            "Manual movement counted as a job");

                    future = service.beginCraftingCalculation(level, () -> new MachineSource(grid::getPivot), result, 8,
                            CalculationStrategy.REPORT_MISSING_ITEMS);
                }
                if (!future.isDone()) return;
                if (!replaced && interrupting) {
                    if (cluster.craftingLogic.getWaitingFor(AEItemKey.of(Items.OAK_PLANKS)) == 0) return;
                    test.assertTrue(cluster.isBusy(), "CPU no longer running");
                    test.setBlock(center.east(2), Blocks.AIR);
                    test.setBlock(center.north(), Blocks.AIR);
                    test.setBlock(center.east(2), AEBlocks.MOLECULAR_ASSEMBLER.block());
                    test.setBlock(center.north(), AEBlocks.CRAFTING_STORAGE_1K.block());
                    activeCpu = (CraftingBlockEntity)level.getBlockEntity(test.absolutePos(center.north()));
                    phase = 5;
                    age = 0;
                    return;
                }
                if (!submitted) {
                    appeng.api.networking.crafting.ICraftingPlan plan;
                    try {
                        plan = future.get();
                    } catch (Exception failed) {
                        throw new AssertionError(failed);
                    }
                    test.assertTrue(!plan.simulation() && plan.patternTimes().size() == 2, "Missing multistage plan");
                    var submission = service.submitJob(plan, null, cluster, true, source);
                    test.assertTrue(submission.successful(), "Submit failed " + submission.errorCode() + " " + submission.errorDetail() + " bytes=" + plan.bytes() + " capacity=" + cluster.getAvailableStorage());
                    if (!replaced) {
                        interrupting = true;
                        return;
                    }
                    cluster.cancelJob();
                    test.assertTrue(team.getProgress(task) == 0, "Cancelled job counted");
                    test.assertTrue(service.submitJob(plan, null, cluster, true, source).successful(), "Retry failed");
                    var snapshot = new CompoundTag();
                    cluster.craftingLogic.writeToNBT(snapshot);
                    cluster.craftingLogic.readFromNBT(snapshot);
                    submitted = true;
                    return;
                }
                test.assertTrue(team.getProgress(intermediate) == 0, "Nested pattern counted as CPU completion");
                test.assertTrue(other.getProgress(task) == 0, "Other team credited");
                test.assertTrue(other.getProgress(external) == 0, "Other team received external completion");
                if (!processing) {
                    if (cluster.isBusy()) return;
                    test.assertTrue(team.getProgress(task) == 1, "Expected one root job");
                    test.assertTrue(team.getProgress(allCrafts) == 3, "Dispatch before external " + team.getProgress(allCrafts));
                    if (storage.extract(result, 8, Actionable.SIMULATE, source) != 8) return;
                    test.assertTrue(storage.insert(AEItemKey.of(Items.IRON_INGOT), 1, Actionable.MODULATE, source) == 1, "Process input");
                    future = service.beginCraftingCalculation(level, () -> new MachineSource(grid::getPivot), AEItemKey.of(Items.EMERALD),
                            1, CalculationStrategy.REPORT_MISSING_ITEMS);
                    processing = true;
                    return;
                }
                if (!acceptedExternal) {
                    try {
                        var processingPlan = future.get();
                        test.assertTrue(!processingPlan.simulation(), "No processing pattern");
                        var request = service.submitJob(processingPlan, reject, cluster, true, source);
                        test.assertTrue(request.successful(), "Processing submission rejected");
                        reject.link = request.link();
                        var tag = new CompoundTag();
                        cluster.craftingLogic.writeToNBT(tag);
                        test.assertTrue(tag.getString("questweft:processing_pattern").startsWith("questweft_ae2:pattern/"), "Missing pattern key");
                        System.out.println("Questweft AE2 processing key " + tag.getString("questweft:processing_pattern"));
                        acceptedExternal = true;
                    } catch (Exception error) {
                        throw new AssertionError(error);
                    }
                    return;
                }
                var emerald = AEItemKey.of(Items.EMERALD);
                if (phase == 2) {
                    if (cluster.craftingLogic.getWaitingFor(water) < 1000) return;
                    test.assertTrue(cluster.craftingLogic.insert(water, 1000, Actionable.SIMULATE) == 125
                            && team.getProgress(fluidDelivery) == 0 && team.getProgress(fluidOrder) == 0, "Fluid simulation credited");
                    test.assertTrue(cluster.craftingLogic.insert(water, 500, Actionable.MODULATE) == 125
                            && team.getProgress(fluidDelivery) == 125 && team.getProgress(fluidOrder) == 0
                            && team.getProgress(fluidJobs) == 0, "Partial fluid offer");
                    test.assertTrue(cluster.craftingLogic.insert(water, 500, Actionable.MODULATE) == 125, "Wrong fluid acceptance");
                    test.assertTrue(team.getProgress(fluidDelivery) == 250 && team.getProgress(fluidOrder) == 1000
                            && team.getProgress(delivered) == 2 && team.getProgress(external) == 3, "Delivery confused with order");
                    test.assertTrue(other.getProgress(fluidDelivery) == 0 && other.getProgress(fluidOrder) == 0
                            && other.getProgress(delivered) == 0, "Other team delivery");
                    test.assertTrue(cluster.craftingLogic.insert(water, 1000, Actionable.MODULATE) == 0
                            && team.getProgress(fluidDelivery) == 250 && team.getProgress(fluidOrder) == 1000, "Duplicate fluid completion");
                    System.out.println("Questweft AE2 three item orders two accepted items and 1000 mB CPU order 250 mB requester acceptance across two same-tick offers");
                    test.assertTrue(factory.getProgress(manufactured) == 8 && team.getProgress(manufactured) == 0
                            && factory.getProgress(task) == 0, "CPU and assembler team attribution");
                    System.out.println("Questweft AE2 CPU and assembler distinct teams 8 sticks manufactured");
                    gate.deleteSelf();
                    follow.deleteSelf();
                    followQuest.deleteSelf();
                    gateQuest.deleteSelf();
                    test.assertTrue(team.getProgress(correlated) == 2 && factory.getProgress(correlated) == 0
                            && other.getProgress(correlated) == 0, "CPU dispatch count " + team.getProgress(correlated));
                    System.out.println("Questweft AE2 CPU dispatched 2 stick crafts, other teams 0");
                    test.assertTrue(team.getProgress(allCrafts) == 3 && factory.getProgress(allCrafts) == 0
                            && other.getProgress(allCrafts) == 0, "Manual fulfillment advanced dispatch");
                    System.out.println("Questweft AE2 CPU all crafts 3 before and after manual external item and fluid delivery");
                    allCrafts.deleteSelf();
                    correlated.deleteSelf();
                    manufactured.deleteSelf();
                    delivered.deleteSelf();
                    test.assertTrue(team.getProgress(fluidJobs) == 1 && other.getProgress(fluidJobs) == 0, "Fluid job count");
                    if (java.nio.file.Files.exists(java.nio.file.Path.of("config/ftbquests/quests/chapters/weft_sawmill.snbt"))) {
                        long base = 0x5A20020000000000L;
                        test.assertTrue(file.getChapter(base) != null && file.getChapter(base).getQuests().size() == 3,
                                "Failed chapter import");
                        test.assertTrue(factory.isCompleted(file.getTask(base + 0x21))
                                && team.isCompleted(file.getTask(base + 0x22))
                                && team.isCompleted(file.getTask(base + 0x23))
                                && !other.isCompleted(file.getTask(base + 0x23)), "Example stages or team isolation");
                        System.out.println("Questweft weft_sawmill imported and completed three tasks on live hardware");
                    }
                    System.out.println("Questweft AE2 one completed fluid job on the CPU team only");
                    fluidJobs.deleteSelf();
                    fluidOrder.deleteSelf();
                    fluidDelivery.deleteSelf();
                    external.deleteSelf();
                    task.deleteSelf();
                    intermediate.deleteSelf();
                    bind(level.getServer(), factory.getTeamId(), null);
                    test.setBlock(externalPos, Blocks.AIR);
                    test.setBlock(center.east(2), AEBlocks.MOLECULAR_ASSEMBLER.block());
                    test.assertTrue(link(level.getServer(), team.getTeamId(), level.getBlockEntity(test.absolutePos(center.east(2))),
                            "add"), "Same team assembler binding");
                    firstQuest = new Quest(53219, chapter);
                    firstQuest.onCreated();
                    nextQuest = new Quest(53220, chapter);
                    nextQuest.onCreated();
                    nextQuest.addDependency(firstQuest);
                    madeGate = manufactured.getType().createTask(53221, firstQuest);
                    dispatchFollow = correlated.getType().createTask(53222, nextQuest);
                    var terms = new CompoundTag();
                    terms.putString("scope", "LINKED");
                    terms.putString("output", "minecraft:stick");
                    terms.putLong("count", 1);
                    madeGate.readData(terms);
                    madeGate.onCreated();
                    terms.putLong("count", 10);
                    dispatchFollow.readData(terms);
                    dispatchFollow.onCreated();
                    file.refreshIDMap();
                    test.assertTrue(storage.insert(AEItemKey.of(Items.OAK_LOG), 1, Actionable.MODULATE, source) == 1, "Gate inputs");
                    future = service.beginCraftingCalculation(level, () -> new MachineSource(grid::getPivot), result, 8,
                            CalculationStrategy.REPORT_MISSING_ITEMS);
                    phase = 6;
                    age = 50;
                    return;
                }
                if (cluster.craftingLogic.getWaitingFor(emerald) == 0) return;
                if (phase == 1) {
                    test.assertTrue(cluster.craftingLogic.insert(emerald, 1, Actionable.SIMULATE) == 1
                            && team.getProgress(delivered) == (retry ? 1 : 0), "Simulated delivery counted");
                    test.assertTrue(cluster.craftingLogic.insert(emerald, 1, Actionable.MODULATE) == 1
                            && team.getProgress(delivered) == (retry ? 2 : 1) && team.getProgress(external) == (retry ? 3 : 2), "Accepted delivery missed");
                    test.assertTrue(team.getProgress(gate) == 1 && team.getProgress(follow) == (retry ? 1 : 0),
                            "Delivery unlocked and credited its own CPU completion");
                    if (!retry) {
                        test.assertTrue(storage.insert(AEItemKey.of(Items.IRON_INGOT), 1, Actionable.MODULATE, source) == 1, "Third iron");
                        future = service.beginCraftingCalculation(level, () -> new MachineSource(grid::getPivot), emerald,
                                1, CalculationStrategy.REPORT_MISSING_ITEMS);
                        retry = true;
                        acceptedExternal = false;
                        return;
                    }
                    System.out.println("Questweft AE2 accepted delivery gate, dependent CPU progress 0 then 1, open CPU progress 2 then 3");
                    test.assertTrue(storage.insert(AEItemKey.of(Items.GOLD_INGOT), 1, Actionable.MODULATE, source) == 1, "Gold");
                    future = service.beginCraftingCalculation(level, () -> new MachineSource(grid::getPivot), water,
                            1000, CalculationStrategy.REPORT_MISSING_ITEMS);
                    phase = 2;
                    reject.limit = 125;
                    acceptedExternal = false;
                    return;
                }
                test.assertTrue(receiver.getItem(0).is(Items.IRON_INGOT), "External input did not reach barrel");
                test.setBlock(center.east(2), Blocks.AIR);
                test.assertTrue(cluster.craftingLogic.insert(emerald, 1, Actionable.SIMULATE) == 0 && team.getProgress(external) == 0,
                        "Simulation completed CPU");
                test.assertTrue(cluster.craftingLogic.insert(emerald, 1, Actionable.MODULATE) == 0 && reject.refused == 1,
                        "Expected refusing requester");
                test.assertTrue(team.getProgress(external) == 1 && team.getProgress(task) == 1 && !cluster.isBusy(),
                        "CPU transition does not match processing request");
                test.assertTrue(cluster.craftingLogic.insert(emerald, 1, Actionable.MODULATE) == 0 && team.getProgress(external) == 1,
                        "Duplicate CPU completion");
                System.out.println("Questweft AE2 external pattern manual fulfillment rejecting requester passed");
                test.assertTrue(team.getProgress(delivered) == 0, "Rejected delivery credited");
                test.assertTrue(storage.insert(AEItemKey.of(Items.IRON_INGOT), 1, Actionable.MODULATE, source) == 1, "Second iron");
                future = service.beginCraftingCalculation(level, () -> new MachineSource(grid::getPivot), emerald,
                        1, CalculationStrategy.REPORT_MISSING_ITEMS);
                phase = 1;
                reject.limit = 1;
                acceptedExternal = false;
            }
        });
    }
}
