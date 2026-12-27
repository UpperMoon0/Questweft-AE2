package dev.nstut.questweft.ae2;

import appeng.api.crafting.PatternDetailsHelper;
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
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@GameTestHolder("questweft_ae2")
public final class AssemblyGameTest {
    @GameTestGenerator
    public static List<TestFunction> tests() {
        return List.of(new TestFunction("assembly", "pushed_pattern", "questweft_ae2:empty",
                240, 0, true, AssemblyGameTest::verify));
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
}
