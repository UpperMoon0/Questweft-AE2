# AE2 acceptance record

Use the [pinned versions and launch instructions](upstreams.md#physical-transfer-acceptance). Each run needs a disposable game directory. The 1.20.1 and 1.21.1 server fixtures run through the loader's development GameTest profile with real ME devices and server-side FTB quest tasks. Team records use distinct UUIDs.

| Minecraft | AE2 | Source revision | Observed result |
| --- | --- | --- | --- |
| Forge 1.12.2 | rv6-stable-7 | [44a7ad4](evidence/1.12.2/traffic.md) | Chest transfers, detached host rejection and ME tunnel ownership |
| Forge 1.16.5 | 8.4.7 | [723cbde](https://github.com/UpperMoon0/Questweft-AE2/commit/723cbde) | Passed both bus directions, blocked output and the nested CPU job |
| Forge 1.20.1 | 15.4.12 | [288d352](https://github.com/UpperMoon0/Questweft-AE2/commit/288d352) | 1 of 1 passed, including external processing and a refusing requester |
| NeoForge 1.21.1 | 19.2.20 | [288d352](https://github.com/UpperMoon0/Questweft-AE2/commit/288d352) | 2 of 2 passed, including blocked assembler output and CPU completion |

For the server runs, look for `Questweft AE2 physical barrel full partial retry circulation removal passed`. The gross traffic window must read three items in each direction before bus removal and zero afterward. The CPU job requests eight sticks from one log. Cancellation, manually deposited sticks and the intermediate planks must yield zero completed jobs. Saving and reloading the running CPU through AE2 NBT must still yield exactly one root completion for the linked team. This tests in-session serialization.

The Forge 1.20.1 external pattern sends an ingot to a barrel. After the assembler is removed, a simulated emerald return earns zero. Supplying that emerald to the waiting CPU counts once, even though the requester refuses delivery. Repeating the supply earns zero additional progress. The CPU result alone does not prove production.

The Forge 1.16.5 integrated client ran both storage fixtures together in a fresh flat world with software rendering. The harness called the same server tick methods as the separate client profiles. Look for `QUESTWEFT_AE_FACE_16_OK` for transfer acceptance. The CPU must finish the eight-stick request and the blocked assembler must report one operation. Keep the barrel faces away from the pattern interface. It can dispatch recipe inputs into adjacent inventory slots.

The [Forge 1.12.2 dedicated trial](evidence/1.12.2/traffic.md) moved three items into a nearly full chest and six more after space opened. The four items returned to the input counted again. These fixtures cover specific device and server paths. They do not exercise a player building a network or resuming a live order after restarting the process.

## Outstanding pack scenarios

- Repeat with packaged clients and restart the process while an order is active.
- Replace an active CPU and an assembler, partition a grid, unload linked chunks during a job and verify fresh uptime after reconnection.
- Expose one backing inventory through separate storage buses and through Refined Storage. Check attribution and stock totals against the actual inventory.
