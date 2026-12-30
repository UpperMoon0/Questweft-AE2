# AE2 orders and activity on NeoForge 1.21.1

Use Questweft 0.0.1 with the Processing.registerOutput API. Link the CPU for
[request tasks](examples/requests.snbt). Choose the condition that matches the quest.

* `completed_job` (item) and `completed_fluid_job` (fluid) each count one positive final CPU order on the successful link completion path. AE2 can finish even if the requester refuses the entire offer. Supplying the expected resources by hand also satisfies an external pattern. Neither proves a machine recipe.
* `delivered_item` and `delivered_fluid` count the actual amount returned by the link's modulated insert, in items and mB. This measures requester acceptance. Standalone output sent back to grid storage is outside this counter. Later cancellation cannot undo a committed partial delivery.
* Use `requested_assembly` for molecular assembler work. An external processing pattern alone cannot identify a machine or prove manufacturing.

Use an active grid endpoint for these unfiltered readings.

* `imported_fluid` and `exported_fluid` count gross mB on active buses over the previous 20 complete ticks. Circulation counts again. Item counts are independent.
* `peak_channel_percent` returns the highest whole percent used on an active cable. No active cable or infinite channels makes this reading unavailable.
* `p2p_channels` sums outer node channel counts on active linked ME tunnel outputs on the transport grid. A route can traverse multiple tunnels.
* `wireless_users` counts players with connected wireless terminal menus on this grid.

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
