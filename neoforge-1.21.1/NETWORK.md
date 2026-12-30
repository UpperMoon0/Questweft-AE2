# AE2 orders and activity on NeoForge 1.21.1

Use Questweft 0.0.1 with the Processing.registerOutput API. Link the CPU for
[request tasks](examples/requests.snbt). Choose the condition that matches the quest.
Completed orders accept only output filters. Use assembly tasks when an input
or vanilla crafting recipe is relevant.

* `completed_job` (item) and `completed_fluid_job` (fluid) each count one positive final CPU order on the successful link completion path. AE2 can finish even if the requester refuses the entire offer. Supplying the expected resources by hand also satisfies an external pattern. Neither proves a machine recipe.
* `delivered_item` and `delivered_fluid` count the actual amount returned by the link's modulated insert, in items and mB. This measures requester acceptance. Standalone output sent back to grid storage is outside this counter. Later cancellation cannot undo a committed partial delivery.
* Use `requested_assembly` for molecular assembler work. An external processing pattern alone cannot identify a machine or prove manufacturing.

Use an active grid endpoint for these unfiltered readings.

* `imported_fluid` and `exported_fluid` count gross mB on active buses over the previous 20 complete ticks. Circulation counts again. Item counts are independent.
* `peak_channel_percent` returns the highest whole percent used on an active cable. No active cable or infinite channels makes this reading unavailable.
* `p2p_channels` sums outer node channel counts on active linked ME tunnel outputs on the transport grid. A route can traverse multiple tunnels.
* `wireless_users` counts players with connected wireless terminal menus on this grid.

## Matching mounted cells

Use the matching Questweft 0.0.1 build with StackFilter. Leave the cell filter empty
to include all installed cells. A populated filter must select an item handled by
AE2's storage cell registry. For example, stone gives an unavailable reading,
while a valid unmounted cell type can yield a zero count. The existing bare item
ID keeps matching every stack of that item. To restrict the [selection](examples/components.snbt),
append vanilla item components in the filter text. For example,
`ae2:item_storage_cell_1k[minecraft:enchantment_glint_override=true]` requires
a true glint override, and `ae2:item_storage_cell_1k[!minecraft:enchantment_glint_override]`
requires the component to be absent. An explicit false value differs from an
absent component. Unspecified components, including storage identity, are ignored.
The filter compares effective component values exactly. Use built-in registries,
at most 512 characters and at most 16 opening brackets, braces or parentheses.
Malformed filters and components requiring unavailable registry data are rejected.

AE2 19.2.20 reports measured energy draw through EnergyService.getAvgPowerUsage.
Its extraction path adds the amount returned to tickDrainPerTick. The service
smooths drain over time with a 1/40 update weight. The `consumption` task
multiplies this value by 1000 and truncates to whole milli-AE per tick.

## Verification

JDK 21, NeoForge 21.1.240, AE2 19.2.20, GuideME 21.1.1. From the repository root, set
`-PquestweftMaven` to a local repository containing the matching core and run
`bash gradlew --offline --max-workers=1 -Pacceptance :neoforge-1.21.1:runGameTestServer`.
All four required tests passed on a disposable server. The powered CPU dispatched iron
to a barrel for three encoded processing patterns. The fixture manually returned
products to the CPU with a controlled ICraftingRequester. It observed three
completions and 0/1 emerald, 1/2 gold ingots and 1000/1000 mB water delivered.
Simulation, repeated final returns and the second team gave no extra credit.
Barrel retry, partial transfer, circulation, removal, multistage assembly and
cancellation passed in the same run. Two accepted water inserts of 400 and 600 mB in one tick advanced both open
delivery and job tasks. The terminal insert unlocked a dependent quest and the
next task of an ordered quest. Both newly available tasks stayed at zero.

The fluid bus check used a real fluid cell, powered ME import/export buses and
test-only NeoForge FluidTank capabilities on adjacent blocks. It imported 1000 mB,
rejected a full destination, exported 250 mB and retained 750 mB with unchanged
item counters. A separate powered pair of ME P2P tunnels carried one channel to
a drive. The transport grid counted one linked output and one channel, while
the carried grid counted neither. This run did not exercise connected wireless
clients or a crash midway through a requester callback.

