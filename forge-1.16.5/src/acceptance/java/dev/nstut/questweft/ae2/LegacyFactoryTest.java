package dev.nstut.questweft.ae2;

import appeng.tile.crafting.MolecularAssemblerTileEntity;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;

import net.minecraft.block.Block;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.Direction;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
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
        return task(quest, id, output, 128);
    }

    static Task task(Quest parent, String id, String output, long count) {
        Task task = TaskType.createTask(parent, id);
        task.id = file.newID();
        CompoundNBT config = new CompoundNBT();
        config.putLong("count", count);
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
    static appeng.tile.crafting.CraftingTileEntity cpu, restoreCpu;
    static java.util.concurrent.Future<appeng.api.networking.crafting.ICraftingJob> plan;
    static boolean sent, secondJob;
    static TileEntity isolated, removedDrive;
    static Task matchedJob, matchedDelivery, wrongJob;
    static ResourceLocation patternKey;
    static Task filtered(String kind, String key) {
        Task task = TaskType.createTask(quest, "questweft_ae2:" + kind);
        task.id = file.newID();
        CompoundNBT tag = new CompoundNBT();
        tag.putLong("count", 128);
        tag.putString("output", "minecraft:glass");
        tag.putString("recipe", key);
        task.readData(tag);
        task.onCreated();
        return task;
    }
    static Task complete, nested, external, externalAccepted, externalManufactured, startedJob;
    static appeng.tile.misc.InterfaceTileEntity provider;
    static net.minecraft.inventory.IInventory receiver;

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
        ItemStack tagged = new ItemStack(Registry.ITEM.get(new ResourceLocation("appliedenergistics2:1k_storage_cell")));
        tagged.getOrCreateTag().putInt("tier", 1);
        check(drive.getInternalInventory().insertItem(0, tagged, false).isEmpty(), "Tagged cell");
        provider =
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
        check(drive.getInternalInventory().insertItem(1, new ItemStack(Registry.ITEM.get(
                new ResourceLocation("appliedenergistics2:1k_fluid_storage_cell"))), false).isEmpty(), "Fluid cell");
        Quest first = new Quest(chapter);
        first.id = file.newID();
        first.onCreated();
        prerequisite = task(first, "questweft_ae2:accepted_output", "stick", 3);
        Quest second = new Quest(chapter);
        second.id = file.newID();
        second.dependencies.add(first);
        second.onCreated();
        dependent = task(second, "questweft_ae2:completed_job", "stick", 1);
        accepted = task("questweft_ae2:accepted_output", "stick");
        complete = task("questweft_ae2:completed_job", "stick");
        nested = task("questweft_ae2:completed_job", "oak_planks");
        external = task("questweft_ae2:completed_job", "glass");
        Quest partial = new Quest(chapter);
        partial.id = file.newID();
        partial.onCreated();
        externalAccepted = task(partial, "questweft_ae2:accepted_output", "glass", 128);
        Quest afterStart = new Quest(chapter);
        afterStart.id = file.newID();
        afterStart.dependencies.add(partial);
        afterStart.dependencyRequirement = DependencyRequirement.ALL_STARTED;
        afterStart.onCreated();
        startedJob = task(afterStart, "questweft_ae2:completed_job", "glass", 1);
        externalManufactured = task("questweft_ae2:assembly", "glass");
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
            check(team.canStartTasks(prerequisite.quest) && team.canStartTasks(dependent.quest) == secondJob
                    && team.canStartTasks(complete.quest), "Incorrect dependency setup");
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
                    service.submitJob(plan.get(), new Requester(), cluster, true, source) != null,
                    "Submit failed");
            CompoundNBT snapshot = new CompoundNBT();
            cluster.writeToNBT(snapshot);
            check(snapshot.contains("finalOutput") && !snapshot.getList("tasks", 10).isEmpty()
                    && team.getProgress(complete) == (secondJob ? 1 : 0), "Missing pending CPU work or premature credit");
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
        if (tick == 240) {
            check(
                    team.getProgress(complete) == 1
                            && team.getProgress(nested) == 0
                            && ae.getProgress(complete) == 0,
                    "CPU attribution");
            check(acceptedCount == 3 && team.getProgress(accepted) == 3 && ae.getProgress(accepted) == 0,
                    "Requester credit " + acceptedCount + " " + team.getProgress(accepted));
            check(offeredCount == 8 && team.isCompleted(prerequisite)
                    && team.canStartTasks(dependent.quest) && team.getProgress(dependent) == 0,
                    "Terminal delivery credited a newly unlocked job");
            System.out.println("AE_DEPENDENCY prerequisite=3 unlocked=true dependent=0 parallel=1");
            System.out.println("AE_REQUEST accepted=3 refused=5 jobs=1 other=0");
            check(
                    store.extractItems(
                                            channel.createStack(new ItemStack(Items.STICK, 9)),
                                            appeng.api.config.Actionable.SIMULATE,
                                            source)
                                    .getStackSize()
                            == 5,
                    "Missing output");
            // Remove the first surplus before planning another job for the same item.
            check(store.extractItems(channel.createStack(new ItemStack(Items.STICK, 5)),
                    appeng.api.config.Actionable.MODULATE, source).getStackSize() == 5, "Remove surplus");
            secondJob = true;
            sent = false;
            offeredCount = acceptedCount = 0;
            plan = null;
        }
        if (tick == 420) {
            check(sent && offeredCount == 8 && acceptedCount == 3 && team.getProgress(accepted) == 6,
                    "Second delivery");
            check(team.isCompleted(dependent) && team.getProgress(complete) == 2
                    && team.getProgress(nested) == 0 && ae.getProgress(complete) == 0
                    && ae.getProgress(dependent) == 0 && ae.getProgress(accepted) == 0, "Second job attribution");
            System.out.println("AE_DEPENDENCY secondJob=true dependent=1 parallel=2 accepted=6 other=0");
            System.out.println("QUESTWEFT_CPU_16_OK");
        }
    }

    // Give the interface a receiver only after both assembler jobs finish. A barrel
    // cannot manufacture glass, so manual delivery must remain distinct from assembly.
    static void processExternal(ServerWorld level) throws Exception {
        if (tick < 425 || tick > 780) return;
        appeng.me.cluster.implementations.CraftingCPUCluster cluster = cpu.getCluster();
        appeng.api.networking.security.IActionSource source = cluster.getActionSource();
        appeng.api.networking.crafting.ICraftingGrid service = cpu.getProxy().getCrafting();
        appeng.api.storage.channels.IItemStorageChannel channel = appeng.core.Api.instance().storage()
                .getStorageChannel(appeng.api.storage.channels.IItemStorageChannel.class);
        appeng.api.config.Actionable execute = appeng.api.config.Actionable.MODULATE;
        if (tick == 425) {
            BlockPos checkPos = cpu.getBlockPos().above(15);
            block(level, checkPos.below(), "appliedenergistics2:creative_energy_cell");
            restoreCpu = (appeng.tile.crafting.CraftingTileEntity)
                    block(level, checkPos, "appliedenergistics2:1k_crafting_storage");
            receiver = (net.minecraft.inventory.IInventory) block(level, provider.getBlockPos().above(), "minecraft:barrel");
            ItemStack pattern = new ItemStack(Registry.ITEM.get(new ResourceLocation("appliedenergistics2:encoded_pattern")));
            ItemStack[] slots = new ItemStack[9];
            Arrays.fill(slots, ItemStack.EMPTY);
            slots[0] = new ItemStack(Items.SAND);
            appeng.items.misc.EncodedPatternItem.encodeProcessingPattern(pattern, slots,
                    new ItemStack[]{new ItemStack(Items.GLASS), ItemStack.EMPTY, ItemStack.EMPTY});
            patternKey = PatternKey.of(pattern);
            check(patternKey != null && PatternKey.of(encode(level, Items.OAK_LOG, 1)) == null, "Processing layout");
            net.minecraftforge.common.util.FakePlayer author = new net.minecraftforge.common.util.FakePlayer(level,
                    new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(
                            "OfflinePlayer:PatternAE".getBytes(java.nio.charset.StandardCharsets.UTF_8)), "PatternAE"));
            author.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, pattern.copy());
            check(level.getServer().getCommands().performCommand(author.createCommandSourceStack(),
                    "questweft ae-pattern") == 1, "AE pattern command");
            matchedJob = filtered("completed_job", patternKey.toString());
            matchedDelivery = filtered("accepted_output", patternKey.toString());
            wrongJob = filtered("completed_job", patternKey + "_other");
            file.refreshIDMap();
            check(provider.getInventoryByName("patterns").insertItem(2, pattern, false).isEmpty(), "External pattern");
            check(cpu.getProxy().getStorage().getInventory(channel).injectItems(
                    channel.createStack(new ItemStack(Items.SAND, 4)), execute, source)==null, "Sand supply");
            plan = null;
        }
        if (tick == 480 || tick == 560 || tick == 640 || tick == 720) {
            check(!cluster.isBusy(), "CPU still busy");
            plan = service.beginCraftingJob(level, cpu.getProxy().getGrid(), source,
                    channel.createStack(new ItemStack(Items.GLASS)), null);
        } else if (plan != null && plan.isDone()) {
            check(!plan.get().isSimulation()
                    && service.submitJob(plan.get(), new Requester(), cluster, true, source) != null, "External submit");
            plan = null;
        }
        if (tick == 540 || tick == 620 || tick == 700) {
            ItemStack input = receiver.getItem(0);
            check(cluster.isBusy() && input.getItem()==Items.SAND && input.getCount()==(tick-460)/80,
                    "No dispatched sand " + input);
            int previous = tick == 700 ? 1 : 0;
            check(team.getProgress(external)==previous && team.getProgress(externalAccepted)==previous, "Premature glass");
            check(team.canStartTasks(startedJob.quest) == (previous > 0), "Incorrect STARTED gate");
            CompoundNBT stored = new CompoundNBT();
            cluster.writeToNBT(stored);
            check(stored.getString("questweft:processing_pattern").equals(patternKey.toString()), "Missing pattern key");
            if (tick == 540) {
                // Exercise native CPU NBT on an independent powered cluster. Exclude the
                // requester link so the copy cannot become a second live requester.
                stored.remove("link");
                restoreCpu.getCluster().readFromNBT(stored);
                CompoundNBT restored = new CompoundNBT();
                restoreCpu.getCluster().writeToNBT(restored);
                check(restored.getString("questweft:processing_pattern").equals(patternKey.toString()),
                        "Restored key missing");
                stored.remove("questweft:processing_pattern");
                restoreCpu.getCluster().readFromNBT(stored);
                restoreCpu.getCluster().writeToNBT(restored);
                check(!restored.contains("questweft:processing_pattern"), "Stale key on unkeyed job");
                System.out.println("AE_PATTERN_RESTORE active=true legacy=false");
                cluster.cancel();
                check(team.getProgress(external)==0 && team.getProgress(externalAccepted)==0, "Cancellation credit");
                System.out.println("AE_EXTERNAL dispatched=1 cancelled=true jobs=0 delivery=0");
            } else {
                cluster.injectItems(channel.createStack(new ItemStack(Items.GLASS)), appeng.api.config.Actionable.SIMULATE, source);
                check(team.getProgress(external)==previous && team.getProgress(externalAccepted)==previous, "Simulated credit");
                check(cluster.injectItems(channel.createStack(new ItemStack(Items.GLASS)), execute, source)==null,
                        "Manual supply refused");
                cluster.injectItems(channel.createStack(new ItemStack(Items.GLASS)), execute, source);
                check(team.getProgress(external)==previous+1 && team.getProgress(externalAccepted)==previous+1
                        && team.getProgress(externalManufactured)==0 && ae.getProgress(externalManufactured)==0
                        && ae.getProgress(external)==0 && ae.getProgress(externalAccepted)==0, "Manual glass attribution");
                check(team.canStartTasks(startedJob.quest) && !team.isCompleted(externalAccepted)
                        && team.getProgress(startedJob)==previous && ae.getProgress(startedJob)==0, "STARTED leakage");
                System.out.println("AE_PATTERN " + patternKey + " jobs=" + team.getProgress(matchedJob)
                        + " delivered=" + team.getProgress(matchedDelivery) + " wrong=" + team.getProgress(wrongJob));
                check(team.getProgress(matchedJob) == previous + 1 && team.getProgress(matchedDelivery) == previous + 1
                        && team.getProgress(wrongJob) == 0, "Pattern attribution");
                System.out.println("AE_STARTED prerequisite=" + team.getProgress(externalAccepted)
                        + "/128 dependent=" + team.getProgress(startedJob) + " parallel=" + team.getProgress(external));
                if (tick == 620) System.out.println("AE_EXTERNAL dispatched=2 manual=1 replay=0 jobs=1 delivery=1 assembly=0 other=0");
            }
        }
    }


    private static final TileEntity[] chestNetworks = new TileEntity[3];
    private static final TileEntity[] interfaces = new TileEntity[2];

    private static final TileEntity[] createViews = new TileEntity[2];

    static void largeInventory(ServerWorld level) throws Exception {
        // Keep the ordinary two-adapter run independent of optional mods.
        BlockPos tankBase = level.getSharedSpawnPos().above(124).north(9);
        if (net.minecraftforge.fml.ModList.get().isLoaded("create")) {
            if (tick == 1) {
                block(level, tankBase, "create:fluid_tank");
                block(level, tankBase.above(), "create:fluid_tank");
                createViews[0] = connect(level, tankBase.west(), Direction.EAST, true);
                createViews[1] = connect(level, tankBase.above().east(), Direction.WEST, true);
            } else if (tick == 310) {
                net.minecraftforge.fluids.capability.IFluidHandler lower = level.getBlockEntity(tankBase)
                        .getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, Direction.WEST).orElseThrow(AssertionError::new);
                net.minecraftforge.fluids.capability.IFluidHandler upper = level.getBlockEntity(tankBase.above())
                        .getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, Direction.EAST).orElseThrow(AssertionError::new);
                check(lower.fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE) == 500
                        && upper.getFluidInTank(0).getAmount() == 500, "Create shared tank");
            }
        }
        if (tick == 1) {
            BlockPos origin = level.getSharedSpawnPos().above(86).east(5);
            net.minecraft.block.BlockState chest = net.minecraft.block.Blocks.CHEST.defaultBlockState()
                    .setValue(net.minecraft.block.ChestBlock.FACING, Direction.NORTH);
            net.minecraft.block.BlockState left = chest.setValue(net.minecraft.block.ChestBlock.TYPE,
                    net.minecraft.state.properties.ChestType.LEFT);
            Direction side = net.minecraft.block.ChestBlock.getConnectedDirection(left);
            for (int i = 0; i < 2; i++) {
                BlockPos start = origin.above(i * 5);
                level.setBlockAndUpdate(start, left);
                level.setBlockAndUpdate(start.relative(side), chest.setValue(net.minecraft.block.ChestBlock.TYPE,
                        net.minecraft.state.properties.ChestType.RIGHT));
                ((net.minecraft.inventory.IInventory)level.getBlockEntity(start)).setItem(0, new ItemStack(Items.BREAD,32));
                chestNetworks[2*i] = connect(level, start.relative(side.getOpposite()), side, false);
                if (i == 0) chestNetworks[1] = connect(level, start.relative(side,2), side.getOpposite(), false);
            }
            for (int i = 0; i < 2; i++) {
                BlockPos pos = origin.above(10).east(i*5);
                block(level,pos,i == 0 ? "appliedenergistics2:interface" : "refinedstorage:interface");
                interfaces[i] = connect(level, pos.west(), Direction.EAST, false);
            }
        }
        if (tick != 310 && tick != 320) return;
        Class<?> links = Class.forName("dev.nstut.questweft.Bindings");
        java.lang.reflect.Method of = links.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
        java.lang.reflect.Method bind = links.getDeclaredMethod("bind", UUID.class, TileEntity.class);
        java.lang.reflect.Method add = links.getDeclaredMethod("add", UUID.class, TileEntity.class);
        of.setAccessible(true);
        bind.setAccessible(true);
        add.setAccessible(true);
        Object registry = of.invoke(null, level.getServer());
        TeamData linked = file.getData(new UUID(16, 70));
        int index = tick == 310 ? 1 : 2;
        check((boolean)bind.invoke(registry, linked.uuid, chestNetworks[0])
                && (boolean)add.invoke(registry, linked.uuid, chestNetworks[index]), "Double chest links");
        measure.invoke(stocks[0], linked, level.getServer());
        measure.invoke(targets, linked, level.getServer());
        java.lang.reflect.Field field = Class.forName("dev.nstut.questweft.MeasurementTask").getDeclaredField("probe");
        field.setAccessible(true);
        Metrics.Probe stock = (Metrics.Probe)field.get(stocks[0]);
        long left = stock.read(chestNetworks[0], "minecraft:bread");
        long right = stock.read(chestNetworks[index], "minecraft:bread");
        System.out.println("AE_CHEST tick=" + tick + " left=" + left + " right=" + right
                + " sum=" + linked.getProgress(stocks[0]) + " targets=" + linked.getProgress(targets));
        check(left == 32 && right == 32 && linked.getProgress(stocks[0]) == (index == 1 ? 0 : 64)
                && linked.getProgress(targets) == index, "Double chest overlap");
        if (tick == 320) {
            if (createViews[0] != null) {
                Metrics.Probe fluid = (Metrics.Probe)field.get(stocks[1]);
                for (TileEntity endpoint : createViews) {
                    Metrics.Result<Long> result = Metrics.inspect(() -> fluid.read(endpoint, "minecraft:water"));
                    check(result.value() < 0 && result.reason() == Metrics.Failure.STRUCTURE, "Shared tank stock");
                }
                System.out.println("AE_CREATE_TANK inserted=500 upper=500 lowerBus=unavailable upperBus=unavailable");
            }
            for (TileEntity endpoint : interfaces) {
                Metrics.Result<Long> result = Metrics.inspect(() -> stock.read(endpoint, "minecraft:bread"));
                check(result.value() < 0 && result.reason() == Metrics.Failure.STRUCTURE, "Network bridge stock");
            }
            System.out.println("AE_BRIDGE ae=unavailable rs=unavailable");
        }
    }

    private static final TileEntity[][] sources = new TileEntity[2][3];
    private static final Task[] stocks = new Task[2];
    private static final TeamData[] stockTeams = new TeamData[2];
    private static Task targets;

    static TileEntity connect(ServerWorld level, BlockPos pos, Direction face, boolean fluid) {
        TileEntity power = block(level, pos.above(), "appliedenergistics2:creative_energy_cell");
        appeng.api.definitions.IParts parts = appeng.core.Api.instance().definitions().parts();
        appeng.api.parts.IPartHost host = (appeng.api.parts.IPartHost)block(level, pos, "appliedenergistics2:cable_bus");
        host.addPart(parts.cableGlass().stack(appeng.api.util.AEColor.TRANSPARENT, 1),
                appeng.api.util.AEPartLocation.INTERNAL, null, net.minecraft.util.Hand.MAIN_HAND);
        host.addPart((fluid ? parts.fluidStorageBus() : parts.storageBus()).stack(1),
                appeng.api.util.AEPartLocation.fromFacing(face), null, net.minecraft.util.Hand.MAIN_HAND);
        return power;
    }

    // Two independent networks see opposite faces of one barrel. A third sees an identical private barrel.
    static void linkedSums(ServerWorld level) throws Exception {
        BlockPos shared = level.getSharedSpawnPos().above(48).east(5);
        if (tick == 1) {
            for (int k = 0; k < 2; k++) {
                BlockPos common = shared.above(k * 6);
                BlockPos separate = common.east(6);
                for (BlockPos pos : new BlockPos[]{common, separate}) {
                    if (k == 0) ((net.minecraft.inventory.IInventory)block(level, pos, "minecraft:barrel"))
                            .setItem(0, new ItemStack(Items.BREAD, 32));
                    else tank(level, pos).fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE);
                }
                sources[k][0] = connect(level, common.west(), Direction.EAST, k == 1);
                sources[k][1] = connect(level, common.east(), Direction.WEST, k == 1);
                sources[k][2] = connect(level, separate.west(), Direction.EAST, k == 1);
                stockTeams[k] = file.getData(new UUID(16, 60 + k));
                stocks[k] = sumTask(k == 0 ? "item_stock" : "fluid_stock", k == 0 ? "minecraft:bread" : "minecraft:water");
            }
            targets = sumTask("external_targets", "");
            file.refreshIDMap();
        }
        if (tick == 330) block(level, shared.above(), "appliedenergistics2:creative_energy_cell");
        if (tick == 410) level.removeBlock(shared.above(), false);
        if (tick != 240 && tick != 260 && tick != 280 && tick != 300 && tick != 390 && tick != 500) return;
        Class<?> links = Class.forName("dev.nstut.questweft.Bindings");
        java.lang.reflect.Method of = links.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
        java.lang.reflect.Method bind = links.getDeclaredMethod("bind", UUID.class, TileEntity.class);
        java.lang.reflect.Method add = links.getDeclaredMethod("add", UUID.class, TileEntity.class);
        of.setAccessible(true);
        bind.setAccessible(true);
        add.setAccessible(true);
        Object registry = of.invoke(null, level.getServer());
        for (int k = 0; k < 2; k++) {
            if (tick >= 390 && k == 1) continue;
            TileEntity[] group = sources[k];
            TeamData ownerTeam = stockTeams[k];
            if (tick <= 300) {
                int first = tick == 280 ? 1 : 0;
                int second = tick == 260 ? 2 : 1 - first;
                check((boolean)bind.invoke(registry, ownerTeam.uuid, group[first])
                        && (boolean)add.invoke(registry, ownerTeam.uuid, group[second])
                        && !(boolean)add.invoke(registry, rival.uuid, group[first]), "Link pair");
            }
            measure.invoke(stocks[k], ownerTeam, level.getServer());
            measure.invoke(stocks[k], rival, level.getServer());
            measure.invoke(targets, ownerTeam, level.getServer());
            java.lang.reflect.Field field = Class.forName("dev.nstut.questweft.MeasurementTask").getDeclaredField("probe");
            field.setAccessible(true);
            Metrics.MultiProbe probe = (Metrics.MultiProbe)field.get(stocks[k]);
            String filter = k == 0 ? "minecraft:bread" : "minecraft:water";
            long left = probe.read(group[0], filter), right = probe.read(group[1], filter);
            long sum = ownerTeam.getProgress(stocks[k]);
            long unique = ownerTeam.getProgress(targets);
            System.out.println("AE_SUM tick=" + tick + " filter=" + filter + " left=" + left + " right=" + right
                    + " sum=" + sum + " targets=" + unique + " rival=" + rival.getProgress(stocks[k]));
            long unit = k == 0 ? 32 : 500;
            if (tick == 390) {
                check(left < 0 && right < 0 && sum == 0 && unique == 1, "Merged duplicate");
            } else {
                check(left == unit && right == unit && sum == (tick == 260 ? unit * 2 : 0)
                        && unique == (tick == 260 ? 2 : 1), "Shared storage alias");
            }
            check(rival.getProgress(stocks[k]) == 0, "Rival stock");
        }
    }

    static Task sumTask(String kind, String filter) {
        Task task = TaskType.createTask(quest, "questweft_ae2:" + kind);
        task.id = file.newID();
        CompoundNBT tag = new CompoundNBT();
        tag.putString("filter", filter);
        tag.putString("scope", "LINKED");
        tag.putString("aggregation", "SUM");
        tag.putLong("threshold", 2048);
        task.readData(tag);
        task.onCreated();
        return task;
    }

    private static Task availability;
    private static TileEntity original;

    static void observeChunk(ServerWorld level) throws Exception {
        final int chunk = 100;
        BlockPos pos = new BlockPos(chunk * 16 + 6, 24, chunk * 16 + 6);
        if (tick == 250 || tick == 570) {
            level.setChunkForced(chunk, chunk, true);
            level.getChunk(chunk, chunk);
        }
        if (tick == 280) {
            original = block(level, pos, "appliedenergistics2:creative_energy_cell");
            block(level, pos.east(), "appliedenergistics2:drive");
            Class<?> links = Class.forName("dev.nstut.questweft.Bindings");
            java.lang.reflect.Method of = links.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
            java.lang.reflect.Method bind = links.getDeclaredMethod("bind", UUID.class, TileEntity.class);
            of.setAccessible(true);
            bind.setAccessible(true);
            check((boolean)bind.invoke(of.invoke(null, level.getServer()), observer.uuid, original), "Remote link");
            availability = TaskType.createTask(quest, "questweft_ae2:online");
            availability.id = file.newID();
            CompoundNBT tag = new CompoundNBT();
            tag.putLong("threshold", 1);
            tag.putInt("duration", 300);
            tag.putString("scope", "LINKED");
            availability.readData(tag);
            availability.onCreated();
            file.refreshIDMap();
        }
        if (tick >= 340 && tick <= 710) {
            measure.invoke(availability, observer, level.getServer());
            measure.invoke(availability, rival, level.getServer());
        }
        if (tick == 399 || tick == 560 || tick == 710) {
            boolean loaded = level.getChunkSource().getChunkNow(chunk, chunk) != null;
            long progress = observer.getProgress(availability);
            System.out.println("AE_CHUNK tick=" + tick + " loaded=" + loaded + " progress=" + progress
                    + " rival=" + rival.getProgress(availability));
            check(loaded == (tick != 560) && rival.getProgress(availability) == 0, "Chunk load state");
            check(tick == 560 ? progress == 0 : progress >= 40, "Chunk uptime");
            if (tick != 399) check(Metrics.identity(new ResourceLocation("questweft_ae2:online"), original) == null,
                    "Loaded a stale endpoint");
            if (tick == 710) check(level.getBlockEntity(pos) != original, "Expected newly loaded tile");
        }
        if (tick == 400 || tick == 710) level.setChunkForced(chunk, chunk, false);
    }

    private static BlockPos sharedTarget;
    private static TeamData observer, rival;
    private static Task uptime;
    private static java.lang.reflect.Method measure;

    // Exercise real Core sampling on every server tick for two deterministic teams.
    static void observeSharedTarget(ServerWorld level) throws Exception {
        if (tick == 100) {
            observer = file.getData(new UUID(16, 50));
            rival = file.getData(new UUID(16, 52));
            Class<?> links = Class.forName("dev.nstut.questweft.Bindings");
            java.lang.reflect.Method of = links.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
            java.lang.reflect.Method bind = links.getDeclaredMethod("bind", UUID.class, TileEntity.class);
            of.setAccessible(true);
            bind.setAccessible(true);
            Object registry = of.invoke(null, level.getServer());
            check((boolean)bind.invoke(registry, observer.uuid, extPower)
                    && !(boolean)bind.invoke(registry, rival.uuid, extPower), "External link ownership");
            uptime = TaskType.createTask(quest, "questweft_ae2:external_targets");
            uptime.id = file.newID();
            CompoundNBT tag = new CompoundNBT();
            tag.putLong("threshold", 1);
            tag.putInt("duration", 200);
            tag.putString("scope", "LINKED");
            uptime.readData(tag);
            uptime.onCreated();
            file.refreshIDMap();
            measure = uptime.getClass().getDeclaredMethod("measure", TeamData.class, net.minecraft.server.MinecraftServer.class);
            measure.setAccessible(true);
        }
        if (tick < 100 || tick > 225) return;
        measure.invoke(uptime, observer, level.getServer());
        measure.invoke(uptime, rival, level.getServer());
        if (tick == 139 || tick == 160 || tick == 225) {
            System.out.println("AE_UPTIME tick=" + tick + " progress=" + observer.getProgress(uptime)
                    + " rival=" + rival.getProgress(uptime));
            check(observer.getProgress(uptime) == (tick == 160 ? 0 : 40) && rival.getProgress(uptime) == 0,
                    "External uptime");
        }
    }

    // Both dedicated fixtures address the same barrel from different pairs of faces.
    static void externalTargets(ServerWorld level) throws Exception {
        if (tick == 1) {
            sharedTarget = level.getSharedSpawnPos().above(24).east(5);
            block(level, sharedTarget, "minecraft:barrel");
            extPower = block(level, sharedTarget.above(), "appliedenergistics2:creative_energy_cell");
            appeng.api.definitions.IParts parts = appeng.core.Api.instance().definitions().parts();
            for (Direction side : new Direction[]{Direction.WEST, Direction.EAST}) {
                BlockPos pos = sharedTarget.relative(side);
                block(level, pos.above(), "appliedenergistics2:creative_energy_cell");
                appeng.api.parts.IPartHost host = (appeng.api.parts.IPartHost)block(level,pos,"appliedenergistics2:cable_bus");
                host.addPart(parts.cableGlass().stack(appeng.api.util.AEColor.TRANSPARENT,1),
                        appeng.api.util.AEPartLocation.INTERNAL, null, net.minecraft.util.Hand.MAIN_HAND);
                host.addPart(parts.storageBus().stack(1),appeng.api.util.AEPartLocation.fromFacing(side.getOpposite()),
                        null,net.minecraft.util.Hand.MAIN_HAND);
            }
        }
        if (tick == 250) level.removeBlock(sharedTarget.above(),false);
        if (tick == 320) block(level,sharedTarget.above(),"appliedenergistics2:creative_energy_cell");
        if (tick == 305 || tick == 390) {
            ResourceLocation online = new ResourceLocation("questweft_ae2:online");
            Object left = Metrics.identity(online, level.getBlockEntity(sharedTarget.west().above()));
            Object right = Metrics.identity(online, level.getBlockEntity(sharedTarget.east().above()));
            check(left != null && right != null && (left == right) == (tick == 390), "Grid topology");
            check(Metrics.identity(online,extPower)==null, "Old endpoint resolved replacement");
            System.out.println("AE_TOPOLOGY tick="+tick+" joined="+(left==right)+" detached=unavailable");
        }
        if (tick == 140) level.removeBlock(sharedTarget, false);
        if (tick == 180) block(level, sharedTarget, "minecraft:barrel");
        if (tick == 100 || tick == 160 || tick == 210) {
            appeng.api.networking.IGrid grid = ((appeng.api.networking.IGridHost)extPower)
                    .getGridNode(appeng.api.util.AEPartLocation.INTERNAL).getGrid();
            int buses = 0;
            for (appeng.api.networking.IGridNode node : grid.getNodes())
                if (node.isActive() && node.getMachine() instanceof appeng.parts.misc.StorageBusPart) buses++;
            long targets = LegacyMetrics.externalTargets(grid);
            System.out.println("AE_TARGETS tick="+tick+" buses="+buses+" targets="+targets);
            if (tick == 100 || tick == 210) {
                java.lang.reflect.Field field = Class.forName("dev.nstut.questweft.MeasurementTask").getDeclaredField("probe");
                field.setAccessible(true);
                Metrics.Probe stock = (Metrics.Probe)field.get(TaskType.createTask(quest,"questweft_ae2:item_stock"));
                Metrics.Result<Long> result = Metrics.inspect(() -> stock.read(extPower,"minecraft:diamond"));
                check(result.value() < 0 && result.reason() == Metrics.Failure.STRUCTURE, "Aliased stock reading");
                System.out.println("AE_AMBIGUOUS tick="+tick+" item_stock=unavailable");
            }
            check(buses == 2 && targets == (tick == 160 ? 0 : 1), "AE alias");
        }
    }
    static TileEntity extPower;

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
        if (Boolean.getBoolean("questweft.verifyExample")) {
            externalTargets(level);
            observeSharedTarget(level);
            observeChunk(level);
            linkedSums(level);
            largeInventory(level);
        }
        if (tick == 90) checkCells();
        checkAeFaces();
        if (tick == 220) {
            BlockPos junction = faces.getTile().getBlockPos();
            sourceTank = tank(level, junction.above());
            sinkTank = tank(level, junction.below());
            appeng.api.definitions.IParts parts = appeng.core.Api.instance().definitions().parts();
            faces.addPart(parts.fluidImportBus().stack(1), appeng.api.util.AEPartLocation.UP, null,
                    net.minecraft.util.Hand.MAIN_HAND);
            faces.addPart(parts.fluidExportBus().stack(1), appeng.api.util.AEPartLocation.DOWN, null,
                    net.minecraft.util.Hand.MAIN_HAND);
            inFluid = (appeng.fluids.parts.FluidImportBusPart) faces.getPart(appeng.api.util.AEPartLocation.UP);
            outFluid = (appeng.fluids.parts.FluidExportBusPart) faces.getPart(appeng.api.util.AEPartLocation.DOWN);
            outFluid.getConfig().setFluidInSlot(0, appeng.fluids.util.AEFluidStack.fromFluidStack(
                    new FluidStack(Fluids.WATER, 1000)));
        }
        if (tick == 290) moveFluid(
                () -> { for (int i = 0; i < 64; i++) inFluid.tickingRequest(inFluid.getGridNode(), 10); },
                () -> { for (int i = 0; i < 64; i++) outFluid.tickingRequest(outFluid.getGridNode(), 10); });
        if (tick == 292 || tick == 312) {
            appeng.api.networking.IGrid grid = cpu.getProxy().getGrid();
            long in = Traffic.read(grid, inFluid.getClass()), out = Traffic.read(grid, outFluid.getClass());
            System.out.println("AE_FLUID tick=" + tick + " input=" + in + " output=" + out);
            check(in == (tick == 292 ? 1300 : 0) && in == out && Traffic.read(grid, inlet.getClass()) == 0,
                    "Fluid totals");
        }
        if (tick == 80) {
            check(push(level), "push");
            check(!push(level), "retry accepted");
        }
        process(level);
        processExternal(level);
        if (tick == 780) {
            check(cpu.getCluster().isBusy() && receiver.getItem(0).getCount() == 4, "Expected outstanding glass");
            BlockPos pos = cpu.getBlockPos();
            level.removeBlock(pos, false);
            block(level, pos, "appliedenergistics2:1k_crafting_storage");
            removedDrive = level.getBlockEntity(pos.south().west());
            level.removeBlock(pos.south().west(), false);

            // Remove a second assembler after it has taken inputs and before its next tick.
            BlockPos extra = assembler.getBlockPos().west(2);
            assembler = (MolecularAssemblerTileEntity)block(level, extra, "appliedenergistics2:molecular_assembler");
            bind(level, assembler);
        }
        if (tick == 815) {
            check(push(level), "Replacement dispatch");
            level.removeBlock(assembler.getBlockPos(), false);
            block(level, assembler.getBlockPos(), "appliedenergistics2:molecular_assembler");
        }
        if (tick == 880) {
            ResourceLocation online = new ResourceLocation("questweft_ae2:online");
            TileEntity replacement = level.getBlockEntity(cpu.getBlockPos());
            check(Metrics.identity(online, cpu) == null && Metrics.identity(online, assembler) == null
                    && Metrics.identity(online, removedDrive) == null && Metrics.identity(online, replacement) != null,
                    "Replacement endpoint identity");
            java.lang.reflect.Field field = Class.forName("dev.nstut.questweft.MeasurementTask").getDeclaredField("probe");
            field.setAccessible(true);
            Metrics.Probe cells = (Metrics.Probe)field.get(TaskType.createTask(quest, "questweft_ae2:cells"));
            check(cells.read(replacement, "") == 0 && team.getProgress(external) == 2
                    && team.getProgress(externalAccepted) == 2, "Replacement credit");
            System.out.println("AE_REPLACE cpuBusy=true pushed=true cells=0 jobs=2 accepted=2");

            check(ae.getProgress(assembly) == 1 && ae.getProgress(pushed) == 1, "AE counts");
            check(
                    team.getProgress(assembly) == 0 && team.getProgress(pushed) == 0,
                    "Other team credited");
            System.out.println("QUESTWEFT_AE2_16_OK");
            if (Boolean.getBoolean("questweft.verifyExample")) {
                verifyExample(0x0000000000A21611L, "completed_job", 1, team, ae);
                verifyExample(0x0000000000A21612L, "accepted_output", 3, team, ae);
            }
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

    static void checkCells() throws Exception {
        java.lang.reflect.Field field = Class.forName("dev.nstut.questweft.MeasurementTask").getDeclaredField("probe");
        field.setAccessible(true);
        String id = "appliedenergistics2:1k_storage_cell";
        for (String metric : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"}) {
            Metrics.Probe probe = (Metrics.Probe)field.get(TaskType.createTask(quest,"questweft_ae2:"+metric));
            for (String invalid : new String[]{"minecraft:stone","questweft:missing","BAD:ITEM",id+"{tier:"}) {
                Metrics.Result<Long> result = Metrics.inspect(() -> probe.read(cpu, invalid));
                check(result.value() < 0 && result.reason()==Metrics.Failure.FILTER, "Cell filter " + invalid);
            }
            if (metric.equals("cells")) {
                check(probe.read(cpu,id)==1 && probe.read(cpu,id+"{tier:1}")==1 && probe.read(cpu,id+"{tier:2}")==0,
                        "Cell NBT");
            }
        }
        System.out.println("AE_CELLS matched=1 mismatched=0 invalid=16");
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

    static void verifyExample(long id, String type, int count, TeamData owner, TeamData other) {
        Task loaded = file.getTask(id);
        check(loaded != null && loaded.getType().id.equals(new ResourceLocation(LegacyMetrics.ID, type)),
                "Missing imported task " + type);
        check(owner.getProgress(loaded) == count && owner.isCompleted(loaded)
                && other.getProgress(loaded) == 0, "Imported task credit " + type + " " + owner.getProgress(loaded));
        System.out.println("EXAMPLE " + loaded.getCodeString() + " " + type + " progress=" + count + " other=0");
    }

    static final class Tank extends net.minecraft.tileentity.BarrelTileEntity {
        final FluidTank fluid = new FluidTank(1000);
        final LazyOptional<FluidTank> access = LazyOptional.of(() -> fluid);

        @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction face) {
            if (cap == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) return access.cast();
            return super.getCapability(cap, face);
        }
    }

    static FluidTank sourceTank, sinkTank;
    static FluidTank tank(ServerWorld level, BlockPos pos) {
        block(level, pos, "minecraft:barrel");
        level.removeBlockEntity(pos);
        Tank holder = new Tank();
        level.setBlockEntity(pos, holder);
        return holder.fluid;
    }

    static void moveFluid(Runnable pull, Runnable send) {
        sourceTank.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        sinkTank.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        pull.run();
        check(sourceTank.isEmpty(), "Fluid import " + sourceTank.getFluidAmount());
        send.run();
        check(sinkTank.getFluidAmount() == 1000, "Full destination");
        sinkTank.drain(200, FluidAction.EXECUTE);
        send.run();
        check(sinkTank.getFluidAmount() == 1000, "Partial fluid export " + sinkTank.getFluidAmount());
        sinkTank.drain(1000, FluidAction.EXECUTE);
        send.run();
        check(sinkTank.getFluidAmount() == 800, "Retry fluid export " + sinkTank.getFluidAmount());
        sourceTank.fill(sinkTank.drain(300, FluidAction.EXECUTE), FluidAction.EXECUTE);
        pull.run();
        send.run();
        check(sinkTank.getFluidAmount() == 800 && sourceTank.isEmpty(), "Fluid circulation");
    }

    static appeng.fluids.parts.FluidImportBusPart inFluid;
    static appeng.fluids.parts.FluidExportBusPart outFluid;
    static Task accepted, prerequisite, dependent;
    static int acceptedCount, offeredCount;

    static final class Requester implements appeng.api.networking.crafting.ICraftingRequester {
        public appeng.api.networking.IGridNode getActionableNode() {
            return cpu.getGridNode(appeng.api.util.AEPartLocation.INTERNAL);
        }

        public com.google.common.collect.ImmutableSet<appeng.api.networking.crafting.ICraftingLink> getRequestedJobs() {
            return com.google.common.collect.ImmutableSet.of();
        }

        public appeng.api.storage.data.IAEItemStack injectCraftedItems(
                appeng.api.networking.crafting.ICraftingLink link, appeng.api.storage.data.IAEItemStack items,
                appeng.api.config.Actionable mode) {
            if (items.getDefinition().getItem() == Items.GLASS) return null;
            // Accept the first unit and the last two so the prerequisite finishes on delivery.
            int total = offeredCount + (int)items.getStackSize();
            int count = Math.min(1, total) + Math.max(0, total - 6) - acceptedCount;
            if (mode == appeng.api.config.Actionable.MODULATE) {
                offeredCount = total;
                acceptedCount += count;
                System.out.println("AE_DELIVERY offeredTotal=" + total + " accepted=" + count);
            }
            if (items.getStackSize() == count) return null;
            appeng.api.storage.data.IAEItemStack remainder = items.copy();
            remainder.decStackSize(count);
            return remainder;
        }

        public void jobStateChange(appeng.api.networking.crafting.ICraftingLink link) {}
    }
}
