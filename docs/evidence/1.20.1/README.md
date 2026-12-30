# Applied Energistics 2 on Forge 1.20.1

## Reproduction

The fixture uses Applied Energistics 2 15.4.12 (QRpVsqDI), Minecraft 1.20.1, Forge 47.4.21, FTB Quests 2001.4.22, FTB Library 2001.2.13, FTB Teams 2001.3.2, Architectury 9.2.14 and Questweft 0.0.1. The adapter changes start from `44a7ad4`. Use the revision containing this report. The staged core for the final run had SHA-256 `d4a2a8951394061309cc1452a6903f1bcf8f8746772ba89249e4ba5ccf098007`.

Use JDK 17 and a fresh checkout beside Questweft. Run from this adapter’s root. The GameTest server uses a disposable world in `forge-1.20.1/build/run-gameTestServer`. Only write the EULA file if you have accepted the Minecraft EULA.

```bash
(cd ../Questweft && ./gradlew -p forge-1.20.1 --max-workers=2 build)
core=$(cd ../Questweft && python3 tools/forge-1.20.1/stage.py --core-only)
args=(-p forge-1.20.1 --max-workers=2 "-PquestweftMaven=$core")
./gradlew "${args[@]}" build
mkdir -p forge-1.20.1/build/run-gameTestServer
echo eula=true > forge-1.20.1/build/run-gameTestServer/eula.txt
./gradlew "${args[@]}" -Pacceptance -x downloadAssets test runGameTestServer
```

The fixture uses real mod blocks and server FTB tasks. A test-only capability attaches 1,000 mB Forge tanks to barrel faces. The barrels also retain their normal item inventories. The fixture advances the devices’ own work methods directly after network discovery. Flow counts accepted movements in the **last 20 completed game ticks**. A circulated resource contributes again when it crosses a face. A transfer does not prove production.

## Interpretation

* `completed_job` counts the root CPU transition, including externally supplied items. `assembled_items` counts the actual assembler output, while `assembly` still counts operations. `delivered_items` and `delivered_fluid` measure quantities returned as accepted by the requester. The CPU can mark the order done even after rejection.
* `fluid_jobs` counts one job per positive fluid completion. `completed_fluid` measures the requested mB of completed CPU orders. The processing filter identifies the unique root processing pattern from the accepted plan. Its ID is `questweft_ae2:pattern/<uuid>`, using the name UUID of the UTF-8 SNBT for the encoded pattern tag. Ambiguous roots have no pattern attribution. The ID is saved with the CPU. An external insertion is not evidence of an external machine recipe.
* `cells`, `cell_capacity`, `cell_used` and `cell_percent` accept an optional cell ID followed by an optional NBT subset, e.g. `ae2:item_storage_cell_1k{Factory:1b}`. Empty filters still aggregate every active drive. This port predates item data components.
* `adhoc_free` is the finite controllerless grid budget less used channels. `p2p_channels` sums channel use across linked active ME tunnel outputs. `wireless_clients` counts online players with a wireless terminal session and an active access point on the measured grid. `external_targets` counts loaded storage bus targets by visible backing storage.

## Ownership checks

An ME P2P output has a main node on the grid hosting the tunnel and another node on the grid it carries. Both nodes have the same part owner. The `p2p` and `p2p_channels` probes now require the exact main node before taking a reading. The test connects an input and output on one cable network, with a separate energy cell and drive on the carried network. It selects the output by the same native flag that AE2 sets when linking, then assigns both frequencies through AE2’s P2P service.

In AE2 15.4.12, `CraftingCpuLogic.insert` calls `CraftingLink.insert` and decrements `remainingAmount` by the **offered** amount. The requester may accept less. A final offer therefore shares the link operation token with the completion callback. Earlier offers get distinct tokens so two real transfers in one tick can count independently. Assembler operations, their requested subset and their produced item units likewise share a token per craft. The task graph checks a delivery prerequisite, a dependent root completion and a separate root objective that was already open.

## Observed results

The regular build passed 16 tests and the release jar contained no acceptance classes. The fresh GameTest server passed its required scenario. Native item and fluid buses moved three items and 1,000 mB each way through full, partial, retry and circulation checks. Cancellation scored zero. Three manual item orders delivered two items. The first accepted delivery unlocked a dependent CPU task which stayed at zero until the next order, while an open CPU task advanced from two to three. Two offers in the same tick completed a single 1,000 mB order with 250 mB actually accepted. Only the CPU team got the fluid job. The assembler team manufactured eight sticks.

The P2P host grid measured one output and one carried channel. The carried grid measured zero for both. Splitting, reconnecting and removing a drive produced cell counts 3, 2, 3, 2 with interrupted linked uptime. Two buses shared one external barrel and counted zero targets on removal.

An additional run replaced the CPU and assembler during a nested job while the CPU was waiting for planks. Neither replacement inherited the job. Both were rebound, the next job was cancelled, and a retry earned exactly one order after reloading the active CPU through NBT. The transport grid measured 25% peak cable utilization. The carried network with no cable reported unavailable. This is the highest ratio of channels used to capacity on any active cable, rounded down to a whole percent. Infinite channels also report unavailable.

The CPU reload took place inside the server process. The test did not exercise a live wireless client, simultaneous proxies across different mods, chunk unload or a process restart during a job.

