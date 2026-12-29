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
        return List.of(new TestFunction("assembly", "cpu_completion", "questweft_ae2:empty", 600, 0, true, AssemblyGameTest::cpu));
    }

    // Test-only equivalent of a player linking the CPU without a connected client.
    private static boolean bind(MinecraftServer server, UUID team, BlockEntity machine) {
        try {
            var bindings = Class.forName("dev.nstut.questweft.Bindings");
            var of = bindings.getDeclaredMethod("of", MinecraftServer.class);
            var bind = bindings.getDeclaredMethod("bind", UUID.class, BlockEntity.class);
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

    private static void cpu(GameTestHelper test) {
        var rule = EditorRules.forMetric(ResourceLocation.parse("questweft_ae2:item_stock"));
        test.assertTrue(rule.problem("minecraft:iron_ingot").isEmpty(), "Valid item target rejected");
        test.assertTrue(rule.problem("minecraft:air").equals("questweft.editor.item"), "Invalid item target accepted");
        test.assertTrue(rule.problem("minecraft:iron_ingot@up").equals("questweft.editor.unsided"), "Side accepted");
        var center = new BlockPos(1, 2, 1);
        var level = test.getLevel();
        test.setBlock(center, AEBlocks.CREATIVE_ENERGY_CELL.block());
        test.setBlock(center.west(), AEBlocks.DRIVE.block());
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
        var drive = (DriveBlockEntity)level.getBlockEntity(test.absolutePos(center.west()));
        var provider = (PatternProviderBlockEntity)level.getBlockEntity(test.absolutePos(center.east()));
        drive.getInternalInventory().addItems(AEItems.ITEM_CELL_1K.stack());
        provider.getLogic().getPatternInv().addItems(pattern(test, 1, Items.OAK_LOG));
        provider.getLogic().getPatternInv().addItems(pattern(test, 2, Items.OAK_PLANKS));

        var externalPos = center.east().above();
        test.setBlock(externalPos, Blocks.BARREL);
        var receiver = (net.minecraft.world.Container)level.getBlockEntity(test.absolutePos(externalPos));
        provider.getLogic().getPatternInv().addItems(PatternDetailsHelper.encodeProcessingPattern(
                new GenericStack[]{new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1)}, new GenericStack[]{new GenericStack(AEItemKey.of(Items.EMERALD), 1)}));

        var file = ServerQuestFile.INSTANCE;
        var chapter = new Chapter(53202, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(53201, chapter);
        quest.onCreated();
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var other = file.getOrCreateTeamData(UUID.randomUUID());
        test.assertTrue(bind(level.getServer(), team.getTeamId(), cpu), "CPU binding failed");
        var type = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:completed_job"));
        var task = type.createTask(53204, quest);
        var intermediate = type.createTask(53205, quest);
        var tag = new CompoundTag();
        tag.putLong("count", 10);
        tag.putString("output", "minecraft:stick");
        task.readData(tag);
        task.onCreated();
        tag.putString("output", "minecraft:oak_planks");
        intermediate.readData(tag);
        intermediate.onCreated();
        var external = type.createTask(53206, quest);
        tag.putString("output", "minecraft:emerald");
        external.readData(tag);
        external.onCreated();
        file.refreshIDMap();
        class RejectingRequester implements ICraftingRequester {
            ICraftingLink link;
            long refused;
            public appeng.api.networking.IGridNode getActionableNode() { return cpu.getCluster().getGrid().getPivot(); }
            public ImmutableSet<ICraftingLink> getRequestedJobs() { return link == null ? ImmutableSet.of() : ImmutableSet.of(link); }
            public void jobStateChange(ICraftingLink changed) {}
            public long insertCraftedItems(ICraftingLink request, appeng.api.stacks.AEKey key, long amount, Actionable action) {
                if (action == Actionable.MODULATE) refused += amount;
                return 0;
            }
        }
        var reject = new RejectingRequester();
        test.onEachTick(new Runnable() {
            boolean submitted;
            boolean processing;
            boolean acceptedExternal;
            int age;
            java.util.concurrent.Future<appeng.api.networking.crafting.ICraftingPlan> future;
            @Override public void run() {
                if (++age < 100) return;
                var cluster = cpu.getCluster();
                test.assertTrue(cluster != null && cluster.isActive(), "CPU offline");
                var grid = cluster.getGrid();
                var source = new BaseActionSource();
                var storage = grid.getStorageService().getInventory();
                var result = AEItemKey.of(Items.STICK);
                var service = grid.getCraftingService();
                if (age == 100) {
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
                    return;
                }
                if (age == 101) {
                    long imports = BusTraffic.read(grid, appeng.parts.automation.ImportBusPart.class);
                    long exports = BusTraffic.read(grid, appeng.parts.automation.ExportBusPart.class);
                    test.assertTrue(imports == 3 && exports == 3, "Bus counts " + imports + " / " + exports);
                    test.assertTrue(team.getProgress(task) == 0, "Gross traffic triggered job");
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
                        acceptedExternal = true;
                    } catch (Exception error) {
                        throw new AssertionError(error);
                    }
                    return;
                }
                var emerald = AEItemKey.of(Items.EMERALD);
                if (cluster.craftingLogic.getWaitingFor(emerald) == 0) return;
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
                external.deleteSelf();
                task.deleteSelf();
                intermediate.deleteSelf();
                quest.deleteSelf();
                chapter.deleteSelf();
                bind(level.getServer(), team.getTeamId(), null);
                com.mojang.logging.LogUtils.getLogger().info("Questweft AE2 multistage CPU completion passed");
                test.succeed();
            }
        });
    }
}
