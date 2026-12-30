# Forge 1.16.5 storage acceptance

The [dedicated-server log](storage.log.txt) records the run alongside the [loaded mod hashes](mods.sha256). The two adapter jars in that list include disposable fixtures. Keep those jars away from production worlds. The normal build excludes the acceptance source set.

Tested the changes in this evidence commit against Forge module base `df1319e`. The regular Forge build and 18 tests passed, including the ASM checks of pinned call descriptors and counts.

## Results for issues 2 and 3

The 8.4.7 network planned eight sticks from a log through two crafting patterns. A real CPU called a test requester which accepted three sticks and refused five. The test found five in storage, one completed root job, three accepted units, zero intermediate jobs and zero cross-team delivery credit. The separate assembler check accepted one pattern, rejected a retry and counted one assembly plus one requested assembly. These events have different units.

| Objective | Meaning |
| --- | --- |
| `questweft_ae2:accepted_output` | Number of items accepted by the requester on the linked CPU. Optional item output filter. A simulated offer, refusal or missing requester contributes zero. External supply can satisfy a request. |
| `questweft_ae2:completed_job` | One completed root item job, even with refused output. |
| `questweft_ae2:assembly`, `requested_assembly` | Actual assembler operations, optionally restricted to pushed work. |
| `questweft_ae2:channel_peak` | Highest whole percent of channel capacity used by an active carrying node on the grid. A low value does not guarantee routability. |
| `questweft_ae2:p2p_channels` | Sum of channels on the external side of linked active ME tunnel outputs on the carrier grid. |
| `questweft_ae2:wireless_users` | Connected players with an open wireless terminal whose active access point belongs to this grid. |

