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
import appeng.core.definitions.AEParts;
import appeng.core.definitions.AEItems;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import com.google.common.collect.ImmutableSet;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@net.neoforged.fml.common.EventBusSubscriber(modid = "questweft_ae2")
@GameTestHolder("questweft_ae2")
public final class AssemblyGameTest {
    // Only registered by the acceptance source set. Use two distinct capability hosts.
    private static final net.neoforged.neoforge.fluids.capability.templates.FluidTank supply =
            new net.neoforged.neoforge.fluids.capability.templates.FluidTank(1000);
    private static final net.neoforged.neoforge.fluids.capability.templates.FluidTank destination =
            new net.neoforged.neoforge.fluids.capability.templates.FluidTank(1000);

    @net.neoforged.bus.api.SubscribeEvent
    public static void tanks(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        var capability = net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK;
        event.registerBlock(capability, (level, pos, state, block, side) -> supply, Blocks.BLUE_CONCRETE);
        event.registerBlock(capability, (level, pos, state, block, side) -> destination, Blocks.RED_CONCRETE);
    }

    @GameTestGenerator
    public static List<TestFunction> tests() {
        return List.of(new TestFunction("assembly", "pushed_pattern", "questweft_ae2:empty",
                240, 0, true, AssemblyGameTest::verify),
                new TestFunction("assembly", "topology", "questweft_ae2:empty", 340, 0, true, AssemblyGameTest::topology),
                new TestFunction("assembly", "tunnel", "questweft_ae2:empty", 240, 0, true, AssemblyGameTest::tunnel),
                new TestFunction("assembly", "cpu_completion", "questweft_ae2:empty", 900, 0, true, AssemblyGameTest::cpu));
    }

    // Test-only equivalent of a player linking the assembler without a connected client.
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

