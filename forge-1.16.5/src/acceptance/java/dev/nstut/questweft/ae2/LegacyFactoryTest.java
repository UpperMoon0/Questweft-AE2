package dev.nstut.questweft.ae2;

import appeng.tile.crafting.MolecularAssemblerTileEntity;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;

import net.minecraft.block.Block;
import dev.nstut.questweft.api.EditorRules;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.item.*;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.*;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** Creates a disposable flat world on a development client. Never packaged. */
@Mod.EventBusSubscriber(modid = "questweft_ae2", value = Dist.CLIENT)
public final class LegacyFactoryTest {
    private static boolean launched;
    private static volatile boolean passed;
    private static int menuTicks;

    @SubscribeEvent
    public static void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (passed) {
            mc.stop();
            return;
        }
        if (!launched && mc.screen instanceof MainMenuScreen && ++menuTicks > 20) {
            launched = true;
            net.minecraft.util.registry.DynamicRegistries.Impl regs =
                    net.minecraft.util.registry.DynamicRegistries.builtin();
            Properties props = new Properties();
            props.setProperty("level-type", "flat");
            props.setProperty("generate-structures", "false");
            mc.createLevel(
                    "factory-" + System.currentTimeMillis(),
                    new WorldSettings(
                            "Factory",
                            GameType.CREATIVE,
                            false,
                            Difficulty.PEACEFUL,
                            true,
                            new GameRules(),
                            net.minecraft.util.datafix.codec.DatapackCodec.DEFAULT),
                    regs,
                    net.minecraft.world.gen.settings.DimensionGeneratorSettings.create(
                            regs, props));
        }
    }

    @SubscribeEvent
    public static void server(TickEvent.WorldTickEvent event) throws Exception {
        if (launched
                && !passed
                && event.world instanceof ServerWorld
                && event.phase == TickEvent.Phase.END
                && event.world.dimension() == World.OVERWORLD
                && !event.world.players().isEmpty()) run((ServerWorld) event.world);
    }

    static int tick;
    static ServerQuestFile file;
    static Chapter chapter;
    static Quest quest;
    static TeamData ae;
    static MolecularAssemblerTileEntity assembler;
    static Task pushed, assembly;

    static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    static TeamData bind(ServerWorld level, TileEntity machine) throws Exception {
        TeamData team = file.getData(new UUID(16, machine == assembler ? 5 : 6));
        Class<?> cl = Class.forName("dev.nstut.questweft.Bindings");
        java.lang.reflect.Method of =
                cl.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
        java.lang.reflect.Method bind = cl.getDeclaredMethod("bind", UUID.class, TileEntity.class);
        of.setAccessible(true);
        bind.setAccessible(true);
        check(
                (boolean) bind.invoke(of.invoke(null, level.getServer()), team.uuid, machine),
                "Cannot bind");
        return team;
    }

    static Task task(String id, String output) {
        Task task = TaskType.createTask(quest, id);
        task.id = file.newID();
        CompoundNBT config = new CompoundNBT();
        config.putLong("count", 128);
        config.putString("output", "minecraft:" + output);
        task.readData(config);
        task.onCreated();
        return task;
    }

    static TileEntity block(ServerWorld level, BlockPos pos, String id) {
        Block block = Registry.BLOCK.get(new ResourceLocation(id));
        check(block != net.minecraft.block.Blocks.AIR, "Unknown block " + id);
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        if (id.contains("storage_block"))
            block.setPlacedBy(level, pos, block.defaultBlockState(), null, new ItemStack(block));
        return level.getBlockEntity(pos);
    }

    static boolean push(ServerWorld level) {
        ItemStack encoded =
                new ItemStack(
                        Registry.ITEM.get(
                                new ResourceLocation("appliedenergistics2:encoded_pattern")));
        ItemStack[] input = new ItemStack[9];
        Arrays.fill(input, ItemStack.EMPTY);
        input[0] = new ItemStack(Items.IRON_INGOT);
        CraftingInventory inv = new CraftingInventory(new appeng.container.ContainerNull(), 3, 3);
        inv.setItem(0, input[0]);
        net.minecraft.item.crafting.ICraftingRecipe recipe =
                level.getRecipeManager()
                        .getRecipeFor(net.minecraft.item.crafting.IRecipeType.CRAFTING, inv, level)
                        .get();
        appeng.items.misc.EncodedPatternItem.encodeCraftingPattern(
                encoded, input, new ItemStack[] {recipe.assemble(inv)}, recipe.getId(), false);
        appeng.helpers.CraftingPatternDetails plan =
                new appeng.helpers.CraftingPatternDetails(
                        appeng.util.item.AEItemStack.fromItemStack(encoded), level);
        return assembler.pushPattern(plan, inv, net.minecraft.util.Direction.EAST);
    }

    static TeamData team;
    static appeng.tile.crafting.CraftingTileEntity cpu;
    static java.util.concurrent.Future<appeng.api.networking.crafting.ICraftingJob> plan;
    static boolean sent;
    static TileEntity isolated;
    static Task complete, nested;

    static ItemStack encode(ServerWorld level, Item in, int count) {
        ItemStack encoded =
                new ItemStack(
                        Registry.ITEM.get(
                                new ResourceLocation("appliedenergistics2:encoded_pattern")));
        ItemStack[] input = new ItemStack[9];
        Arrays.fill(input, ItemStack.EMPTY);
        CraftingInventory inv = new CraftingInventory(new appeng.container.ContainerNull(), 3, 3);
        for (int i = 0; i < count; i++) {
            input[i * 3] = new ItemStack(in);
            inv.setItem(i * 3, input[i * 3]);
        }
        net.minecraft.item.crafting.ICraftingRecipe recipe =
                level.getRecipeManager()
                        .getRecipeFor(net.minecraft.item.crafting.IRecipeType.CRAFTING, inv, level)
                        .get();
        appeng.items.misc.EncodedPatternItem.encodeCraftingPattern(
                encoded, input, new ItemStack[] {recipe.assemble(inv)}, recipe.getId(), false);
        return encoded;
    }

    static void start(ServerWorld level, BlockPos pos) throws Exception {
        block(level, pos, "appliedenergistics2:creative_energy_cell");
        cpu =
                (appeng.tile.crafting.CraftingTileEntity)
                        block(level, pos.north(), "appliedenergistics2:1k_crafting_storage");
        team = bind(level, cpu);
        appeng.tile.storage.DriveTileEntity drive =
                (appeng.tile.storage.DriveTileEntity)
                        block(level, pos.west(), "appliedenergistics2:drive");
        drive.getInternalInventory()
                .insertItem(
                        0,
                        new ItemStack(
                                Registry.ITEM.get(
                                        new ResourceLocation(
                                                "appliedenergistics2:1k_storage_cell"))),
                        false);
        appeng.tile.misc.InterfaceTileEntity provider =
                (appeng.tile.misc.InterfaceTileEntity)
                        block(level, pos.east(), "appliedenergistics2:interface");
        block(level, pos.east(2), "appliedenergistics2:molecular_assembler");
        check(
                provider.getInventoryByName("patterns")
                        .insertItem(0, encode(level, Items.OAK_LOG, 1), false)
                        .isEmpty(),
                "Pattern log missing");
        check(
                provider.getInventoryByName("patterns")
                        .insertItem(1, encode(level, Items.OAK_PLANKS, 2), false)
                        .isEmpty(),
                "Pattern planks missing");
        complete = task("questweft_ae2:completed_job", "stick");
        nested = task("questweft_ae2:completed_job", "oak_planks");
    }

    static void process(ServerWorld level) throws Exception {
        if (tick < 100 || tick > 420) return;
        appeng.me.cluster.implementations.CraftingCPUCluster cluster = cpu.getCluster();
        check(cluster.isActive(), "Not active");
        appeng.api.networking.crafting.ICraftingGrid service = cpu.getProxy().getCrafting();
        appeng.api.networking.security.IActionSource source = cluster.getActionSource();
        appeng.api.storage.channels.IItemStorageChannel channel =
                appeng.core.Api.instance()
                        .storage()
                        .getStorageChannel(appeng.api.storage.channels.IItemStorageChannel.class);
        appeng.api.storage.IMEMonitor<appeng.api.storage.data.IAEItemStack> store =
                cpu.getProxy().getStorage().getInventory(channel);
        if (plan == null) {
            ResourceLocation online = new ResourceLocation(LegacyMetrics.ID, "online");
            check(EditorRules.isFlag(new ResourceLocation("questweft_ae2:online"))
                    && !EditorRules.isFlag(new ResourceLocation("questweft_ae2:channels")), "Boolean target constraints");
            EditorRules.Rule rule = EditorRules.forMetric(online);
            check(rule.problem("").isEmpty() && rule.problem("minecraft:iron_ingot").equals("questweft.editor.empty"),
                    "Network target must not accept a filter");
            Metrics.Result<Object> offline = Metrics.inspect(() -> Metrics.identity(online, isolated));
            check(offline.value() == null && offline.reason() == Metrics.Failure.NETWORK, "Missing offline reason");
            check(Metrics.identity(online, cpu) == cpu.getProxy().getGrid(), "Connected network unavailable");
            check(
                    store.injectItems(
                                    channel.createStack(new ItemStack(Items.OAK_LOG)),
                                    appeng.api.config.Actionable.MODULATE,
                                    source)
                            == null,
                    "Missing input");
            plan =
                    service.beginCraftingJob(
                            level,
                            cpu.getProxy().getGrid(),
                            source,
                            channel.createStack(new ItemStack(Items.STICK, 8)),
                            null);
        } else if (!sent && plan.isDone()) {
            check(!plan.get().isSimulation(), "Simulation");
            check(
                    service.submitJob(plan.get(), null, cluster, true, source) != null,
                    "Submit failed");
            CompoundNBT snapshot = new CompoundNBT();
            cluster.writeToNBT(snapshot);
            check(snapshot.contains("finalOutput") && !snapshot.getList("tasks", 10).isEmpty()
                    && team.getProgress(complete) == 0, "Missing pending CPU work or premature credit");
            sent = true;
        }
        if (tick % 20 == 0)
            System.out.println(
                    "CPU "
                            + tick
                            + " sent="
                            + sent
                            + " busy="
                            + cluster.isBusy()
                            + " job="
                            + team.getProgress(complete));
        if (tick == 420) {
            check(
                    team.getProgress(complete) == 1
                            && team.getProgress(nested) == 0
                            && ae.getProgress(complete) == 0,
                    "CPU attribution");
            check(
                    store.extractItems(
                                            channel.createStack(new ItemStack(Items.STICK, 9)),
                                            appeng.api.config.Actionable.SIMULATE,
                                            source)
                                    .getStackSize()
                            == 8,
                    "Missing output");
            System.out.println("QUESTWEFT_CPU_16_OK");
        }
    }

    public static void run(ServerWorld level) throws Exception {
        if (++tick == 1) {
            file = ServerQuestFile.INSTANCE;
            chapter = new Chapter(file, file.defaultChapterGroup);
            chapter.id = file.newID();
            chapter.onCreated();
            quest = new Quest(chapter);
            quest.id = file.newID();
            quest.onCreated();
            BlockPos pos = level.players().get(0).blockPosition().above(6);
            System.out.println("Starting factory " + pos);
            block(level, pos, "appliedenergistics2:creative_energy_cell");
            assembler =
                    (MolecularAssemblerTileEntity)
                            block(level, pos.east(), "appliedenergistics2:molecular_assembler");
            ae = bind(level, assembler);
            assembly = task("questweft_ae2:assembly", "iron_nugget");
            pushed = task("questweft_ae2:requested_assembly", "iron_nugget");
            start(level, pos.above(3));
            isolated = block(level, pos.above(6), "appliedenergistics2:drive");
            placeAeFaces(level, pos.above(3).south());
            file.refreshIDMap();
        }
        checkAeFaces();
        if (tick == 80) {
            check(push(level), "push");
            check(!push(level), "retry accepted");
        }
        process(level);
        if (tick == 420) {
            check(ae.getProgress(assembly) == 1 && ae.getProgress(pushed) == 1, "AE counts");
            check(
                    team.getProgress(assembly) == 0 && team.getProgress(pushed) == 0,
                    "Other team credited");
            System.out.println("QUESTWEFT_AE2_16_OK");
            passed = true;
        }
    }

    static appeng.api.parts.IPartHost faces;
    static appeng.parts.automation.ImportBusPart inlet;
    static appeng.parts.automation.ExportBusPart outlet;
    static net.minecraft.inventory.IInventory inJar, outJar;

    // Orient vertically so the pattern interface cannot dispatch a crafting input to a barrel.
    static void placeAeFaces(ServerWorld level, BlockPos junction) {
        faces =
                (appeng.api.parts.IPartHost)
                        block(level, junction, "appliedenergistics2:cable_bus");
        appeng.api.definitions.IParts parts = appeng.core.Api.instance().definitions().parts();
        net.minecraft.util.Hand hand = net.minecraft.util.Hand.MAIN_HAND;
        faces.addPart(
                parts.cableGlass().stack(appeng.api.util.AEColor.TRANSPARENT, 1),
                appeng.api.util.AEPartLocation.INTERNAL,
                null,
                hand);
        faces.addPart(parts.importBus().stack(1), appeng.api.util.AEPartLocation.UP, null, hand);
        faces.addPart(parts.exportBus().stack(1), appeng.api.util.AEPartLocation.DOWN, null, hand);
        inlet =
                (appeng.parts.automation.ImportBusPart)
                        faces.getPart(appeng.api.util.AEPartLocation.UP);
        outlet =
                (appeng.parts.automation.ExportBusPart)
                        faces.getPart(appeng.api.util.AEPartLocation.DOWN);
        check(inlet != null && outlet != null, "AE bus placement");
        inJar =
                (net.minecraft.inventory.IInventory)
                        block(level, junction.above(), "minecraft:barrel");
        outJar =
                (net.minecraft.inventory.IInventory)
                        block(level, junction.below(), "minecraft:barrel");
        ((net.minecraftforge.items.IItemHandlerModifiable) outlet.getInventoryByName("config"))
                .setStackInSlot(0, new ItemStack(Items.DIAMOND));
    }

    static void checkAeFaces() throws Exception {
        if (tick == 200) {
            check(
                    inlet.getGridNode().isActive() && outlet.getGridNode().isActive(),
                    "Inactive AE buses");
            check(inJar.isEmpty() && outJar.isEmpty(), "Unexpected delivery to bus fixture");
            for (int slot = 0; slot < outJar.getContainerSize(); slot++)
                outJar.setItem(slot, new ItemStack(Items.STONE, 64));
            inJar.setItem(0, new ItemStack(Items.DIAMOND, 2));
            for (int i = 0; i < 4; i++) inlet.tickingRequest(inlet.getGridNode(), 10);
            check(inJar.isEmpty(), "AE barrel import");
            outlet.tickingRequest(outlet.getGridNode(), 10);
            outJar.setItem(0, new ItemStack(Items.DIAMOND, 63));
            outlet.tickingRequest(outlet.getGridNode(), 10);
            outlet.tickingRequest(outlet.getGridNode(), 10);
            check(outJar.getItem(0).getCount() == 64, "AE partial transfer");
            outJar.setItem(0, ItemStack.EMPTY);
            outlet.tickingRequest(outlet.getGridNode(), 10);
            check(outJar.getItem(0).getCount() == 1, "AE retry");
            inJar.setItem(0, outJar.removeItem(0, 1));
            inlet.tickingRequest(inlet.getGridNode(), 10);
            outlet.tickingRequest(outlet.getGridNode(), 10);
            check(outJar.getItem(0).getCount() == 1, "AE circulation");
        }
        if (tick == 202 || tick == 205) {
            long expected = tick == 202 ? 3 : 0;
            appeng.api.networking.IGrid grid = cpu.getProxy().getGrid();
            check(
                    Traffic.read(grid, inlet.getClass()) == expected
                            && Traffic.read(grid, outlet.getClass()) == expected,
                    "AE traffic " + tick);
            if (tick == 202) {
                faces.removePart(appeng.api.util.AEPartLocation.UP, false);
                faces.removePart(appeng.api.util.AEPartLocation.DOWN, false);
            } else System.out.println("QUESTWEFT_AE_FACE_16_OK");
        }
    }
}
