# Questweft AE2 for Forge 1.12.2

Install the matching Questweft core, its FTB dependencies and appliedenergistics2 rv6-stable-7. This adapter is experimental. Use a separate test world. Use JDK 8 and Gradle 5.6.4. With a staged core, run `./gradlew build -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1` from this directory.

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

Link active network endpoints with the Questweft Linker. For online status, leave the registry filter blank. Two endpoints on the same network contribute once. For an uptime quest use online, minimum 1 and 12000 ticks. Power measurements truncate to whole native units. Jobs measure current activity.

## Stored resources

Use `item_stock` with `minecraft:iron_ingot` or `fluid_stock` with `water`. Both require a filter. Match the default untagged variant, including any accessible external storage. The result measures available stock. Transfers can change this total. For a ten-minute reserve set minimum 10000 and duration 12000.

Smoothed drain uses milli-AE per tick. The power and capacity tasks use whole AE.

For ForgeGradle development launches, the build selects the official Forge 2864 Side enum and applies FTBLib's access rules. The normal mod jar includes neither the Forge enum nor dependency access rules.


## Network infrastructure

Link a powered endpoint. Network readings count active devices. Shared readings use a per-tick cache for the same network and metric. An importer or exporter counts as installed infrastructure even while idle.

- `controller` requires an online, conflict-free controller. `channels` reads channels in use. `local_channels` checks the bound node's spare channel capacity. Disabled channels and non-carrying nodes have no spare-channel reading.
- `importers`, `exporters`, `wireless` and `p2p` measure active buses (including fluid buses), access points and linked tunnel outputs.
- `cells`, `cell_capacity`, `cell_used` and `cell_percent` aggregate active drives. Installed cells count item and fluid handlers. Capacity and usage use byte counters from supported cell inventories. Percentages round down and require positive capacity.
- `patterns` requires an output item ID, such as `minecraft:stick`. It queries crafting patterns for the default item variant.

## Assembler craft

Link a molecular assembler. Select `assembly` and set the output to `minecraft:stick`. One successful encoded recipe counts once even when it produces four items. The optional input matches the first occupied slot. The recipe filter matches the registered recipe selected by AE2. Unregistered recipes cannot satisfy an explicit recipe filter. Output retries do not count. Standalone patterns also qualify. Job delivery is a separate event.

The distributed jar declares a Forge loading plugin for this version. The hook checks the expected upstream method before installing. An unknown method shape leaves crafting progress unavailable. The Gradle client and server tasks load the plugin explicitly.

For `completed_job`, link a single-block CPU or the crafting core and select the final item output. Leave input and recipe empty. Each successful root job counts once, including jobs with several subcrafts. Matching external inputs can satisfy a waiting CPU. See the [job guide](../docs/tasks.md#count-whole-cpu-jobs) before choosing between CPU and assembler evidence.

## Cable bottlenecks

Link an active endpoint such as a drive and leave the filter empty. `peak_channel_use` reads the largest current percentage on any active channel-carrying cable. Each cable's used channels are divided by its capacity (8 normal, 32 dense) and rounded down. `least_free_channels` returns the smallest spare count. The two extremes may occur on different cables. Both are unavailable with channels disabled or no qualifying cable. These readings describe the present network and do not guarantee channel availability along a particular route.

The [chapter](examples/chapters) asks for at least 25% on the busiest cable for 100 consecutive ticks. Link a drive on a network with two or more devices sharing a standard cable. In an isolated profile, copy the chapter folder `007a2001` to `config/ftbquests/normal/chapters/` while stopped. Add its ID to the existing `index.snbt` list. Reserve IDs `007a2001` through `007a2003` and keep the existing index entries. A fresh profile can use the supplied index. See the [server trial](../docs/evidence/1.12.2/traffic.md).

For `p2p`, link a device on the network that owns the tunnel frequency. Each active output with a live input on that network counts once. The ME tunnel's external node on the transported grid contributes zero. See the [paired-grid trial](../docs/evidence/1.12.2/traffic.md#me-tunnel-ownership).
