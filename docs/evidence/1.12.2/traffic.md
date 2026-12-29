# AE2 on Forge 1.12.2

Tested the changes based on `7556f5f` with Questweft 0.0.1, Minecraft 1.12.2, Forge 14.23.5.2864, Zulu 8u514, AE2 rv6-stable-7 (2747063), FTBLib 5.4.7.2 (2985811), FTB Quests 1202.9.0.15 (3156637) and Item Filters 1.0.4.2 (3003364). [JAR hashes and server events](traffic.txt) identify the exact binaries. The module build passed 20 JVM tests.

## Reproduction

Use JDK 8 on PATH and an existing local Maven copy of the matching core. Prepare a disposable Forge server with its libraries, accepted EULA and pinned dependencies in `mods/` named `applied-energistics-2-223794.jar`, `ftb-library-237167.jar`, `ftb-quests-289412.jar` and `item-filters-309674.jar`. From this repository's root run

```bash
(cd forge-1.12.2 && bash gradlew --no-daemon --max-workers=1 -PquestweftMaven=file:///path/to/local/maven build)
bash tools/forge-1.12.2/run.sh /path/to/server /path/to/questweft-forge-1.12.2-0.0.1.jar
```

The [test mod](../../../tools/forge-1.12.2/TrafficTrial.java) runs only in a fresh, marked, offline loopback server on port 25589. It copies the [example chapter](../../../forge-1.12.2/examples/chapters) into a fresh configuration. FTB loads one quest. The fixture checks task type, duration, threshold and filter and invokes the loaded task's probe. Other readings use probes from registered task types. No player quest completion is asserted.

## Results

A creative energy cell connects an ME drive with a 1k item cell and two glass cables. Each cable carries a bus with three acceleration cards. The glass cable measurement returned 37% and five free channels, consistent with three of eight in use. The test queues the chunk for unload after tick 900 and explicitly reloads it from tick 920. It checks the old drive returns -1 (unavailable) while the new drive sees one exporter. At 1050 the fixture removes the entire exporter host with setBlockToAir and checks its physical absence. At +70 and +140 ticks the new drive reports zero exporters and zero outbound flow. It then removes the importer with IPartHost.removePart(WEST, false) and verifies both counts are zero 140 ticks later.

Real devices face vanilla chests on opposite sides. A full output accepted zero of nine diamonds. After placing 61 diamonds in one slot the chest accepted three more. An empty second slot allowed six on retry. Returning four from output to input generated four more transfers in each direction. Simulation alone did not increase measured flow. The final chest held 70 diamonds with zero in network stock. Exporter count returned to zero after removal.

Every committed item appears in the next 20 completed-tick windows. Summing each direction across the transfer phases gave 260 item-ticks, exactly 13 movements each way. Circulation is real traffic and does not prove production.

## Detached drive regression

An earlier [failed run](detached-endpoint.txt) kept a direct reference to the original drive. Seventy ticks after host removal the old grid reported six active devices including the exporter, even though its multipart hosts differed from the live tiles and the exporter position was empty. The old part tiles still reported isInvalid() false. [Shorter control runs](paired-transfer.txt) removed a single native part first and then the opposite host. Both directions reached zero. The extracts identify each test binary independently.

In rv6-stable-7, TileCableBus.invalidate and onChunkUnload call CableBusContainer.removeFromWorld. That lifecycle does not prove a caller's retained drive still belongs to the world. [LegacyMetrics.network](../../../forge-1.12.2/src/main/java/dev/nstut/questweft/ae2/LegacyMetrics.java) now requires a loaded position and the exact current tile before accessing the grid. The regression fixture also re-resolves both chests and the drive after reload, as a live binding would. Only the fixture initiates a chunk load. These probe checks do not establish that a stale value reached a player's quest.

## Scope

The cable check uses rv6 `GridNode.usedChannels()` and `GridFlags.DENSE_CAPACITY` on active `PartCable` nodes. Dense and mixed capacities were checked in arithmetic tests. This trial did not measure path-specific free channels, controller conflicts, P2P payloads, wireless sessions or fluid traffic.

The pinned `CraftingCPUCluster.finalOutput` is an `IAEItemStack`. [CpuCredit](../../../forge-1.12.2/src/main/java/dev/nstut/questweft/ae2/CpuCredit.java) observes link completion and never requires proof of requester acceptance. [CraftCredit](../../../forge-1.12.2/src/main/java/dev/nstut/questweft/ae2/CraftCredit.java) checks craftable plans and the assembler's recipe separately. A matching external insertion may finish a CPU job without proving manufacture. The existing hook does not establish fluid completion, external recipe provenance or requester delivery. Nested jobs, requester rejection, manual supply, cancellation, CPU and assembler replacement, cell upgrades and split/merge continuity remain unverified here.

See the [separate active-job restart and shared destination evidence](https://github.com/UpperMoon0/Questweft/blob/8e92c79/docs/evidence/1.12.2/storage.md) for the previous build. This run did not replay those jobs or test rival player bindings.

## ME tunnel ownership

Run the same command with a third argument of `p2p` for the [separate tunnel trial](../../../tools/forge-1.12.2/P2PTrial.java). The adapter build after the transfer run passed 21 JVM tests. The [before and after log](p2p.txt) records both hashes. The same test JAR, core and dependencies ran on two fresh saves. The first adapter was the one tested in the traffic run. It failed with one output on each grid. The revised adapter passed with one on the carrier, zero on the transported grid and zero after disconnecting the input.

The fixture installs an ME input and output, powers both sides, sets frequency 123 through the rv6 P2P cache and checks that two different active nodes refer to the same physical output. The internal node belongs to the carrier. The external-facing node belongs to the transported grid. A valid count requires the internal node and an active input on that carrier. This tests connectivity only. It does not measure transferred packets, channels inside a tunnel or player interaction with memory cards.

The assembler emits `assembly` and `requested_assembly` with the same captured operation object. [OperationIdentityTest](../../../forge-1.12.2/src/test/java/dev/nstut/questweft/ae2/OperationIdentityTest.java) checks both call sites. CPU completion uses a separate crafting link because a job may span multiple physical crafts.
