# Changelog

## 0.0.1 · Unreleased

- Added peak cable utilization to Forge 1.20.1 and verified the [sawmill chapter](docs/evidence/1.20.1/README.md#play-the-chapter) through the FTB Quests server loader.

- Added Forge 1.20.1 objectives for assembled units, fluid orders, accepted deliveries, buses and grid topology. Forge 1.20.1 and NeoForge 1.21.1 now isolate terminal insert credit and count ME tunnel outputs on the carrier grid.

- Added peak cable utilization and minimum spare channels on Forge 1.12.2. Detached hosts no longer supply readings, and ME tunnel outputs count only on the carrier grid.

- Documented Forge 1.16.5 requester acceptance, channel use, wireless sessions and measured fluid transfers.

- Added [NeoForge 1.21.1 delivery and grid readings](neoforge-1.21.1/NETWORK.md), including separate counts for finished fluid jobs and accepted mB.

- Included the quest book logo and MIT license in each runtime JAR. Builds resolve the matching Core 0.0.1 from the NsTut Maven repository by default.

- Added a [workshop chapter](examples/README.md) for each supported quest book format, with migration steps and team checks.

- Added physical transfer tests for refusal, partial acceptance, retries, circulation and device removal. Added external pattern and requester rejection tests on Forge 1.20.1.

- Added a Forge 1.16.5 integrated factory test for blocked assembler retries and multistage CPU attribution.

- Added `completed_job` for successful root item CPU jobs on all four targets.
- Added `requested_assembly` on every build. The 1.21.1 GameTest verifies one linked team receives one operation across output retries.

- Added gross item traffic objectives for Forge 1.12.2 and 1.16.5.

- Added optional cell item filters for counts, byte totals and utilization across all four targets.
- Added Forge 1.12.2 and 1.16.5 active network infrastructure, capacity and filtered pattern measurements.
- Added Forge 1.12.2 and 1.16.5 committed crafting hooks and upstream bytecode checks.
- Added gross item import and export readings for Forge 1.20.1 and NeoForge 1.21.1.
- Added server-side AE2 measurement tasks for Minecraft 1.21.1 on NeoForge.
- Added native FTB Quests configuration, localized task names and team-bound conditions through Questweft.
- Added team linking, detection scopes and shared measurement identity for NeoForge 1.21.1.
- Added experimental ports for Forge 1.12.2, 1.16.5 and 1.20.1. See the version guides for task differences.
