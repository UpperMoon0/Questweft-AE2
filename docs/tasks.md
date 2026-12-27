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
| Total | 26 | 26 | 26 | 26 |

Both 26.x releases have only prerelease AE2 pins in the reviewed matrix.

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

Bus traffic measures gross movement. A loop can satisfy that goal. Use assembler crafts for production. A busy CPU alone cannot prove completion.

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
