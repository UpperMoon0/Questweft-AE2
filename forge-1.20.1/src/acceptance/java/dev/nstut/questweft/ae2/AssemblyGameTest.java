package dev.nstut.questweft.ae2;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.me.helpers.BaseActionSource;
import appeng.me.helpers.MachineSource;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.api.stacks.AEItemKey;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import net.minecraft.core.BlockPos;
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
        var center = new BlockPos(1, 2, 1);
        var level = test.getLevel();
        test.setBlock(center, AEBlocks.CREATIVE_ENERGY_CELL.block());
        test.setBlock(center.west(), AEBlocks.DRIVE.block());
        test.setBlock(center.north(), AEBlocks.CRAFTING_STORAGE_1K.block());
        test.setBlock(center.east(), AEBlocks.PATTERN_PROVIDER.block());
        test.setBlock(center.east(2), AEBlocks.MOLECULAR_ASSEMBLER.block());
        var cpu = (CraftingBlockEntity)level.getBlockEntity(test.absolutePos(center.north()));
        var drive = (DriveBlockEntity)level.getBlockEntity(test.absolutePos(center.west()));
        var provider = (PatternProviderBlockEntity)level.getBlockEntity(test.absolutePos(center.east()));
        drive.getInternalInventory().addItems(AEItems.ITEM_CELL_1K.stack());
        provider.getLogic().getPatternInv().addItems(pattern(test, 1, Items.OAK_LOG));
        provider.getLogic().getPatternInv().addItems(pattern(test, 2, Items.OAK_PLANKS));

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
        file.refreshIDMap();
        test.onEachTick(new Runnable() {
            boolean submitted;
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
                if (cluster.isBusy()) return;
                test.assertTrue(team.getProgress(task) == 1, "Expected one root job");
                if (storage.extract(result, 8, Actionable.SIMULATE, source) != 8) return;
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
