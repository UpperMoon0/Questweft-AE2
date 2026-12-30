# Questweft AE2 task matrix

Each column represents one loader build. See [dependency pins and testing status](upstreams.md) for release details. The [task reference](../README.md#task-reference) lists units and thresholds.

| Tasks | Forge 1.12.2 | Forge 1.16.5 | Forge 1.20.1 | NeoForge 1.21.1 |
| --- | --- | --- | --- | --- |
| `online`, `controller`, `devices`, `channels`, `local_channels` | Yes | Yes | Yes | Yes |
| `wireless`, `p2p`, `importers`, `exporters` | Yes | Yes | Yes | Yes |
| `item_stock`, `fluid_stock`, `patterns` | Yes | Yes | Yes | Yes |
| `cells`, `cell_capacity`, `cell_used`, `cell_percent` | Yes | Yes | Yes | Yes |
| `power`, `power_capacity`, `consumption` | Yes | Yes | Yes | Yes |
| `cpu_count`, `cpu_bytes`, `coprocessors`, `jobs`, `assembly` | Yes | Yes | Yes | Yes |
| `imported_items`, `exported_items` | Yes | Yes | Yes | Yes |
| `requested_assembly`, `completed_job` | Yes | Yes | Yes | Yes |
| `completed_fluid_job`, `delivered_item` | No | No | No | Yes |
| `delivered_fluid` | No | No | Yes | Yes |
| `imported_fluid`, `exported_fluid` | Yes | No | Yes | Yes |
| `fluid_jobs`, `completed_fluid`, `assembled_items`, `delivered_items` | No | No | Yes | No |
| `adhoc_free` | No | No | Yes | No |
| `wireless_clients` | Yes | No | Yes | No |
| `external_targets` | Yes | Yes | Yes | No |
| `peak_channel_percent` | No | No | Yes | Yes |
| `p2p_channels` | No | Yes | Yes | Yes |
| `wireless_users` | No | Yes | No | Yes |
| `imported_fluids`, `exported_fluids`, `accepted_output`, `channel_peak` | No | Yes | No | No |
| `peak_channel_use`, `least_free_channels` | Yes | No | No | No |
| Total | 34 | 35 | 40 | 36 |

On [Forge 1.20.1](evidence/1.20.1/README.md), link the CPU for orders and receipts. In the server trial one completed bucket of water scored one `fluid_jobs`, 1,000 mB of `completed_fluid` and only 250 mB of `delivered_fluid`. For an unambiguous external root, the processing filter can use `questweft_ae2:pattern/<uuid>`, derived from the encoded pattern tag. A manually supplied result can qualify. To require manufactured units, link the molecular assembler and use `assembled_items` instead.

For `peak_channel_percent` on Forge 1.20.1, link an active endpoint and leave the filter empty. The busiest active cable determines the percentage, rounded down. The trial read 25% on the carrier grid. Infinite channels and grids without active cables give no reading.

On [Forge 1.12.2](../forge-1.12.2/README.md#cable-bottlenecks), link a live endpoint and leave the filter empty. A standard cable using two of eight channels reads 25% and has six spare. The highest utilization and fewest free channels may come from different cables. Both readings are unavailable without a qualifying cable or with channels disabled. A low load does not guarantee space along a route. For `p2p`, the [paired-grid trial](evidence/1.12.2/traffic.md#me-tunnel-ownership) counts each linked output on its carrier grid only.

On [Forge 1.12.2](evidence/1.12.2/topology.md#physical-fluid-trial), use `imported_fluid` and `exported_fluid` with no filter. The trailing 20 completed ticks measure gross mB. A full receiver accepted zero. Freeing 125 mB twice allowed 250 mB to leave. Recirculating 125 mB raised each transfer total to 375 mB over the trial.

For Forge 1.16.5 `external_targets`, link a grid endpoint and leave the filter blank. [Two storage buses facing one barrel](evidence/1.16.5/README.md#shared-barrel-and-medium-identity) measured one target, then zero after removal and one after replacement. The [wireless trial](evidence/1.16.5/wireless/README.md) measured one user with a terminal open and zero after it closed.

On [Forge 1.16.5](evidence/1.16.5/README.md), leave the fluid traffic filter empty. Import measures source drains and export measures accepted fills. The 20 completed ticks include recirculated fluid. The trial moved 1,000 mB and circulated another 300 mB, recording 1,300 mB in each direction. For Forge 1.20.1 and NeoForge use the singular IDs `imported_fluid` and `exported_fluid`.

See [NeoForge 1.21.1 request and network examples](../neoforge-1.21.1/NETWORK.md) for CPU delivery, active devices, tests and remaining gaps. A refused output can still finish the CPU job. Link the CPU and use `delivered_fluid` with output `minecraft:water` and count 1000 to require one bucket accepted by a requester.

Minecraft 26.1.2 has only a prerelease AE2 pin in the reviewed matrix.

## Editing and diagnosing a task

Start with the [stock workshop](../examples/README.md). Reopen the saved task and compare its fields against the [Core field checklist](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/migration.md#field-checklist). See the [client and server records](acceptance.md#editor-and-chapter-evidence) for coverage by version.

| Fields | Try this | If progress stalls |
| --- | --- | --- |
| `type`, task ID | Choose a supported row above and let FTB assign a unique ID. | Restore a missing adapter before saving. Changing the ID disconnects existing progress. |
| `scope`, `aggregation` | Use `LINKED` and `SUM` for stock across two networks. | Run `/questweft links`. Two endpoints on one network count its stock once. Keep both networks powered and loaded. |
| `filter`, `comparison`, `threshold` | Select `minecraft:iron_ingot` for item stock and `MINIMUM` 64. Maximum and minimum include equality. | Use a valid cell for capacity tasks. In the [Forge 1.20.1 zero tests](evidence/1.20.1/README.md#invalid-storage-filters-and-zero-goals), an invalid cell never passed. An absent valid type gave zero count, capacity and use, with no percentage. |
| `duration`, `grace` | Set 100 and 0 for five uninterrupted seconds at 20 TPS. Set duration 0 for one reading. | Grace pauses an observed miss. A missing reading breaks a streak immediately. |
| `count`, `output`, `input`, `recipe` | On NeoForge select one completed item order with count 1 and output `minecraft:stick`. | Use `assembly` or `requested_assembly` for recipe and first-input constraints. CPU orders and delivery tasks accept output only. |

## For players

Link an active ME drive or controller for network tasks. Use the particular cable or node for local channels, and the molecular assembler itself for crafts. Keep the linked chunk loaded and check power, channel allocation and boot state. If a multipart cable exposes different nodes, try a drive instead.

## For pack authors

To require four installed 1K item cells, select `cells`, minimum 4, and the version's item filter.

| Minecraft | Filter |
| --- | --- |
| 1.12.2 | `appliedenergistics2:storage_cell_1k` |
| 1.16.5 | `appliedenergistics2:1k_storage_cell` |
| 1.20.1 and 1.21.1 | `ae2:item_storage_cell_1k` |

Use the same filter for `cell_percent` with maximum 79 to keep those cells below 80% utilization. A large cell of another type cannot dilute their utilization. Zero matching capacity makes this reading unavailable. Leaving the filter empty includes all supported types. Legacy handlers that hide the cell stack count only in the unfiltered total.

On Forge 1.20.1 a cell item ID can include an SNBT subset. The [filter trial](evidence/1.20.1/README.md#order-filters-and-tag-validation) checks quoted text containing an @ sign, malformed tags and trailing syntax. Keep the filter within 512 characters and 16 levels of nesting. CPU order and delivery tasks discard unsupported input selectors. Assembly tasks can still use input and recipe filters.

On NeoForge 1.21.1 the [cell component example](../neoforge-1.21.1/examples/components.snbt) restricts a cell selection using vanilla component syntax. Plain cell IDs match any components. Invalid filters produce an unavailable reading, even at a zero threshold.

Bus traffic measures gross movement. A loop can satisfy that goal. Use assembler crafts for production. A busy CPU alone cannot prove completion.

## Count whole CPU jobs

For `completed_job`, link the CPU itself. A single crafting storage block is the simplest target. On a larger CPU the source is the crafting core AE2 selects. Use a linked scope covering its candidate blocks if the CPU may reform. Binding only an unrelated drive or an assembler cannot observe these completions.

Set output to `minecraft:stick`, leave input and recipe blank and set count to 3. Submit three separate requests for sticks. An order that makes planks and then crafts eight sticks counts once. Cancelling before completion, moving stock on an idle network and individual intermediate crafts add nothing. Item jobs are supported on all four builds. Fluid jobs are excluded from `completed_job`. Count fluid orders with `fluid_jobs` on Forge 1.20.1 or `completed_fluid_job` on NeoForge 1.21.1.

**What success means.** The task records AE2 marking the root item job done. The CPU can accept a matching external insertion while waiting, even if a machine did no work. AE2 can also finish when a requester rejects its output. This objective certifies the CPU state transition only. For manufacturing evidence use `requested_assembly` on the assembler. For a reserve use `item_stock`. Keep recipe and ingredient constraints on individual assembly tasks.

## Choose a crafting objective

Use `assembly` for every committed molecular assembler craft, including a pattern installed directly in the machine. Use `requested_assembly` when a provider or another integration must dispatch a pattern to the assembler. Both use the actual first occupied input, recipe ID and output filters.

Link the assembler and choose `requested_assembly` with input `minecraft:iron_ingot`, output `minecraft:iron_nugget` and count 10. In vanilla this requires ten operations and yields 90 nuggets. A blocked output still counts once after ingredient consumption. Moving the output later adds nothing. Nested crafts can qualify individually. Cancelling an upstream request cannot undo operations already committed or prove that the entire CPU job was delivered.

## Repeatable order example

1. In the native quest editor add `assembly`. Use output `minecraft:stick`, leave input and recipe blank, and choose the scope containing the machine.
2. Set 32 operations per batch, 3 batches and a 1,200 tick window. The order requires 96 committed operations within one rolling minute at 20 TPS. A four-stick recipe adds one operation. A burst qualifies. Set the window to zero for cumulative work. The updated core saves partial windows in the world. Server downtime pauses the clock.
3. Enable native repeatability where available and add a claimable reward. On 1.16.5 place this task alone in its quest, enable **Renew after team payout** and make every reward a team reward. Claim all rewards before the next order.
4. For an alternative milestone, use the core compound objective in a separate non-repeatable quest. Reference distinct task IDs and choose the required number of completed tasks. See [contracts and compound objectives](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/contracts.md).

Test with a fresh team. Confirm that manual deposits leave operation progress unchanged. Craft once, reload the quest editor, then verify the output filter and window. Check the saved settings again after restarting the server.

## Check a logistics line

Choose `imported_items` for items entering the network or `exported_items` for items accepted by adjacent destinations. Leave the filter empty. Set minimum 64 and duration 1,200 to require at least 64 items per trailing second for one minute at 20 TPS. Link one powered endpoint per network.

Each sample sums the previous 20 completed ticks from standard active devices. Simulations, rejected quantities, fluid transfers and manual deposits contribute zero. A removed or disconnected device stops contributing. History belongs to the device and network, and clears after server restart. The core's persisted operation windows apply separately to crafting orders.

For a controlled test, isolate one exporter, disable autocrafting, put 64 items in network storage and leave space for only 7 in its destination. After the transfer, the export reading should peak at 7 and fall to zero once the window passes. Filling the destination before the test should keep the reading at zero. A return loop can generate real traffic repeatedly, so reserve progression rewards for committed crafting operations if duplication of credit matters.

## Require both work and an order

The [paired task example](../examples/work-and-order.snbt) gives the task fields for a single quest on 1.21.1. In the native editor create both tasks, leave sequencing off and require both. Keep generated IDs unique when using snippets. Link the molecular assembler and the active CPU source. Encode one oak log into four planks, then two planks into four sticks. Request eight sticks from one log. Expect two requested stick assemblies and one completed stick job. Feeding the CPU externally can satisfy its order, but leaves the assembler requirement unmet.

Each task measures its own events. Work in a prior job can contribute to the operation count. These requirements cannot prove a shared transaction or an item's complete provenance.