During the active multistage order the fixture replaced the molecular assembler
after restoring the CPU snapshot and before the next work tick. The order
finished once. A separate processing order dispatched its ingredient and waited
for an external return. Replacing the CPU at that point left the new CPU idle.
It refused the orphan return and both teams stayed at zero for that job.

Two separately powered drives started with 11 and 17 diamonds. Connecting the
grids yielded a common identity and 28 available diamonds. Removing the bridge
restored two identities and the original counts. Reconnecting restored 28.
Replacing the second drive left 11 diamonds and the detached entity no longer
resolved to a grid. This exercises native ME cells. External storage through
multiple mods, chunk eviction and arbitrary cell component filters remain outside
this test.

The component test mounted two 1k item cells on merged drives. Both contained
items, and only one had a glint override. The bare ID selected two cells, true
selected one, false selected none, and explicit absence selected one. The
editor rule rejected an unknown component and trailing text.
On the empty drive of the carried grid, a valid 1k item cell filter read zero
and stone read unavailable. The populated grid also returned a filter error
for stone.

## Physical storage through ME storage buses

Use the current Questweft 0.0.1 with ExternalStock and Metrics.externalTargets.
Link a powered grid endpoint and explicitly authorize the underlying storage for
the same team. AE2 exposes a configured inventory via
`StorageBusPart.mountInventories`. The adapter reads this view and the grid's
current inventory. For a positive reading on a grid with active storage buses,
the storage must also support a simulation of extracting that quantity.
A stale or non-extractable reading is unavailable. No transfer is executed.

A linked sum subtracts repeated views of a backing, including views through
different grids. `questweft:external_targets` counts physical storage entities
across participating integrations. The scan rejects conflicting quantities,
paired chests, unresolved network chains, unloaded or foreign storage and cycles.
A registered proxy must resolve to a single authorized, non-proxy block entity.
Third-party wrappers that conceal their backing need a StockIdentity resolver.

The [dedicated server trial](tools/shared-backing/README.md) attached three
independent ME grids and three RS networks to the same barrel. Each saw 17
diamonds. The owner saw 17 per adapter and one backing. The rival saw zero.
A withdrawal to five never credited more than five and probes left the stack
unchanged. Destruction and a real chunk unload broke uptime. Sampling for 40
ticks did not force the chunk to reload. Reconnection recovered the original
counts. See the [recorded checks](tools/shared-backing/results.txt).

## Isolated requester and assembler trial

NeoForge 21.1.240 with AE2 19.2.20 passed all four adapter GameTests. The
`cpu_completion` trial submitted a standalone nested order, verified eight
sticks in storage and zero requester delivery, then removed all eight.
For the second order it linked the replacement molecular assembler to the
CPU's team and inserted one oak log. No manual output was supplied during
that order. The exact recipe, input and output task recorded two
`minecraft:stick` operations using oak planks. The requester checked its
crafting link UUID on every committed callback and accepted all eight
sticks. The delivery task also recorded eight and the grid retained zero.
The other team received zero. Subsequent manual external returns left those
manufacturing and delivery counters unchanged.

Recorded on the isolated run:

```text
AE2 isolated order d2758faa-571f-4ecc-86bf-ad397b014ae5 recipe=minecraft:stick operations=2 accepted=8 grid=0
```

The UUID is generated by AE2. The test correlates one isolated order with its
machine and requester. The manufacturing callback carries the encoded recipe
and output. The later link callback carries the key and accepted amount.
A shared ME buffer does not preserve an individual stack's origin across those
callbacks. The adapter therefore retains distinct production and delivery
tasks. A concurrent manual insertion cannot establish a machine recipe.

### Live wireless client

[The offline TCP trial](tools/wireless/README.md) ran the 0.0.1 adapter
jars on NeoForge 21.1.240 with AE2 19.2.20 and RS 2.0.13. A single WeftA
client opened MEStorageScreen with a charged, linked terminal. FTB
`wireless_users` returned 0 before use, 1 during the open menu and 0 after
closing. It stayed at zero while the client used an RS grid. A second
team on an independent grid received no credit throughout. See the
[server and client excerpts and jar hashes](tools/wireless/results.txt).
The controls were automated in a development runtime.
