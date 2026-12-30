# Questweft AE2

<img src="project-icon.png" alt="Questweft AE2" width="96" align="right">

Make an ME network part of the quest. Ask teams to keep a 64K crafting CPU online, route channels, or keep their drives below 80% utilization.

[Task matrix and play guide](docs/tasks.md) · [Version matrix and source review](docs/upstreams.md) · [Example tasks](examples/tasks.snbt) · [Changelog](CHANGELOG.md) · [Issues](https://github.com/UpperMoon0/Questweft-AE2/issues) · [NsTut Discord](https://discord.gg/4vD9WuT2As)


**0.0.1 development preview** · [Import a workshop chapter](examples/README.md) · [Core dependencies](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/compatibility.md) · [MIT license](LICENSE)

On Forge 1.20.1, [import the sawmill chapter](docs/evidence/1.20.1/README.md#play-the-chapter) to try three team goals for production, item orders and fluid orders.

[Editor captures and verified imports](docs/acceptance.md#editor-and-chapter-evidence) · [Field troubleshooting](docs/tasks.md#editing-and-diagnosing-a-task)

## Minecraft targets

The main guide describes NeoForge 1.21.1. Use the matching loader build on both sides. These experimental ports have separate dependency pins and task lists. Test on a copy of your world.

- [Forge 1.12.2](forge-1.12.2/README.md)
- [Forge 1.16.5](forge-1.16.5/README.md)
- [Forge 1.20.1](forge-1.20.1/README.md)

On 1.12.2 and 1.16.5 craft the linker with iron, a compass and redstone. On newer targets use copper in place of iron. A team can use a primary link, several links or an area of loaded machines. Claim discovery uses FTB Utilities on 1.12.2 and FTB Chunks on later versions. The core item stock task can also read one online member or combine team inventories.

## Choosing targets on NeoForge 1.21.1

Use a **Quest Linker** on a team machine and check `/questweft links`. Craft it with a compass, copper ingot and redstone dust. Select **Primary link** for one endpoint or **All team links** to include multiple devices. Radius, area, dimension and FTB Chunks scopes support automatic team attribution. See the [scope guide](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/scopes.md) for ownership, aggregation and loaded chunk requirements. The operator command `bind` replaces all team links. Use `add` to preserve existing links.

## Installation

See the [Forge 1.20.1 adapter](forge-1.20.1/README.md) for Java 17 builds, pins and measurement differences.

This development target uses Minecraft 1.21.1, Java 21 and NeoForge 21.1.240. Install the same mods on server and clients.

- [Questweft](https://github.com/UpperMoon0/Questweft) 0.0.1 and this integration
- Applied Energistics 2 19.2.20 and GuideME 21.1.1
- FTB Quests 2101.1.42, FTB Library 2101.1.41, FTB Teams 2101.1.12 and Architectury API 13.0.11

## Authoring

1. As an operator, run `/questweft bind Alex 120 64 -40` in the network's dimension. Substitute a team member and the coordinates of an active ME drive or controller with a single exposed node. Binding replaces the team's previous target. Use `/questweft unbind Alex` to clear it.
2. In the FTB Quests editor, add an **AE2** task. Choose a minimum, maximum or exact threshold and duration in server ticks. Zero duration requires a single matching reading.
3. For **Stored items**, set the filter to `minecraft:iron_ingot`, minimum to 10,000 and duration to 1,200 ticks for one minute at 20 TPS. Set **Largest crafting CPU** to 65,536 bytes for 12,000 ticks to require a single 64K CPU for ten minutes.

[Example task data](examples/tasks.snbt) shows the serialized fields for both tasks. If editing quest files offline, merge the task objects into a quest's tasks list and assign unique IDs.

## Linked targets

For a network-wide task with linked targets and sum aggregation, each active ME grid contributes once. Binding two blocks on a network holding 5,000 ingots still measures 5,000. A separate network holding 1,000 more brings the total to 6,000. Identity follows the live network object at each sample, so a split can produce two readings and a merge collapses them into one.

Free channels on bound node uses each block separately. Cell totals cover all active drives on the grid, so they count once per grid. Crafting events count individual committed operations separately from these snapshots.

## Task reference

Use the namespace `questweft_ae2`. Item stock and patterns require a registered item ID. Fluid stock requires a fluid ID such as `minecraft:water`. These keys match default components. All other filters may stay empty except where noted.

| Task ID | Measurement |
|---|---|
| `requested_assembly` | Pushed molecular assembler crafts |
| `completed_job` | Finished item CPU jobs |
| `completed_fluid_job` | Finished fluid CPU jobs |
| `delivered_item` | Items accepted by the requester |
| `delivered_fluid` | Fluid accepted by the requester (mB) |
| `imported_fluid` | Fluid imported in the previous 20 ticks (mB) |
| `exported_fluid` | Fluid exported in the previous 20 ticks (mB) |
| `peak_channel_percent` | Highest active cable utilization (%) |
| `p2p_channels` | Channels on linked ME tunnel output nodes |
| `wireless_users` | Players using connected wireless terminal menus |
| `assembly` | Completed molecular assembler operations |
| `online` | ME network online |
| `controller` | Formed ME controller |
| `channels` | Channels used |
| `peak_channel_use` | Highest active cable utilization on 1.12.2 (%) |
| `least_free_channels` | Fewest spare channels on an active cable on 1.12.2 |
| `local_channels` | Free channels on bound node |
| `devices` | Active ME nodes |
| `cpu_count` | Active crafting CPUs |
| `cpu_bytes` | Largest crafting CPU (bytes) |
| `coprocessors` | Total crafting co-processors |
| `jobs` | Busy crafting CPUs |
| `item_stock` | Stored items |
| `fluid_stock` | Stored fluid (mB) |
| `patterns` | Patterns for item |
| `cells` | Installed ME cells |
| `cell_capacity` | Basic cell capacity (bytes) |
| `cell_used` | Used basic cell bytes |
| `cell_percent` | Basic cell utilization (%) |
| `power` | Stored power (AE) |
| `power_capacity` | Power capacity (AE) |
| `consumption` | Smoothed drain (milli-AE/t) |
| `wireless` | Active wireless access points |
| `p2p` | Linked P2P outputs |
| `importers` | Active import buses |
| `exporters` | Active export buses |
| `imported_items` | Items imported during the previous 20 ticks |
| `exported_items` | Items exported during the previous 20 ticks |

Bind an active drive to measure all active ME drives on the grid. Leave the filter blank for all types or enter a cell item ID such as `ae2:item_storage_cell_1k` to restrict counts, byte totals and utilization. On NeoForge 1.21.1 a [component filter](neoforge-1.21.1/NETWORK.md#matching-mounted-cells) can narrow that selection. An explicit false value differs from an absent component. Cell count includes installed cells with a live handler. Byte totals include only basic cells and account for per-type overhead. CPU bytes refer to the largest individual active CPU. Co-processors are summed across active CPUs. P2P counts active outputs with active matching inputs. Use `local_channels` for the bound node. On Forge 1.12.2 the [cable chapter](forge-1.12.2/README.md#cable-bottlenecks) measures the whole grid. Link a device on the carrier grid for tunnel outputs. Infinite channel mode disables cable capacity readings. Power and smoothed average drain truncate fractional units.

Percentages round down. Zero capacity has no utilization. Network stock includes exposed external storage. Bus, importer, exporter and wireless counts describe active infrastructure. A running job can stall or be cancelled. Network snapshots cannot certify production, transfers, delivery or completed autocrafting.

### Forge 1.20.1 production, delivery and topology

| Task | What counts |
|---|---|
| `assembled_items` | Items made by the linked molecular assembler |
| `delivered_items` | Items accepted by the requester from the linked CPU |
| `fluid_jobs` | Completed root fluid orders |
| `completed_fluid` | Requested fluid volume of completed CPU orders (mB) |
| `adhoc_free` | Free channels on a finite grid without a controller |
| `wireless_clients` | Online wireless terminal users with an active access point on this grid |
| `external_targets` | Distinct loaded block entity positions facing active storage buses |

Use the [version matrix](docs/tasks.md) to choose the right delivery ID. The [Forge 1.20.1 server trial](docs/evidence/1.20.1/README.md) counted one shared barrel behind two buses. This measures positions, so it cannot prove two different proxies expose independent inventories. For a tagged storage cell, the optional NBT subset filter accepts values such as `ae2:item_storage_cell_1k{Factory:1b}`.

### Forge 1.16.5 request and grid readings

| Task | What counts |
|---|---|
| `accepted_output` | Items the requester accepted from the linked CPU. Set an optional output item and leave input and recipe blank. |
| `channel_peak` | Highest percentage of capacity in use on an active channel-carrying node, rounded down |
| `imported_fluids` | Gross mB drained by fluid import buses over 20 completed ticks |
| `exported_fluids` | Gross mB accepted by destination tanks over 20 completed ticks |

The [Forge 1.16.5 server trial](docs/evidence/1.16.5/README.md) returned three of eight sticks to the requester. That gives three units of `accepted_output` and one `completed_job`. The other five sticks went into storage. The CPU API in this version accepts item requests only. Use `p2p_channels` and `wireless_users` on the carrier grid and wireless access grid respectively. Occupied tunnels and connected wireless sessions still need live verification.

### Count molecular assembler crafts

Bind a molecular assembler directly. Choose **Molecular assembler crafts**, set the operation count to 100 and the output to `minecraft:stick`. A recipe making four sticks counts as one operation. The input field matches the first occupied slot in row-major order and accepts substitutions by their actual item ID. The recipe field matches the encoded crafting recipe ID. Blank fields accept any value.

Only successfully assembled AE2 crafting patterns qualify. The hook runs after input remainders are committed. Buffer retries, previews, smelting, external processing and manual insertion earn no progress. A standalone assembler with a pattern can qualify independently of CPU jobs.

## Count whole CPU jobs

For `completed_job`, link the CPU itself. A single crafting storage block is the simplest target. On a larger CPU the source is the crafting core AE2 selects. Use a linked scope covering its candidate blocks if the CPU may reform. Binding only an unrelated drive or an assembler cannot observe these completions.

Set output to `minecraft:stick`, leave input and recipe blank and set count to 3. Submit three separate requests for sticks. An order that makes planks and then crafts eight sticks counts once. Cancelling before completion, moving stock on an idle network and individual intermediate crafts add nothing. Item jobs are supported on all four builds. Fluid jobs are excluded from `completed_job`. Count fluid orders with `fluid_jobs` on Forge 1.20.1 or `completed_fluid_job` on NeoForge 1.21.1.

**What success means.** The task records AE2 marking the root item job done. The CPU can accept a matching external insertion while waiting, even if a machine did no work. AE2 can also finish when a requester rejects its output. This objective certifies the CPU state transition only. For manufacturing evidence use `requested_assembly` on the assembler. For a reserve use `item_stock`. Keep recipe and ingredient constraints on individual assembly tasks.

### Track accepted quantities on NeoForge 1.21.1

Link the CPU. To measure what the requester accepted, select `delivered_item` or `delivered_fluid`. Set the output ID and leave recipe and input blank. Partial acceptance counts immediately, even if the request is later cancelled. Standalone returns to grid storage are excluded. The [CPU trial](neoforge-1.21.1/NETWORK.md) delivered one of two offered gold ingots and 1,000 mB water. A powered ME tunnel carried one channel. Fluid buses moved water through controlled tank capabilities. Connected wireless clients and crashes during delivery remain unverified.

## Choose a crafting objective

Use `assembly` for every committed molecular assembler craft, including a pattern installed directly in the machine. Use `requested_assembly` when a provider or another integration must dispatch a pattern to the assembler. Both use the actual first occupied input, recipe ID and output filters.

Link the assembler and choose `requested_assembly` with input `minecraft:iron_ingot`, output `minecraft:iron_nugget` and count 10. In vanilla this requires ten operations and yields 90 nuggets. A blocked output still counts once after ingredient consumption. Moving the output later adds nothing. Nested crafts can qualify individually. Cancelling an upstream request cannot undo operations already committed or prove that the entire CPU job was delivered.

## Troubleshooting

Keep a team member online and the target loaded. Check power, the bound block and the exact filter ID. Missing targets, ambiguous networks and unknown filters cannot satisfy even a zero threshold. Gaps interrupt an unfinished sustained objective. After a split, the probe follows the bound block's network. Check the team's binding after replacing a machine.

## Development

Run `python3 tools/check-task-matrix.py` to compare each version column and its task count with the bundled English task names and the reference table.

Use Java 21 and `./gradlew :neoforge-1.21.1:build --max-workers=1`. The build resolves a pinned core from NsTut Maven. For local testing, supply a published binary with `-PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1`. The artifact is `dev.nstut.questweft:questweft_ae2-neoforge-1.21.1:0.0.1`. Add probes during common setup, include editor translations, and return -1 for an unavailable reading. Server samples are shared by network, filter and game tick. See the source notes for lifecycle and acceptance cases.

MIT licensed. Upstream mods are separate dependencies.

### What consecutive ticks measure

A local reading follows the bound device. For a shared measurement the adapter supplies a network identity. A missing reading or changed measured source breaks continuity. A split or merge can retain that identity, so meeting a duration cannot certify unchanged topology. The default grace period is zero. A positive grace period pauses the timer during brief observed threshold misses. Those ticks earn no progress.


## Item bus traffic

Link an active network endpoint. Set `imported_items` or `exported_items` to a minimum of 64, leave the filter empty and use 1200 ticks to require 64 items per rolling second for a minute at 20 TPS. The window covers the previous 20 completed ticks.

The measurement sums actual items accepted by standard storage bus transfer strategies for active import or export buses on the grid. It excludes simulations, refused quantities, direct crafting pushes, fluids and third-party strategies. A bus removed from the active network ceases to contribute. History is transient. Circular routing can satisfy a gross throughput goal. Use `assembly` when production must be verified.

See the [per-version acceptance record](docs/acceptance.md) for reproducible physical transfer checks and outstanding pack scenarios.

## Build against Questweft Core

Normal builds use the matching `dev.nstut.questweft:questweft-<loader>-<minecraft>:0.0.1` binary from `https://nstut.cloud/maven`. Until publication, follow the [staging instructions](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/api.md). Replace the example file URL with the absolute path to your verified Maven stage. Install the runtime JAR for the same loader and game version on both sides.