[Earlier packaged restart evidence](https://github.com/UpperMoon0/Questweft/blob/53f3507cb18e7311e237add3accf038b7bd98a22/docs/evidence/1.20.1/factory/README.md) uses adapter revision `7935932`. The independent and shared-barrel runs resumed a busy order after both a clean stop and a forced exit following an explicit save. They finished with 64 sticks, one order credit and zero rival credit. Those binaries predate the changes here.

## Play the chapter

Use the matching client and server dependencies above. Back up the pack, stop the server and copy [weft_sawmill.snbt](examples/weft_sawmill.snbt) to `config/ftbquests/quests/chapters/` on the server. Keep the filename and check for ID collisions beginning with `5A200200000000`. Start the server and open FTB Quests. The three goals are independent team milestones and grant no rewards. Use a Questweft linker on each required block and verify the list with `/questweft links`. Keep linked blocks loaded.

Use a powered ME network with a crafting CPU, pattern provider, molecular assembler, item and fluid storage and enough free channels. Link the assembler for production and the crafting core for orders. Link both before requesting anything. Use a crafting pattern to turn an oak log into planks, then a second one to turn two planks into four sticks. Empty the network of sticks and planks, supply one log and request eight sticks. The assembler produces eight items while the CPU completes one root order.

For the water goal, encode an external pattern converting one gold ingot to 1,000 mB of water. Face the provider toward an empty inventory to receive the ingot. Supply the ingot, remove any stored water and request 1,000 mB. After dispatch, import water through a fluid import bus from a tank. A CPU completion can satisfy the goal even if a requester rejects delivery. The result does not certify a machine recipe.

For the import test, insert these commands before the GameTest invocation above in a new game directory.

```bash
chapters=forge-1.20.1/build/run-gameTestServer/config/ftbquests/quests/chapters
mkdir -p "$chapters"
cp docs/evidence/1.20.1/examples/weft_sawmill.snbt "$chapters/"
```

The imported chapter completed all three tasks. Separate teams owned the assembler and CPU in this fixture. The cell selector offered the installed 1k cell and excluded iron ingots. The utilization field rejected resource filters. The [captured results](acceptance.txt) include the regular build hash and the server log excerpts. The test uses the native FTB chapter loader and server-side team progress. It does not test the chapter layout on a graphical client.

## Invalid storage filters and zero goals

The selector and editor suggestions use AE2 15.4.12 `StorageCells.isCellHandled` on the item’s default stack. The drive uses the same API to recognize storage cells. The optional SNBT subset then narrows matches against installed stacks. Blank filters still aggregate all cells. A custom cell recognized only with special stack data may be unavailable by item ID.

Reproduce with the same build and chapter import commands above. The [additional server run](filters.txt) reads each registered task probe twice in one tick for iron ingots with and without tags, air, an unknown ID, an invalid ID and malformed SNBT. Each returns unavailable with the FILTER diagnostic. In FTB Quests, an iron ingot filter earns no progress under either an exact-zero or a maximum-zero goal. A valid but absent 4k medium satisfies both goals for installed count, usage and capacity. An absent medium has no finite utilization percentage and satisfies neither percentage goal.

## Order filters and tag validation

Use a core with `EditorRules.noInput` and `EditorRules.textFilter`. Five CPU and delivery tasks now discard unsupported input selectors on load. The submitted processing pattern remains usable through its stable pattern key. Assembly measurements retain both input and recipe filters. The editor and runtime validate the cell type and SNBT subset, including quoted text with literal @ characters. Filters have a limit of 512 characters and 16 nesting levels. Trailing syntax and malformed tags are rejected.

[Server excerpts and regular build hash](Multi01.txt) are from the same import procedure above with the matching core API.

## CPU dispatch and physical storage

Use `questweft_ae2:cpu_assembly` on the CPU to count molecular assembler operations proven to originate there. The GameTest measures two committed stick crafts on that CPU and zero for both the assembler team and a rival. The assembler team separately measures eight sticks. The CPU measures three crafts including the intermediate planks, unchanged by subsequent manual item and fluid deliveries. Interrupted and cancelled attempts do not add credit.

AE2 15.4.12 calls `ICraftingProvider.pushPattern` in `CraftingCpuLogic.executeCrafting`. A successful synchronous assembler push and provider return must agree on the same pattern instance. The receipt tracks the originating cluster's machine action source and live job link weakly, consumes once at craft time and shares the operation with assembler counters for the same owner. Separate receipts require two distinct, explicitly linked owners. A second fixture links both machines to one team and requires two stick crafts to advance a dependent CPU task once. Removed or inactive sources and cancelled links are excluded. An unobserved, delayed or saved-and-reconstructed push lacks this evidence and receives no CPU assembly credit. `CraftingCpuLogic.insert(AEKey, long, Actionable)` exposes no producer. Manually supplied outputs can complete CPU orders but cannot prove assembly.

The native server menu test uses an offline Forge fake player and a powered access point. It checks an idle terminal, an active host and a closed menu. The host performs the range check. The production metric only reads the host's existing access point.

The native test counts three mounts on two distinct block entities with independent Forge inventory wrappers over one shared container as one backing. An absent endpoint contributes nothing. A wrapper which exposes no underlying identity cannot prove an alias. This fixture uses test capabilities on real blocks, without a graphical client, a second storage mod or a process restart.

[Server excerpts and regular build hash](Mounted04.txt) are from the same import procedure above with the matching core API.
