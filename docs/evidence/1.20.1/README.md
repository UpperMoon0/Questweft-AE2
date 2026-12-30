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
* `adhoc_free` is the finite controllerless grid budget less used channels. `p2p_channels` sums channel use across linked active ME tunnel outputs. `wireless_clients` counts online players with a wireless terminal session and an active access point on the measured grid. `external_targets` counts distinct loaded block entity positions facing active storage buses.

## Ownership checks

An ME P2P output has a main node on the grid hosting the tunnel and another node on the grid it carries. Both nodes have the same part owner. The `p2p` and `p2p_channels` probes now require the exact main node before taking a reading. The test connects an input and output on one cable network, with a separate energy cell and drive on the carried network. It selects the output by the same native flag that AE2 sets when linking, then assigns both frequencies through AE2’s P2P service.

In AE2 15.4.12, `CraftingCpuLogic.insert` calls `CraftingLink.insert` and decrements `remainingAmount` by the **offered** amount. The requester may accept less. A final offer therefore shares the link operation token with the completion callback. Earlier offers get distinct tokens so two real transfers in one tick can count independently. Assembler operations, their requested subset and their produced item units likewise share a token per craft. The task graph checks a delivery prerequisite, a dependent root completion and a separate root objective that was already open.

## Observed results

The regular build passed 16 tests and the release jar contained no acceptance classes. The fresh GameTest server passed its required scenario. Native item and fluid buses moved three items and 1,000 mB each way through full, partial, retry and circulation checks. Cancellation scored zero. Three manual item orders delivered two items. The first accepted delivery unlocked a dependent CPU task which stayed at zero until the next order, while an open CPU task advanced from two to three. Two offers in the same tick completed a single 1,000 mB order with 250 mB actually accepted. Only the CPU team got the fluid job. The assembler team manufactured eight sticks.

The P2P host grid measured one output and one carried channel. The carried grid measured zero for both. Splitting, reconnecting and removing a drive produced cell counts 3, 2, 3, 2 with interrupted linked uptime. Two buses shared one external barrel and counted zero targets on removal.

This run did not exercise a live wireless client, simultaneous proxies across different mods, chunk unload, a process restart during a job or replacement of a busy CPU or assembler.
