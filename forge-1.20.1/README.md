# Questweft AE2 for Forge 1.20.1

[Task matrix and play guide](../docs/tasks.md)

Install Questweft core 0.0.1 for Forge, its required FTB mods, Architectury, GuideME 20.1.7 and Applied Energistics 2 15.4.12. Use the Forge 47.4.21 target and matching loader artifacts on both sides.

The main task reference also applies here. Bind one loaded ME Drive, select the online network task, leave Filter blank and set threshold 1 and duration 12000 for ten minutes at 20 TPS. For iron stock, use item_stock with minecraft:iron_ingot, threshold 10000 and duration 0. Multiple linked anchors on one grid share one reading. Local channel availability remains per node.

The assembly task uses the first occupied crafting slot and the actual crafting recipe ID from the 15.4.12 pattern. A version-specific Mixin captures these before AE2 can clear the plan and records the operation after the remainder loop. This covers molecular assembler operations, including subcrafts. External processing jobs and imports cannot earn this credit. An ASM test checks the order of calls in the pinned dependency. Test newer AE2 versions against this contract before deploying them.

Build with JDK 17 and the parent wrapper from this directory. The core must already be published to the chosen Maven repository.

```sh
../gradlew build
../gradlew build -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1
```

## Verification

The Forge storage pack GameTest runs AE2 and Refined Storage together on the server. It powers two independent networks for each adapter, verifies that three linked anchors count as two networks, and removes the primary drive to check that stale progress clears. The test covers live network detection. The client editor needs a separate check.


## Item bus traffic

Link an active network endpoint. Set `imported_items` or `exported_items` to a minimum of 64, leave the filter empty and use 1200 ticks to require 64 items per rolling second for a minute at 20 TPS. The window covers the previous 20 completed ticks.

The measurement sums actual items accepted by standard storage bus transfer strategies for active import or export buses on the grid. It excludes simulations, refused quantities, direct crafting pushes, fluids and third-party strategies. A bus removed from the active network ceases to contribute. History is transient. Circular routing can satisfy a gross throughput goal. Use `assembly` when production must be verified.

For `completed_job`, link a single-block CPU or the crafting core and select the final item output. Leave input and recipe empty. Each successful root job counts once, including jobs with several subcrafts. Matching external inputs can satisfy a waiting CPU. See the [job guide](../docs/tasks.md#count-whole-cpu-jobs) before choosing between CPU and assembler evidence.

## Multistage crafting test

Run from this directory with JDK 17 and a published core. The acceptance profile excludes packaging.

```sh
../gradlew -Pacceptance runGameTestServer
```

The CPU fixture links a powered crafting core, installs two vanilla crafting patterns and requests eight sticks from one log. A cancelled request, a manual stock transfer, an intermediate plank operation and an unrelated team must add zero jobs. It saves and reloads the active CPU through AE2 NBT before checking the final request and storage.

See [physical transfer acceptance](../docs/upstreams.md#physical-transfer-acceptance) for the barrel setup, retry counts and remaining validation scope.
