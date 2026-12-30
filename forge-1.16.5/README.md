# Questweft AE2 for Forge 1.16.5

Install the matching Questweft core, its FTB dependencies and appliedenergistics2 8.4.7. This adapter is experimental. Use a separate test world. With a staged core, run `../gradlew build -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1` from this directory.

The native tasks support team links and the core detection scopes. The following list covers common readings. See the [full task matrix](../docs/tasks.md) for all registered tasks.

- `questweft_ae2:online`
- `questweft_ae2:devices`
- `questweft_ae2:power`
- `questweft_ae2:power_capacity`
- `questweft_ae2:consumption`
- `questweft_ae2:cpu_count`
- `questweft_ae2:cpu_bytes`
- `questweft_ae2:coprocessors`
- `questweft_ae2:jobs`

## Stored resources

Use `item_stock` with `minecraft:iron_ingot` or `fluid_stock` with `minecraft:water`. Both require a filter. Match the default untagged variant, including any accessible external storage. The result measures available stock. Transfers can change this total. For a ten-minute reserve set minimum 10000 and duration 12000.

Smoothed drain uses milli-AE per tick. The power and capacity tasks use whole AE.


## Network infrastructure

Link a powered endpoint. Network readings count active devices. Shared readings use a per-tick cache for the same network and metric. An importer or exporter counts as installed infrastructure even while idle.

- `controller` requires an online, conflict-free controller. `channels` reads channels in use. `local_channels` checks the bound node's spare channel capacity. Disabled channels and non-carrying nodes have no spare-channel reading.
- `importers`, `exporters`, `wireless` and `p2p` measure active buses (including fluid buses), access points and linked tunnel outputs.
- Link the cable network powering the tunnels for `p2p` and `p2p_channels`. Only the output's main node counts. A second link to the grid carrying the payload cannot count that output again. The channel task measures usage on the external side of active linked ME outputs.
- `channel_peak` measures the busiest active carrying node in whole percent. A spare channel there does not establish an end-to-end route. `wireless_users` counts players with an open wireless terminal on the grid.
- `cells`, `cell_capacity`, `cell_used` and `cell_percent` aggregate active drives. Installed cells count item and fluid handlers. Capacity and usage use byte counters from supported cell inventories. Percentages round down and require positive capacity.
- `patterns` requires an output item ID, such as `minecraft:stick`. It queries crafting patterns for the default item variant.

## External storage

Use `external_targets` to count distinct loaded storage endpoints facing active storage buses. Two faces against one barrel count once. A missing block entity contributes zero. An endpoint can expose several inventories, and separate blocks can hide a shared remote store. This metric counts endpoints, so it cannot establish unique contents across remote inventories or across mods.

When two active storage buses expose the same loaded block entity for the same resource type, the corresponding stock objective reports an unavailable reading. The upstream cache has already combined the two views. This also applies to a SUM across independent networks connected to the same physical block. Questweft rejects the entire ambiguous total even when each network sees the block only once. Remove the redundant connection, select just one network, or use distinct storage blocks and wait for the network to refresh. For example, two independent networks viewing one barrel of 32 bread cannot satisfy a target of 64. Two separate barrels with 32 each can. The same rule protects fluid totals. The `external_targets` objective can count the shared endpoint exactly once.

Both halves of a loaded vanilla double chest share one identity. A missing or inconsistent partner makes the reading unavailable. Network stock cannot safely distinguish remote inventories reached through interfaces. The adapter therefore rejects active views of AE2 and Refined Storage interfaces, AE2 multipart cable hosts, Refined Storage external storage nodes and endpoints registered with Core's proxy resolver. For stock goals, connect directly to independent inventories or remove the bridge from the measured network. Third-party proxies without a registered resolver can hide shared contents. Avoid summing networks that use them.

## Restricting cell objectives

Leave the filter empty for all cells, select an installed cell item or type the ID followed by an NBT subset. For example, `appliedenergistics2:1k_storage_cell{tier:1}` requires a cell with an integer tag named `tier` set to one. This is an example custom tag. An ordinary untagged cell will not match it. A noncell, missing item, invalid SNBT or filter longer than 512 characters makes the reading unavailable.

## Assembler craft

Link a molecular assembler. Select `assembly` and set the output to `minecraft:stick`. One successful encoded recipe counts once even when it produces four items. The optional input matches the first occupied slot. The recipe matches the encoded recipe ID. Output retries do not count. Standalone patterns also qualify. Job delivery is a separate event.

For `completed_job`, link a single-block CPU or the crafting core and select the final item output. Leave input empty and keep recipe empty for all layouts. Each successful root job counts once, including jobs with several subcrafts. Matching external inputs can satisfy a waiting CPU. See the [job guide](../docs/tasks.md#count-whole-cpu-jobs) before choosing between CPU and assembler evidence.

For `accepted_output`, link the CPU and select the output item. A requester taking three of eight sticks earns three units. Returning the remaining five to storage adds no delivery credit. To require two separate operations, gate a job objective behind a delivery objective. If the terminal delivery completes the prerequisite, the newly opened job objective waits for the next job. A job objective already available at delivery can count that completion.

[Import the AE2 orders chapter](../docs/evidence/1.16.5/README.md#install-the-playable-chapter) for a playable example of the two measurements.

## Integrated factory test

From this directory run `../gradlew -PfactoryTest -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1 runClient` with the matching staged core. On a headless host run under Xvfb with `LIBGL_ALWAYS_SOFTWARE=1`. This opt-in profile creates a fresh disposable flat world, adds test-only quests and machines and exits on success. Require `QUESTWEFT_AE2_16_OK` in the log. Run a normal build without the profile to produce release jars.

The first powered molecular assembler receives a pushed recipe for nine iron nuggets. The output is blocked. A second request must be rejected, with exactly one assembly and one requested assembly recorded after retries.

The second network has a creative energy cell, one drive with a 1K cell, one 1K CPU, an ME interface and a molecular assembler. Two encoded patterns turn one oak log into four planks and then eight sticks. The requester accepts one stick on the first offer and two on the last. The test checks the five refused sticks in storage, removes them and submits another eight-stick job. The independent counter must advance twice and the previously locked counter once. Plank orders and rival progress stay at zero.

Use `requested_assembly` for the work and `completed_job` for the order. For a pack that requires both, add them as two required tasks with the same output filter. The CPU accepts externally supplied matching items. Two tasks establish two independent facts and cannot establish the provenance of a particular item.

See [physical transfer acceptance](../docs/upstreams.md#physical-transfer-acceptance) for the barrel setup, retry counts and remaining validation scope.

### Optional processing pattern

Hold an AE2 encoded processing pattern and run `/questweft ae-pattern`. Click the key to copy it, then paste the whole `questweft_ae2:pattern/<uuid>` into the recipe field of `completed_job` or `accepted_output`. Also set the requested output item. The key includes the pattern's full stack NBT in a stable order, so changing slots, types or names can change it. Copy the new key after editing a pattern.

The key identifies a single submitted processing pattern producing the requested item. If multiple patterns could be responsible, the task requires a new unambiguous job. A manual return can still fulfill that job. Use separate machine evidence for manufacturing. Older active jobs without a stored key qualify only when the recipe field is empty.
