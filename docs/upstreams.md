# Questweft AE2 compatibility

This matrix tracks reviewed upstream source and binary availability. An upstream release alone does not establish Questweft support. The 1.20.1 and 1.21.1 adapters use different binaries. No runtime compatibility is claimed beyond game testing.

| Minecraft | Loader | Upstream tag and artifact | Questweft status |
|---|---|---|---|
| 1.12.2 | Forge | [rv6.stable.7](https://github.com/AppliedEnergistics/Applied-Energistics-2/tree/c483bd17f50957ac25e9af3b71a82845086ffe35) · [CurseForge 2747063](https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2/files/2747063) | [Experimental adapter](../forge-1.12.2/README.md), [dedicated chest and tunnel checks](evidence/1.12.2/traffic.md) |
| 1.16.5 | Forge | [v8.4.7](https://github.com/AppliedEnergistics/Applied-Energistics-2/tree/b45c590639a0ed0e6dd2cd60a3263b4546cd53c5) · [appeng:appliedenergistics2:8.4.7](https://modmaven.dev/appeng/appliedenergistics2/8.4.7/appliedenergistics2-8.4.7.jar) | [Experimental adapter](../forge-1.16.5/README.md), native editor processing fields round-tripped, [integrated factory scenario](../forge-1.16.5/README.md#integrated-factory-test) passed in a combined development client |
| 1.20.1 | Forge | [forge/v15.4.12](https://github.com/AppliedEnergistics/Applied-Energistics-2/tree/5a544ce4aa4d51a1e92a21d316bb89c4a5f4a75a) · [QRpVsqDI](https://modrinth.com/mod/ae2/version/QRpVsqDI) | [Forge target](../forge-1.20.1/README.md), Gradle build, unit tests, two-network and multistage CPU GameTests passed |
| 1.21.1 | NeoForge | [neoforge/v19.2.20](https://github.com/AppliedEnergistics/Applied-Energistics-2/tree/ef54477d756dca07800904777b3b4b1f400f4bcb) · [7Ac6mXbf](https://modrinth.com/mod/ae2/version/7Ac6mXbf) | Network lifecycle, dispatched assembler retry and multistage CPU tested |
| 26.1.2 | NeoForge | [v26.1.16-beta](https://github.com/AppliedEnergistics/Applied-Energistics-2/tree/4ea851c222e180dbd2ab30f47bf9c329a8813bd8) · [7Si4j5q4](https://modrinth.com/mod/ae2/version/7Si4j5q4), prerelease only | No build |

## AE2 source notes


Paths below are relative to src/main/java/appeng. References describe observable behavior, without importing source.

* **1.12.2 and 1.16.5** — me/Grid.java, me/GridNode.java and me/cache/{PathGridCache,EnergyGridCache,GridStorageCache,CraftingGridCache}.java expose class-indexed machine sets, node activation, controller state, getChannelsInUse, per-channel monitors and CPUs. Caches handle add/remove and split/join. The node's player ID belongs to AE2's ID system. Resolve it before comparing UUIDs and require authorized binding when attribution is unclear.
* **1.20.1, 1.21.1 and 26.1.2** — me/Grid.java fans node changes to services. api/networking/IGridNode.java checks power, boot and channel requirements for active nodes. me/service/{PathingService,EnergyService,StorageService,CraftingService}.java expose grid channels, controller state, inventory by AEKey, patterns and CPUs. getCachedInventory refreshes stale stacks, so share a read per grid and avoid retaining its mutable counter. getCpus filters inactive or destroyed clusters. Use a bound node for local used/max channels. GridNode tracks path bottlenecks and infinite-channel mode. Summing cable capacities double counts routes. Inspect me/service/P2PService.java by frequency, tunnel type and active endpoints. blockentity/networking/WirelessAccessPointBlockEntity.java separates client flags from server status and derives range from boosters.
* **Energy and capacity** — Both generations smooth drain exponentially in EnergyGridCache or EnergyService. getAvgPowerUsage measures an average in AE/t, unsuitable for exact cumulative consumption. Use cell byte accounting from me/storage/AbstractCellInventory.java or me/cells/BasicCellInventory.java. Modern bytes include per-type overhead plus rounded key-specific amounts. External storage and creative cells need separate categories.
* **Job completion** — me/cluster/implementations/CraftingCPUCluster.java in the legacy versions reduces finalOutput on actual input and calls completeJob at lines 425 and 390 respectively (method definitions). Modern crafting/execution/CraftingCpuLogic.java uses finishJob. Capture the success branch only, before clearing the job. Deduplicate by persisted CraftingLink.getCraftingID (String legacy, UUID modern). Modern insert caps amounts to waitingFor, ignores simulation for progress, and can finish even if the requester accepts no output. A completed job proves neither delivery nor that an external machine manufactured its inputs.
* **Verified assembly** — tile/crafting/TileMolecularAssembler.java:458 and MolecularAssemblerTileEntity.java:394, then blockentity/crafting/MolecularAssemblerBlockEntity.java have the output computation in the working tick. Capture plan identity before pushOut can clear it, emit only after actual input consumption. Preview calls and retries pushing the buffered output from slot nine do not qualify. Bind recipe-specific claims to verified recipe execution, and use separate machine evidence for external processing. ImportBusPart and ExportBusPart delegate transfers on modern versions. Count executed accepted quantities at the strategy boundary. Operation budgets scale by key and can round up.

### Checks against pinned binaries

The tests below inspect bytecode for the corresponding artifact above. Rerun them when changing a pin. A matching call site alone cannot verify live progress. Compare the [server results and editor captures](acceptance.md#editor-and-chapter-evidence) and the [Forge 1.12.2 disassembly procedure](evidence/1.12.2/topology.md).

| Target | Test | What it checks |
| --- | --- | --- |
| forge-1.12.2 | [CpuContractTest](../forge-1.12.2/src/test/java/dev/nstut/questweft/ae2/CpuContractTest.java) | Only `completeJob` marks the crafting link done. |
| forge-1.16.5 | [CpuContractTest](../forge-1.16.5/src/test/java/dev/nstut/questweft/ae2/CpuContractTest.java) | Only `completeJob` marks the crafting link done. |
| forge-1.20.1 | [CpuContractTest](../forge-1.20.1/src/test/java/dev/nstut/questweft/ae2/CpuContractTest.java) | Only `finishJob(boolean)` marks the crafting link done. |
| neoforge-1.21.1 | [CpuContractTest](../neoforge-1.21.1/src/test/java/dev/nstut/questweft/ae2/CpuContractTest.java) | Only `finishJob(boolean)` marks the crafting link done. |

### Adapter hook

The 19.2.20 molecular assembler bytecode calls CraftingEvent.fireAutoCraftingEvent before publishing output. Its event uses a fake player without the bound machine, so the mixin captures the encoded recipe at that invocation. It reports at AEItemKey.of after both remainder write sites. AssemblerContractTest checks those ordered calls against the pinned jar.

## NeoForge 1.21.1 acceptance

The combined dedicated-server fixture loaded Questweft and all four integrations. It placed a creative energy cell and an ME drive, bound the drive to an FTB team and measured at least two devices. Removing the drive cleared the recorded progress. This covers one topology and a single active team.

## Physical transfer acceptance

Use a disposable world and the pinned core. Run the Forge 1.16.5 client from its module with `../gradlew -PfactoryTest runClient`. On Forge 1.20.1 run `../gradlew -Pacceptance runGameTestServer` from its module. For NeoForge 1.21.1 run `./gradlew -Pacceptance :neoforge-1.21.1:runGameTestServer` at the repository root.

The world fixture connects an importer and exporter to separate barrels. The adapters execute their own transfer code under server control. The harness advances work calls directly to keep retries within one sample window. A full destination refuses two diamonds. A stack of 63 accepts one. Clearing that slot permits one retry. Moving that item through the input again produces gross counts of three in each direction. Removing both devices must clear their sampled traffic. Circulation is valid for transport objectives and proves nothing about manufacturing.

On Forge 1.20.1, a processing pattern sends iron to a barrel. The test removes the assembler and supplies the waiting emerald directly to the CPU. Simulation leaves the task unchanged. A requester that refuses the entire return still leaves one successful CPU job, including after a duplicate insert. Use `requested_assembly` for verified assembler work.

## Remaining acceptance scope

The 1.12.2 transfer hooks have binary contract coverage. The [dedicated server](evidence/1.12.2/traffic.md) also exercised real devices facing vanilla chests. In-session task restoration does not cover a process restart. Additional pack tests must cover chunk unload during active work, proxy exposure of one backing inventory across mods, uptime after topology changes and independent player synchronization.

## Network identity across versions

The 1.12.2 and 1.16.5 IGridNode interfaces expose getGrid and isActive, but require legacy grid host lookup and cache adapters. Forge 1.20.1 has GridHelper.getExposedNode and IGridNode.getGrid as in 1.21.1. The inspected 26.1.2 tag is a prerelease. Only 26.1.2 lacks an adapter here. See the [acceptance record](acceptance.md) for the four tested builds.

## Version-specific assembly and bus hooks

For rv6-stable-7 the Forge loading plugin snapshots the first occupied ingredient and the resolved `PatternHelper.standardRecipe` before the player crafting notification. It reports after the remainder loop, immediately before `AEItemStack.fromItemStack`. No registered recipe ID means an explicit recipe filter cannot pass. The bytecode test patches the pinned upstream class twice, verifies idempotence and analyzes the resulting stack frames with ASM. For 8.4.7 the Mixin uses the encoded pattern’s recipe ID and the analogous committed path in `MolecularAssemblerTileEntity`. Neither hook runs from the early output retry branch.

On 15.4.12 and 19.2.20, `StorageImportStrategy.transfer` probes network capacity before its second ME insertion. The hook reads the actual accepted amount on the modulating call. `StorageExportStrategy.transfer` returns the amount accepted by the destination after attempting overflow recovery. The bytecode tests check the two action modes in order for each strategy. A weakly keyed 21-slot ring per observed bus covers one open tick and twenty completed ticks. The sampled grid includes only its current active buses. A bus moved to a different grid starts a new window on its next transfer.

## Filtering drive cells

On Forge 1.12.2 and 1.16.5, the drive exposes handlers through `getCellArray`. A supported `ICellInventory` exposes the installed stack through `getItemStack`. The filter compares its registered item, so changing the stored contents leaves the selected type unchanged. Custom handlers without this inventory remain in the unfiltered count. On Forge 1.20.1, `DriveBlockEntity.getCellItem` reads the server slot. The adapter pairs it with the live `getOriginalCellInventory` from the same index. Byte counters require a basic inventory.

## Legacy bus movement

Forge 1.12.2 `PartImportBus` and 1.16.5 `ImportBusPart` both use `importStuff`. The powered insert may return a remainder to retry through `IMEMonitor.injectItems`. Each call contributes only its accepted difference. Returning a spill to the source contributes zero. The export hook covers `pushItemIntoTarget` at the actual `InventoryAdaptor.addItems` call, excluding fit checks and direct crafting pushes. The transformer tests validate the pinned 1.12.2 instruction sequence and stack types. The 1.16.5 contract checks redirect descriptors and invocation counts.

## Dispatched assembler work

On each of the four supported releases, `pushPattern` sets `forcePlan` when it accepts a dispatched pattern. The assembler persists this distinction with its saved plan. Capture the flag with the ingredient and recipe before `pushOut` and report after remainder slots are committed. The flag may already be clear at the reporting point. A CPU's final-output accounting can finish even if the requester accepts only a portion. CPU completion alone cannot establish production.

Run `./gradlew -Pacceptance :neoforge-1.21.1:runGameTestServer` from the root with the core available. The GameTest uses a powered molecular assembler, an actual iron nugget recipe and an FTB task with ingredient, result and recipe filters. It calls the standard dispatch method directly. A blocked craft gives the bound team one operation. Placing a chest later receives all nine nuggets without advancing the objective again. An unrelated team stays at zero. The test bypasses player UI and CPU job scheduling. Acceptance sources are excluded from normal packaging.

## Root job completion

The Forge rv6 and 8.4.7 clusters decrement `finalOutput` in the modulating insertion branch. `CraftingCPUCluster.completeJob` invokes `CraftingLink.markDone` before setting `isComplete`. The remaining quantity is already zero or negative, so the item filter uses the result definition. Cancellation clears the link separately. On 15.4.12 and 19.2.20, `CraftingCpuLogic.finishJob(true)` marks the link done before clearing its job. `finishJob(false)` cancels the link. Only the done call is instrumented. Both generations attribute the event to the cluster's machine action source, with the CPU link as the operation token. The binary tests locate the exact calls in the pinned dependencies.

A completed CPU may have accepted external returns for waiting resources. AE2 subtracts the waiting quantity even if the requester's inventory rejects some or all of it. Never use the CPU event to prove the origin or final location of items.

The 1.21.1 command and the [1.20.1 Forge test](../forge-1.20.1/README.md#multistage-crafting-test) run a CPU scenario on a powered ME network. It installs a cell, a 1K CPU, a pattern provider and a molecular assembler. A manual stick deposit and extraction must leave progress unchanged. AE2 calculates the two-stage plan from one log to four planks to eight sticks. The fixture cancels the first submission, resubmits, saves and reloads the executing CPU state through AE2's NBT methods, then waits for all eight sticks in storage. Only one stick job may count for the linked team, with no plank jobs and no progress for a second team. This covers live job serialization within one server session. A full server restart is a separate check.