The [8.4.7 crafting API](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/b45c590639a0ed0e6dd2cd60a3263b4546cd53c5/src/api/java/appeng/api/networking/crafting/ICraftingGrid.java#L53-L65) accepts an IAEItemStack target. The [requester callback](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/b45c590639a0ed0e6dd2cd60a3263b4546cd53c5/src/api/java/appeng/api/networking/crafting/ICraftingRequester.java#L41-L51) uses item stacks too. This version cannot verify fluid jobs through that API. The [CPU](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/b45c590639a0ed0e6dd2cd60a3263b4546cd53c5/src/main/java/appeng/me/cluster/implementations/CraftingCPUCluster.java#L279-L333) subtracts final output before calling its link. The [link](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/b45c590639a0ed0e6dd2cd60a3263b4546cd53c5/src/main/java/appeng/crafting/CraftingLink.java#L150-L159) returns the unaccepted remainder. No machine recipe is passed with that response. A processor outside AE2 needs separate machine-side evidence before claiming manufacturing.

The [live wireless session](wireless/README.md) used a separate client run. Remaining coverage includes hidden remote backing stores. See [prior restart and assembler recovery](https://github.com/UpperMoon0/Questweft/blob/8e92c79/docs/evidence/1.16.5/storage/assembler-recovery.md) for the interrupted dispatch case.

## P2P ownership and delivery eligibility

The [ME tunnel](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/b45c590639a0ed0e6dd2cd60a3263b4546cd53c5/src/main/java/appeng/parts/p2p/MEP2PTunnelPart.java#L62-L67) uses the same part as the machine behind two proxies. AE2 [skips the auxiliary node during registration](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/b45c590639a0ed0e6dd2cd60a3263b4546cd53c5/src/main/java/appeng/me/cache/P2PCache.java#L102-L117). Questweft checks that the scanned node is the output's own main node and that its active input is on the same grid. Both `p2p` and `p2p_channels` use that test. The external node supplies the channel reading only.

The [dedicated server fixture](../../../tools/forge-1.16.5/P2PProbe.java) places two ME tunnels on a glass cable. It sets output mode reflectively and pairs the tunnels through the AE2 frequency cache. The log lists carrier and payload values in that order. The `prior` column evaluates the former predicate over the same live nodes. At tick 200 the old values were 1/1 while the canonical output and channel counts were both 1/0. Switching the output to a different frequency yielded 0/0 at tick 300. Restoring its frequency brought both metrics back to 1/0 at tick 400.

When the CPU subtracts the last items, the delivery and job notifications use the same crafting link to identify one operation. Earlier deliveries use independent identities. The fixture starts with a job goal locked behind an accepted-output prerequisite and an independent job goal open. Two offers of four sticks reach the requester. It accepts one and then two. The terminal offer satisfies the three-stick prerequisite. At this point the dependent job is available at zero and the independent counter reads one. After removing five refused sticks from storage, the fixture submits another eight-stick job. The dependent counter must reach one and the independent counter two. Together the two jobs have six accepted units. The imported chapter has lower targets, so its counters stay capped at one and three.

## Cancellation and manual fulfillment

After both nested jobs the fixture places an empty barrel above the interface. Its encoded processing pattern requests glass from sand. It lets the CPU dispatch one sand, verifies the sand in the barrel and cancels the waiting job. The delivery and job counters remain zero. A second job dispatches another sand. Both inputs are still in the barrel when the fixture supplies glass manually through `CraftingCPUCluster.injectItems`. A simulated insertion earns nothing. The committed insertion and replay leave one delivery, one completed order, zero assembly credits and zero rival credit. The barrel performs no recipe. This test uses an artificial supplier to distinguish CPU fulfillment from actual work.

## Physical transfers

The active devices moved two diamonds into storage and encountered a full destination. After one slot became partially available they exported one diamond and retried the other. Circulating one diamond brought both gross totals to three. Removing the devices cleared the sampled totals.

The `questweft_ae2:imported_fluids` and `exported_fluids` objectives use mB across the last 20 completed ticks. Import counts executed source drains and export counts executed destination fills. The fixture mounted real devices against test barrel entities exposing Forge fluid tanks. It moved 1,000 mB of water, checked a full sink, opened 200 mB, accepted the remaining 800 mB on retry and circulated 300 mB. The observed totals were 1,300 mB in each direction at tick 292, zero at 312, with no item credit for fluid. Gross circulation is intentional.

## Install the playable chapter

With the server stopped, back up the pack configuration and world. Install the matching 1.16.5 core and adapter on both sides. Copy [0000000000A21600.snbt](../../../forge-1.16.5/examples/chapters/0000000000A21600.snbt) to `config/ftbquests/quests/chapters/`. Check for existing IDs before importing. Keep the 16-digit hexadecimal IDs quoted. A changed ID creates a different objective and existing team progress will remain on the old ID.

Craft a Quest Linker with a compass, iron ingot and redstone. Use it on your own crafting storage block in a single-block CPU and run `/questweft links`. The chapter uses `LINKED`, so any of your team's linked sources can contribute. Keep the machine loaded and powered and install the patterns described in the quest book. If progress stalls, check the loaded link, team ownership, actual job source and destination space. Removing a link stops new credit. Completed operations are cumulative and the example sets no rolling time window.

The [saved chapter](0000000000A21600.snbt) and [team ledger](00000000-0000-0010-0000-000000000006.snbt) came from the dedicated test with these exact chapter IDs. The test created its own deterministic team and drove requests using the upstream server API. It did not test every GUI step. The paired negative control team received zero progress.


## Shared barrel and medium identity

The two adapters share a barrel five blocks east and 24 above world spawn. AE2 storage buses face it from east and west. Refined Storage nodes face it from north and south. Both networks reported two active connections throughout. Each `external_targets` reading was one at tick 100, zero at 160 after removal and one at 210 after replacement. When both local item views pointed at that barrel the registered `item_stock` probe reported `STRUCTURE` unavailable, preventing a potentially doubled upstream cache from passing a goal. This covers direct loaded block entities. It does not establish identity across remote bridges.

Removing the central energy cell split the AE2 grid into two active grids. Replacing it rejoined them. Checks at ticks 305 and 390 rejected the detached tile both times. The item cell matched its integer tag and rejected a different value. Across all four cell objectives, stone, an unknown registry ID, malformed syntax and invalid SNBT all yielded `FILTER` unavailable.

After one cancellation and two manual glass returns, `ALL_STARTED` unlocked when delivery reached 1/128. At that point the parallel job had one credit and the new dependent had zero. The second return took those counters to 2/128, two and one. The other team earned zero.


## Linked recovery

An observer team bound a local network endpoint. A second team could not bind that same endpoint. Both teams sampled the registered `external_targets` goal through Core on every server tick from 100 to 225. The objective requires at least one target for 200 ticks. Its published progress was 40 at tick 139, zero at tick 160 with the barrel missing and 40 again at tick 225 after replacement. The rival remained at zero. Core publishes intermediate timed values in steps of 20 ticks.

### Processing attribution and machine replacement

The [pinned CPU submission path](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/b45c590639a0ed0e6dd2cd60a3263b4546cd53c5/src/main/java/appeng/me/cluster/implementations/CraftingCPUCluster.java#L817-L888) installs the plan and root output before returning a successful link. Questweft identifies a unique submitted producer for that output. The pattern command, matching order and delivery selectors used the same encoded layout. Two returns each earned one matching order and delivery. The wrong layout earned zero.

The [native CPU save and restore](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/b45c590639a0ed0e6dd2cd60a3263b4546cd53c5/src/main/java/appeng/me/cluster/implementations/CraftingCPUCluster.java#L1055-L1156) retained the stored key. The fixture loaded a copy of the waiting CPU's NBT on an isolated powered CPU without the requester link, then loaded a pre-key copy and checked that the old key cleared. This tests serialization independently of the earlier process restart.

The fixture replaced a busy CPU after its fourth sand dispatch, removed its drive and replaced another powered assembler immediately after a successful pattern push. Detached tiles remained unavailable. The new CPU was online, with zero visible cells. Totals stayed at two accepted glass items and two glass jobs. Neither replacement added an assembly. These tests establish attribution during interruption. They do not promise automatic upstream job resumption.

## Overlapping stock across networks

The fixture connects two independent networks to opposite faces of one barrel holding 32 bread. A third network faces a separate barrel holding 32. It repeats the setup with 500 mB of water per tank using Forge fluid handlers. Each team owns two links and samples actual FTB tasks using `LINKED` and `SUM` with an unfinished threshold of 2,048.

| Links | Bread progress | Water progress | Distinct endpoints |
| --- | ---: | ---: | ---: |
| Same backing, tick 240 | 0 | 0 | 1 |
| Separate backing, tick 260 | 64 | 1,000 | 2 |
| Shared backing, reverse links at 280 | 0 | 0 | 1 |
| Original order at 300 | 0 | 0 | 1 |

An ambiguous aggregate yields an unavailable reading and zero progress. It cannot satisfy a maximum or exact-zero test. Each independent probe still saw 32 bread or 500 mB. Rival link attempts failed and rival progress stayed at zero. Physical keys use world dimension and block position. The adapters cannot identify concealed shared inventories behind distinct remote endpoints.

Joining both item grids via a central power cell caused both direct readings to become unavailable at tick 390. Removing the bridge restored the independent readings at tick 500. Both situations left the ambiguous total unavailable.

The fixture separately linked an online goal to a powered network in a remote chunk, released its forced ticket and checked the chunk was absent. Progress reset to zero without loading the chunk. Restoring the ticket produced a new block entity and positive progress on the original link. The old entity stayed unavailable and the control team received zero.

## Double chests and storage bridges

At tick 310, two independent networks exposed opposite halves of one vanilla double chest. Its 32 bread were visible through each network. The linked sum was unavailable with zero progress and `external_targets` counted one. At 320 the team linked one end of each of two separate double chests. The same individual readings then gave 64 progress and two endpoints.

The fixture also placed active storage connections against actual AE2 and Refined Storage interfaces. Both stock probes returned `STRUCTURE` unavailable. These are direct interface tests. They do not simulate arbitrary third-party proxy code. The adapter rejects known network bridges without traversing them. A mod can still conceal common backing behind unrelated endpoints unless it registers a stock resolver.

## Reproduce

To verify the recorded results from this adapter root, run `python3 tools/forge-1.16.5/audit.py`.

Run from the adapter root. Use a Gradle-compatible JDK, a Java 8 toolchain, a local Maven repository with the matching core 0.0.1 and cached upstream dependencies.

~~~sh
work=$(mktemp -d)
python3 tools/forge-1.16.5/storage.py "$work/test"
bash gradlew -p "$work/test/forge-1.16.5" --max-workers=2 -Porg.gradle.java.installations.paths="$JAVA8" -PquestweftMaven="$localMaven" --offline reobfJar
~~~

The [staging tool](../../../tools/forge-1.16.5/storage.py) copies the module into a new directory, swaps the development-client launcher for a dedicated-server world tick subscriber and positions the fixture near spawn. See [LegacyFactoryTest](../../../forge-1.16.5/src/acceptance/java/dev/nstut/questweft/ae2/LegacyFactoryTest.java) for the tick sequence.

Repeat the same step in the sibling adapter and put both disposable adapter jars from their `test/forge-1.16.5/build/libs` directories on a fresh Forge 36.2.42 server with the dependencies listed in the hash file. Use a fresh disposable flat world, seed 1048576, view distance 3, spawn protection 0, structures disabled, offline mode and loopback only. Before the first boot, use Core’s `tools/forge-1.16.5/flat.py` function `seed_world(server / "world")` to write the native four-layer preset and set `level-type=default`. Copy both example chapters to the server as described above. Start with `-Dquestweft.verifyExample=true`, Java 8, two active processors, a 1,100 MiB heap and nogui. No player joins. The fixture uses distinct deterministic test teams. Require `P2P_CHECK PASS`, both `AE_DEPENDENCY` and `AE_EXTERNAL` pairs, all six `EXAMPLE` lines across the two adapters, `QUESTWEFT_AE2_16_OK` and `QUESTWEFT_REFINED_STORAGE_16_OK`, then issue `save-all flush` and `stop`. Do not reuse this world or distribute the instrumented jars.

[Shared ports and the installed Create tank test](shared-ports.md) document the additional conservative exclusions for external stock.