    private static void verify(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        var level = test.getLevel();
        test.setBlock(pos.west(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("ae2:creative_energy_cell")));
        test.setBlock(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("ae2:molecular_assembler")));
        var assembler = (MolecularAssemblerBlockEntity)level.getBlockEntity(test.absolutePos(pos));
        var file = ServerQuestFile.INSTANCE;
        var quest = new Quest(53101, new Chapter(53102, file, new ChapterGroup(53103, file)));
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var other = file.getOrCreateTeamData(UUID.randomUUID());
        test.assertTrue(bind(level.getServer(), team.getTeamId(), assembler), "Binding failed");
        var task = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:requested_assembly"))
                .createTask(53104, quest);
        var grid = new ItemStack[9];
        Arrays.fill(grid, ItemStack.EMPTY);
        grid[0] = new ItemStack(Items.IRON_INGOT);
        var input = CraftingInput.of(1, 1, List.of(grid[0]));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var result = recipe.value().assemble(input, level.registryAccess());
        test.assertTrue(result.is(Items.IRON_NUGGET) && result.getCount() == 9, "Unexpected iron recipe");
        var tag = new CompoundTag();
        tag.putLong("count", 10);
        tag.putString("recipe", recipe.id().toString());
        tag.putString("output", "minecraft:iron_nugget");
        tag.putString("input", "minecraft:iron_ingot");
        task.readData(tag, level.registryAccess());
        task.onCreated();
        var pattern = PatternDetailsHelper.decodePattern(
                PatternDetailsHelper.encodeCraftingPattern(recipe, grid, result, false, false), level);
        test.runAfterDelay(100, () -> {
            KeyCounter offered = new KeyCounter();
            offered.add(AEItemKey.of(Items.IRON_INGOT), 1);
            test.assertTrue(assembler.pushPattern(pattern, new KeyCounter[]{offered}, Direction.EAST), "Plan refused");
        });
        test.runAfterDelay(150, () -> {
            test.assertTrue(team.getProgress(task) == 1, "Blocked craft must count once");
            test.setBlock(pos.east(), Blocks.CHEST);
        });
        test.runAfterDelay(190, () -> {
            var chest = (ChestBlockEntity)level.getBlockEntity(test.absolutePos(pos.east()));
            test.assertTrue(chest.getItem(0).is(Items.IRON_NUGGET) && chest.getItem(0).getCount() == 9, "Missing output");
            test.assertTrue(team.getProgress(task) == 1 && other.getProgress(task) == 0, "Delivery replay or wrong team");
            task.deleteSelf();
            test.succeed();
            com.mojang.logging.LogUtils.getLogger().info("Questweft AE2 pushed craft passed");
        });
    }

    private static ItemStack pattern(GameTestHelper test, int height, net.minecraft.world.item.Item ingredient) {
        ItemStack[] matrix = new ItemStack[9];
        Arrays.fill(matrix, ItemStack.EMPTY);
        var input = new java.util.ArrayList<ItemStack>();
        for (int i = 0; i < height; i++) {
            matrix[3 * i] = new ItemStack(ingredient);
            input.add(matrix[3 * i]);
        }
        var level = test.getLevel();
        var grid = CraftingInput.of(1, height, input);
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
        return PatternDetailsHelper.encodeCraftingPattern(recipe, matrix,
                recipe.value().assemble(grid, level.registryAccess()), false, false);
    }

    private static dev.ftb.mods.ftbquests.quest.task.Task order(GameTestHelper test, Quest quest, long id, String name, String output) {
        return order(test, quest, id, name, output, 2000);
    }

    private static dev.ftb.mods.ftbquests.quest.task.Task order(GameTestHelper test, Quest quest, long id, String name, String output, int count) {
        var task = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:" + name)).createTask(id, quest);
        var config = new CompoundTag();
        config.putLong("count", count);
        config.putString("output", output);
        task.readData(config, test.getLevel().registryAccess());
        task.onCreated();
        return task;
    }

    private static void topology(GameTestHelper test) {
        var bridge = new BlockPos(1, 2, 1);
        var level = test.getLevel();
        var left = bridge.west();
        var right = bridge.east();
        var online = ResourceLocation.parse("questweft_ae2:online");
        var key = AEItemKey.of(Items.DIAMOND);
        var source = new BaseActionSource();
        class Probe {
            DriveBlockEntity drive(BlockPos position) {
                return (DriveBlockEntity)level.getBlockEntity(test.absolutePos(position));
            }
            appeng.api.networking.IGrid grid(BlockPos position) {
                var id = dev.nstut.questweft.api.Metrics.identity(online, drive(position));
                test.assertTrue(id != null, "Inactive drive " + position);
                return (appeng.api.networking.IGrid)id;
            }
            long stock(BlockPos position) {
                return grid(position).getStorageService().getInventory().extract(key, 100, Actionable.SIMULATE, source);
            }
        }
        var probe = new Probe();
        for (var pos : List.of(left, right)) {
            test.setBlock(pos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
            test.setBlock(pos, AEBlocks.DRIVE.block());
            var stack = AEItems.ITEM_CELL_1K.stack();
            if (pos.equals(left)) stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            probe.drive(pos).getInternalInventory().addItems(stack);
        }
        test.runAfterDelay(60, () -> {
            test.assertTrue(probe.grid(left) != probe.grid(right), "Initial grids not separate");
            for (var pos : List.of(left, right)) {
                int amount = pos.equals(left) ? 11 : 17;
                var inventory = probe.grid(pos).getStorageService().getInventory();
                test.assertTrue(inventory.insert(key, amount, Actionable.MODULATE, source) == amount, "Cell refused stock");
            }
            test.setBlock(bridge, AEBlocks.CREATIVE_ENERGY_CELL.block());
        });
        test.runAfterDelay(120, () -> {
            test.assertTrue(probe.grid(left) == probe.grid(right) && probe.stock(left) == 28, "Merge inventory");
            var cellId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(AEItems.ITEM_CELL_1K.asItem()).toString();
            var filter = cellId + "[minecraft:enchantment_glint_override=true]";
            var rule = dev.nstut.questweft.api.EditorRules.forMetric(ResourceLocation.parse("questweft_ae2:cells"));
            test.assertTrue(rule.problem(filter).isEmpty() && !rule.problem(filter + "junk").isEmpty()
                    && !rule.problem(cellId + "[unknown:bad=true]").isEmpty(), "Cell filter validation");
            var invalid = dev.nstut.questweft.api.Metrics.inspect(() -> QuestweftAE2.cells(probe.grid(left), "cells",
                    dev.nstut.questweft.api.StackFilter.parse("minecraft:stone")));
            test.assertTrue(!rule.problem("minecraft:stone").isEmpty() && invalid.value() == -1
                    && invalid.reason() == dev.nstut.questweft.api.Metrics.Failure.FILTER, "Noncell counted as zero");
            String[] selections = {cellId, filter, cellId + "[minecraft:enchantment_glint_override=false]",
                    cellId + "[!minecraft:enchantment_glint_override]"};
            int[] counts = {2, 1, 0, 1};
            for (int i = 0; i < selections.length; i++) {
                var match = dev.nstut.questweft.api.StackFilter.parse(selections[i]);
                test.assertTrue(match != null && QuestweftAE2.cells(probe.grid(left), "cells", match) == counts[i],
                        "Cell selection " + selections[i]);
            }
            System.out.println("AE2 component matching " + cellId + " all=2 present=1 false=0 absent=1");
            test.setBlock(bridge, Blocks.AIR);
        });
        test.runAfterDelay(180, () -> {
            test.assertTrue(probe.grid(left) != probe.grid(right) && probe.stock(left) == 11 && probe.stock(right) == 17,
                    "Split inventory");
            test.setBlock(bridge, AEBlocks.CREATIVE_ENERGY_CELL.block());
        });
        test.runAfterDelay(240, () -> {
            test.assertTrue(probe.grid(left) == probe.grid(right) && probe.stock(right) == 28, "Rejoin inventory");
            var removed = probe.drive(right);
            test.setBlock(right, Blocks.AIR);
            test.setBlock(right, AEBlocks.DRIVE.block());
            test.runAfterDelay(60, () -> {
                test.assertTrue(dev.nstut.questweft.api.Metrics.identity(online, removed) == null
                        && probe.grid(left) == probe.grid(right) && probe.stock(left) == 11, "Detached drive still counted");
                System.out.println("AE2 independent drives 11 + 17, merge 28, split, rejoin and replacement 11 passed");
                test.succeed();
            });
        });
    }

    private static void tunnel(GameTestHelper test) {
        var center = new BlockPos(1, 2, 1);
        test.setBlock(center.north(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        test.setBlock(center.west(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        test.setBlock(center.east(), AEBlocks.DRIVE.block());
        var host = appeng.api.parts.PartHelper.getOrPlacePartHost(test.getLevel(), test.absolutePos(center), true, null);
        var cable = host.addPart(AEParts.GLASS_CABLE.item(appeng.api.util.AEColor.TRANSPARENT), null, null);
        var input = host.addPart(AEParts.ME_P2P_TUNNEL.asItem(), Direction.WEST, null);
        var output = host.addPart(AEParts.ME_P2P_TUNNEL.asItem(), Direction.EAST, null);
        test.assertTrue(cable != null && input != null && output != null, "Tunnel placement");
        test.runAfterDelay(40, () -> {
            try {
                var mode = appeng.parts.p2p.P2PTunnelPart.class.getDeclaredMethod("setOutput", boolean.class);
                mode.setAccessible(true);
                mode.invoke(output, true);
            } catch (ReflectiveOperationException ex) {
                throw new AssertionError(ex);
            }
            var service = appeng.me.service.P2PService.get(input.getGridNode().getGrid());
            short frequency = service.newFrequency();
            service.updateFreq(input, frequency);
            service.updateFreq(output, frequency);
        });
        test.runAfterDelay(160, () -> {
            var transport = output.getGridNode().getGrid();
            var outer = output.getExternalFacingNode();
            var carried = outer.getGrid();
            test.assertTrue(outer.isActive() && carried != transport && output.getInput() == input, "Missing carried grid");
            var cell = dev.nstut.questweft.api.StackFilter.parse("ae2:item_storage_cell_1k");
            var stone = dev.nstut.questweft.api.StackFilter.parse("minecraft:stone");
            test.assertTrue(cell != null && QuestweftAE2.cells(carried, "cells", cell) == 0
                    && QuestweftAE2.cells(carried, "cells", stone) == -1, "Empty drive confused invalid and missing cell");
            System.out.println("AE2 empty drive valid=0 invalid=-1");
            test.assertTrue(Channels.linked(transport) == 1 && Channels.linked(carried) == 0, "Tunnel counted on both grids");
            test.assertTrue(Channels.tunnels(transport) > 0 && Channels.tunnels(carried) == 0, "Missing carried channels");
            System.out.println("AE2 P2P transport=1 carried=0 channels=" + Channels.tunnels(transport));
            test.succeed();
        });
    }

    private static void cpu(GameTestHelper test) {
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
        drive.getInternalInventory().addItems(AEItems.FLUID_CELL_1K.stack());
        provider.getLogic().getPatternInv().addItems(pattern(test, 1, Items.OAK_LOG));
        provider.getLogic().getPatternInv().addItems(pattern(test, 2, Items.OAK_PLANKS));
        var externalPos = center.east().above();
        test.setBlock(externalPos, Blocks.BARREL);
        var receiver = (net.minecraft.world.Container)level.getBlockEntity(test.absolutePos(externalPos));
        AEKey[] products = {AEItemKey.of(Items.EMERALD), AEItemKey.of(Items.GOLD_INGOT),
                AEFluidKey.of(net.minecraft.world.level.material.Fluids.WATER), AEItemKey.of(Items.DIAMOND)};
        long[] sizes = {1, 2, 1000, 1};
        for (int i = 0; i < products.length; i++) {
            provider.getLogic().getPatternInv().addItems(PatternDetailsHelper.encodeProcessingPattern(
                    List.of(new appeng.api.stacks.GenericStack(AEItemKey.of(Items.IRON_INGOT), 1)),
                    List.of(new appeng.api.stacks.GenericStack(products[i], sizes[i]))));
        }

        var file = ServerQuestFile.INSTANCE;
        var quest = new Quest(53201, new Chapter(53202, file, new ChapterGroup(53203, file)));
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var other = file.getOrCreateTeamData(UUID.randomUUID());
        test.assertTrue(bind(level.getServer(), team.getTeamId(), cpu), "CPU binding failed");
        var type = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:completed_job"));
        test.assertTrue(dev.nstut.questweft.api.Processing.output(ResourceLocation.parse("questweft_ae2:completed_job")).jobs(),
                "CPU order must select output only");
        var manufacturing = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_ae2:requested_assembly"))
                .createTask(53221, quest);
        var sticks = order(test, quest, 53222, "delivered_item", "minecraft:stick");
        var materials = CraftingInput.of(1, 2, List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_PLANKS)));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, materials, level).orElseThrow();
        var work = new CompoundTag();
        work.putLong("count", 10);
        work.putString("scope", "LINKED");
        work.putString("recipe", recipe.id().toString());
        work.putString("input", "minecraft:oak_planks");
        work.putString("output", "minecraft:stick");
        manufacturing.readData(work, level.registryAccess());
        manufacturing.onCreated();
        var task = type.createTask(53204, quest);
        var intermediate = type.createTask(53205, quest);
        var tag = new CompoundTag();
        tag.putLong("count", 10);
        tag.putString("output", "minecraft:stick");
        task.readData(tag, level.registryAccess());
        task.onCreated();
        tag.putString("output", "minecraft:oak_planks");
        intermediate.readData(tag, level.registryAccess());
        intermediate.onCreated();
        var rejected = order(test, quest, 53206, "completed_job", "minecraft:emerald");
        var partial = order(test, quest, 53207, "completed_job", "minecraft:gold_ingot");
        var water = order(test, quest, 53208, "completed_fluid_job", "minecraft:water");
        var accepted = order(test, quest, 53209, "delivered_item", "minecraft:gold_ingot");
        var refused = order(test, quest, 53210, "delivered_item", "minecraft:emerald");
        var fluid = order(test, quest, 53211, "delivered_fluid", "minecraft:water");
        var interrupted = order(test, quest, 53220, "completed_job", "minecraft:diamond");
        var checks = List.of(rejected, partial, water, accepted, refused, fluid, interrupted);
        var chapter = new Chapter(53212, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var gate = new Quest(53213, chapter);
        gate.onCreated();
        var dependent = new Quest(53214, chapter);
        dependent.onCreated();
        dependent.addDependency(gate);
        var trigger = order(test, gate, 53215, "delivered_fluid", "minecraft:water", 1000);
        var blocked = order(test, dependent, 53216, "completed_fluid_job", "minecraft:water");
        test.assertTrue(!team.canStartTasks(dependent), "Expected locked dependent");
        var sequential = new Quest(53217, chapter);
        var settings = new CompoundTag();
        settings.putBoolean("require_sequential_tasks", true);
        sequential.readData(settings, level.registryAccess());
        sequential.onCreated();
        var first = order(test, sequential, 53218, "delivered_fluid", "minecraft:water", 1000);
        var second = order(test, sequential, 53219, "completed_fluid_job", "minecraft:water");
        test.assertTrue(sequential.getRequireSequentialTasks() && team.getProgress(first) == 0, "Expected locked second task");
        class Requester implements ICraftingRequester {
            ICraftingLink link;
            long limit;
            int calls;
            long sticksAccepted;
            public appeng.api.networking.IGridNode getActionableNode() { return cpu.getCluster().getGrid().getPivot(); }
            public ImmutableSet<ICraftingLink> getRequestedJobs() { return link == null ? ImmutableSet.of() : ImmutableSet.of(link); }
            public void jobStateChange(ICraftingLink changed) {}
            public long insertCraftedItems(ICraftingLink request, AEKey key, long amount, Actionable action) {
                if (action == Actionable.MODULATE) {
                    calls++;
                    if (key.equals(AEItemKey.of(Items.STICK))) {
                        test.assertTrue(request.getCraftingID().equals(link.getCraftingID()), "Wrong requesting link");
                        sticksAccepted += Math.min(amount, limit);
                    }
                }
                return Math.min(amount, limit);
            }
        }
        var requester = new Requester();
        test.onEachTick(new Runnable() {
            boolean submitted;
            int stage = -2;
            int replaced;
            boolean pending;
            int age;
            java.util.concurrent.Future<appeng.api.networking.crafting.ICraftingPlan> future;
            @Override public void run() {
                if (++age < 100) return;
                if (replaced != 0) {
                    if (age - replaced < 100) return;
                    var replacement = (CraftingBlockEntity)level.getBlockEntity(test.absolutePos(center.north()));
                    var fresh = replacement.getCluster();
                    test.assertTrue(cpu.isRemoved() && replacement != cpu && fresh != null && fresh.isActive()
                            && !fresh.isBusy(), "Replacement CPU inherited the job");
                    test.assertTrue(fresh.craftingLogic.insert(products[3], 1, Actionable.MODULATE) == 0
                            && team.getProgress(interrupted) == 0 && other.getProgress(interrupted) == 0,
                            "Orphan return counted");
                    System.out.println("AE2 assembler replaced during active order and CPU replaced awaiting external return");
                    test.assertTrue(team.getProgress(manufacturing) == 2 && team.getProgress(sticks) == 8
                            && other.getProgress(manufacturing) == 0 && other.getProgress(sticks) == 0,
                            "Manual supply counted as manufacture, repeat delivery or wrong team");
                    manufacturing.deleteSelf();
                    sticks.deleteSelf();
                    for (var check : checks) check.deleteSelf();
                    chapter.deleteSelf();
                    task.deleteSelf();
                    intermediate.deleteSelf();
                    bind(level.getServer(), team.getTeamId(), null);
                    com.mojang.logging.LogUtils.getLogger().info("Questweft AE2 multistage CPU completion passed");
                    test.succeed();
                    return;
                }
                var cluster = cpu.getCluster();
                test.assertTrue(cluster != null && cluster.isActive(), "CPU offline");
                var grid = cluster.getGrid();
                var source = new BaseActionSource();
                var storage = grid.getStorageService().getInventory();
                var result = AEItemKey.of(Items.STICK);
                var service = grid.getCraftingService();
                if (age == 100) {
                    test.assertTrue(Channels.peak(grid) >= 0 && Channels.tunnels(grid) == 0, "Channel readings");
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
                    sink.clearContent();
                    supply.setFluid(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000));
                    destination.setFluid(supply.getFluid().copy());
                    test.setBlock(junction.west(), Blocks.BLUE_CONCRETE);
                    test.setBlock(junction.east(), Blocks.RED_CONCRETE);
                    output.getConfig().setStack(0, new appeng.api.stacks.GenericStack(products[2], 1));
                    return;
                }
                if (age == 102) {
                    var key = products[2];
                    for (int i = 0; i < 16; i++) input.tickingRequest(input.getGridNode(), 10);
                    output.tickingRequest(output.getGridNode(), 10);
                    test.assertTrue(supply.isEmpty() && storage.extract(key, 1000, Actionable.SIMULATE, source) == 1000,
                            "Fluid import or full destination");
                    destination.drain(250, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                    for (int i = 0; i < 8; i++) output.tickingRequest(output.getGridNode(), 10);
                    test.assertTrue(destination.getFluidAmount() == 1000
                            && storage.extract(key, 1000, Actionable.MODULATE, source) == 750, "Fluid partial export");
                    return;
                }
                if (age == 103) {
                    long incoming = BusTraffic.fluid(grid, appeng.parts.automation.ImportBusPart.class);
                    long outgoing = BusTraffic.fluid(grid, appeng.parts.automation.ExportBusPart.class);
                    test.assertTrue(incoming == 1000 && outgoing == 250, "Fluid " + incoming + "/" + outgoing);
                    test.assertTrue(BusTraffic.read(grid, appeng.parts.automation.ImportBusPart.class) == 3
                            && BusTraffic.read(grid, appeng.parts.automation.ExportBusPart.class) == 3, "Mixed item counters");
                    System.out.println("AE2 powered fluid buses 1000 in, 250 out, 750 retained, item counters isolated");
                    host.removePart(input);
                    host.removePart(output);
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
                if (!submitted && stage >= 0) {
                    var plan = future.resultNow();
                    test.assertTrue(!plan.simulation(), "Missing external pattern");
                    requester.limit = stage == 0 ? 0 : stage == 1 ? 1 : 1000;
                    requester.calls = 0;
                    var request = service.submitJob(plan, stage == 3 ? null : requester, cluster, true, source);
                    test.assertTrue(request.successful(), "Request failed " + request.errorCode());
                    requester.link = request.link();
                    submitted = true;
                    return;
                }
                if (!submitted) {
                    var plan = future.resultNow();
                    test.assertTrue(!plan.simulation() && plan.patternTimes().size() == 2, "Missing multistage plan");
                    if (stage == -1) {
                        requester.limit = 8;
                        var request = service.submitJob(plan, requester, cluster, true, source);
                        test.assertTrue(request.successful(), "Requester plan rejected");
                        requester.link = request.link();
                        submitted = true;
                        return;
                    }
                    var submission = service.submitJob(plan, null, cluster, true, source);
                    test.assertTrue(submission.successful(), "Submit failed " + submission.errorCode() + " " + submission.errorDetail() + " bytes=" + plan.bytes() + " capacity=" + cluster.getAvailableStorage());
                    cluster.cancelJob();
                    test.assertTrue(team.getProgress(task) == 0, "Cancelled job counted");
                    test.assertTrue(service.submitJob(plan, null, cluster, true, source).successful(), "Retry failed");
                    var snapshot = new CompoundTag();
                    cluster.craftingLogic.writeToNBT(snapshot, level.registryAccess());
                    cluster.craftingLogic.readFromNBT(snapshot, level.registryAccess());
                    test.assertTrue(cluster.isBusy(), "Inactive order before assembler replacement");
                    test.setBlock(center.east(2), Blocks.AIR);
                    test.setBlock(center.east(2), AEBlocks.MOLECULAR_ASSEMBLER.block());
                    submitted = true;
                    return;
                }
                test.assertTrue(team.getProgress(intermediate) == 0, "Nested pattern counted as CPU completion");
                test.assertTrue(other.getProgress(task) == 0, "Other team credited");
                if (stage < 0) {
                    if (cluster.isBusy()) return;
                    if (stage == -2) {
                        test.assertTrue(team.getProgress(task) == 1 && team.getProgress(sticks) == 0,
                                "Standalone order became requester delivery");
                        if (storage.extract(result, 8, Actionable.SIMULATE, source) != 8) return;
                        test.assertTrue(storage.extract(result, 8, Actionable.MODULATE, source) == 8
                                && storage.insert(AEItemKey.of(Items.OAK_LOG), 1, Actionable.MODULATE, source) == 1,
                                "Could not isolate second request");
                        try {
                            var bindings = Class.forName("dev.nstut.questweft.Bindings");
                            var of = bindings.getDeclaredMethod("of", MinecraftServer.class);
                            var add = bindings.getDeclaredMethod("add", UUID.class, BlockEntity.class);
                            of.setAccessible(true);
                            add.setAccessible(true);
                            var assembler = level.getBlockEntity(test.absolutePos(center.east(2)));
                            test.assertTrue((boolean)add.invoke(of.invoke(null, level.getServer()), team.getTeamId(), assembler),
                                    "Link replacement assembler");
                        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
                        stage = -1;
                        submitted = false;
                        future = service.beginCraftingCalculation(level, () -> new MachineSource(grid::getPivot),
                                result, 8, CalculationStrategy.REPORT_MISSING_ITEMS);
                        return;
                    }
                    test.assertTrue(team.getProgress(task) == 2 && team.getProgress(manufacturing) == 2
                            && team.getProgress(sticks) == 8 && requester.sticksAccepted == 8
                            && storage.extract(result, 8, Actionable.SIMULATE, source) == 0,
                            "Wrong requester order, machine recipe or committed delivery");
                    System.out.println("AE2 isolated order " + requester.link.getCraftingID()
                            + " recipe=" + recipe.id() + " operations=2 accepted=8 grid=0");
                    stage = 0;
                    pending = true;
                }
                if (pending) {
                    test.assertTrue(storage.insert(AEItemKey.of(Items.IRON_INGOT), 1, Actionable.MODULATE, source) == 1,
                            "Process input refused");
                    future = service.beginCraftingCalculation(level, () -> new MachineSource(grid::getPivot),
                            products[stage], sizes[stage], CalculationStrategy.REPORT_MISSING_ITEMS);
                    submitted = false;
                    pending = false;
                    return;
                }
                var key = products[stage];
                var amount = sizes[stage];
                if (cluster.craftingLogic.getWaitingFor(key) == 0) return;
                test.assertTrue(receiver.getItem(0).is(Items.IRON_INGOT), "External input not dispatched");
                receiver.clearContent();
                if (stage == 3) {
                    test.assertTrue(cluster.isBusy(), "Inactive order before CPU removal");
                    test.setBlock(center.north(), Blocks.AIR);
                    test.setBlock(center.north(), AEBlocks.CRAFTING_STORAGE_1K.block());
                    replaced = age;
                    return;
                }
                long offered = stage == 0 ? 0 : stage == 1 ? 1 : 1000;
                test.assertTrue(cluster.craftingLogic.insert(key, amount, Actionable.SIMULATE) == offered
                        && requester.calls == 0 && team.getProgress(checks.get(stage)) == 0, "Simulation mutated order");
                if (stage == 2) {
                    test.assertTrue(cluster.craftingLogic.insert(key, 400, Actionable.MODULATE) == 400
                            && team.getProgress(trigger) == 400 && cluster.isBusy(), "Partial delivery");
                    test.assertTrue(cluster.craftingLogic.insert(key, 600, Actionable.MODULATE) == 600
                            && requester.calls == 2 && !cluster.isBusy(), "Terminal delivery");
                    test.assertTrue(team.getProgress(trigger) == 1000 && team.canStartTasks(dependent)
                            && team.getProgress(blocked) == 0, "Terminal insert crossed dependency");
                    test.assertTrue(team.getProgress(first) == 1000 && team.isCompleted(first)
                            && team.getProgress(second) == 0, "Terminal insert crossed sequential tasks");
                    System.out.println("AE2 same-tick 400+600 mB accepted, terminal dependency held");
                } else {
                    test.assertTrue(cluster.craftingLogic.insert(key, amount, Actionable.MODULATE) == offered
                            && requester.calls == 1 && !cluster.isBusy(), "Requester acceptance");
                }
                test.assertTrue(cluster.craftingLogic.insert(key, amount, Actionable.MODULATE) == 0
                        && team.getProgress(checks.get(stage)) == 1, "Duplicate or missed completion");
                test.assertTrue(team.getProgress(refused) == 0 && team.getProgress(accepted) == (stage > 0 ? 1 : 0)
                        && team.getProgress(fluid) == (stage > 1 ? 1000 : 0), "Requester quantities");
                for (var check : checks) test.assertTrue(other.getProgress(check) == 0, "Other team credited");
                if (++stage == 3)
                    System.out.println("AE2 external manual returns 3 jobs; requester accepted 0/1, 1/2, 1000/1000 mB");
                pending = true;
            }
        });
    }
}
