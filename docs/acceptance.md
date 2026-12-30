# AE2 acceptance record

Use the [pinned versions and launch instructions](upstreams.md#physical-transfer-acceptance). Each run needs a disposable game directory. The 1.20.1 and 1.21.1 server fixtures run through the loader's development GameTest profile with real ME devices and server-side FTB quest tasks. Team records use distinct UUIDs.

| Minecraft | AE2 | Source revision | Observed result |
| --- | --- | --- | --- |
| Forge 1.12.2 | rv6-stable-7 | [44a7ad4](evidence/1.12.2/traffic.md) | Chest transfers, detached host rejection and ME tunnel ownership |
| Forge 1.16.5 | 8.4.7 | [f2aac02](evidence/1.16.5/README.md) | Passed both bus directions, blocked output, cancellation and manual fulfillment |
| Forge 1.20.1 | 15.4.12 | [54c7403](evidence/1.20.1/README.md) | 1 of 1 passed, including partial delivery, shared targets and a split grid |
| NeoForge 1.21.1 | 19.2.20 | [784d47d](../neoforge-1.21.1/NETWORK.md) | 4 of 4 passed, including two inserts in one tick, fluid buses, a powered tunnel and grid changes |

A separate clean Forge 1.20.1 consumer build passed with Core 0.0.1 from [036ede8](https://github.com/UpperMoon0/Questweft/commit/036ede8), which provides `Processing.registerFluidJobs`. The gameplay results apply to the binaries recorded in the trial.

On NeoForge 1.21.1 two drives held 11 and 17 diamonds. Connecting the grids yielded 28, splitting restored the separate counts and reconnecting yielded 28 again. Replacing the second drive left 11. An order finished once across assembler replacement. When the fixture replaced a CPU awaiting an external return, the new CPU refused the orphaned output and neither team earned credit.

For the server runs, look for `Questweft AE2 physical barrel full partial retry circulation removal passed`. The gross traffic window must read three items in each direction before bus removal and zero afterward. The CPU job requests eight sticks from one log. Cancellation, manually deposited sticks and the intermediate planks must yield zero completed jobs. Saving and reloading the running CPU through AE2 NBT must still yield exactly one root completion for the linked team. This tests in-session serialization.

The [Forge 1.20.1 sawmill](evidence/1.20.1/README.md#play-the-chapter) completed all three imported tasks on the server. A separate run replaced both the CPU and assembler while waiting for planks. Neither inherited the job. After rebinding, cancellation and a retry with CPU reload, the team received one order credit.

The Forge 1.20.1 external pattern sends an ingot to a barrel. After the assembler is removed, a simulated emerald return earns zero. Supplying that emerald to the waiting CPU counts once, even though the requester refuses delivery. Repeating the supply earns zero additional progress. The CPU result alone does not prove production.

The Forge 1.16.5 integrated client ran both storage fixtures together in a fresh flat world with software rendering. The harness called the same server tick methods as the separate client profiles. Look for `QUESTWEFT_AE_FACE_16_OK` for transfer acceptance. The CPU must finish the eight-stick request and the blocked assembler must report one operation. Keep the barrel faces away from the pattern interface. It can dispatch recipe inputs into adjacent inventory slots.

On 1.16.5 the fixture cancelled a glass order after dispatching sand. A second order accepted manually supplied glass while both sand inputs remained in the barrel. Simulation earned nothing. Committing and replaying the return yielded one delivery, one order and zero assembly credits.

The [Forge 1.12.2 partition and fluid trials](evidence/1.12.2/topology.md) checked settled grid identity and gross transfer after recirculation. They do not establish timer behavior during a split.

The [Forge 1.12.2 dedicated trial](evidence/1.12.2/traffic.md) moved three items into a nearly full chest and six more after space opened. The four items returned to the input counted again. These fixtures cover specific device and server paths. They do not exercise a player building a network or resuming a live order after restarting the process.

On 1.20.1 and 1.21.1 the carrier grid reported one tunnel output and one channel. The carried grid reported zero. The fluid buses faced test tank capabilities. On 1.20.1 the fixture drove device work methods after discovery, so it does not establish normal tick throughput.

## Editor and chapter evidence

These captures come from separate Core client runs. Follow each record for its versions and setup. The Forge 1.16.5 and 1.20.1 observer images show progress tooltips. The NeoForge logs show local creation and reopening before server submission. Their screenshots illustrate shared Core controls.

| Target | Client evidence | Adapter chapter or server check |
| --- | --- | --- |
| Forge 1.12.2 | AE2 iron stock [search](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.12.2/editor/full-3-search.png), [invalid value](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.12.2/editor/full-3-invalid.png), [scale 2](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.12.2/editor/full-3-scale2.png) and [setup](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.12.2/editor/README.md) | [Dedicated probes at 461c607](evidence/1.12.2/topology.md). No workshop import recorded. |
| Forge 1.16.5 | Controller [below](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.16.5/author-nine/below-3.png), [above](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.16.5/author-nine/above-3.png) and [client limits](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.16.5/author-nine/README.md) | [Imported chapter and saved ledger](evidence/1.16.5/README.md#install-the-playable-chapter) verified two tasks covering one completed order and three accepted items. |
| Forge 1.20.1 | Network [unpowered](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.20.1/submission/observer-4.png), [online](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.20.1/submission/observer-5.png) and [submission and restart](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.20.1/submission/README.md) | [Imported sawmill](evidence/1.20.1/README.md#play-the-chapter) completed three tasks. [Filter checks at 7cbb671](evidence/1.20.1/filters.txt) cover exact and maximum zero. |
| NeoForge 1.21.1 | [Online callback log](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.21.1/editor-interaction.txt) and [Core numeric error](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.21.1/invalid-number-3.png) | [Component and network tests](../neoforge-1.21.1/NETWORK.md). No workshop import recorded. |

Run `python3 tools/forge-1.16.5/audit.py` from this repository to compare the saved tasks and progress with the dedicated trial. The instrumented test JARs are disposable. The [stock workshop](../examples/README.md) uses different IDs and remains unverified on every port.

## Outstanding pack scenarios

- Verify a live wireless terminal session and a requester interrupted during delivery.

- Repeat with packaged clients and restart the process while an order is active.
- Unload linked chunks during a job and verify fresh uptime after reconnection. Repeat CPU and assembler replacement during active orders on Forge 1.12.2 and 1.16.5.
- Expose one backing inventory through separate storage buses and through Refined Storage. Check attribution and stock totals against the actual inventory.
