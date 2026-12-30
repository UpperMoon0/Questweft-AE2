# Six mounts on one barrel

Use JDK 21 and a stopped NeoForge 21.1.240 server with an accepted EULA, AE2
19.2.20, GuideME, Refined Storage 2.0.13, Architectury, FTB Library, FTB Teams
and FTB Quests in `mods`. Supply the matching release builds separately.
Questweft must provide ExternalStock, the guarded multi-probe API and textSyntax.

```sh
bash run.sh "$SERVER" "$QUESTWEFT_JAR" "$AE2_ADAPTER_JAR" "$RS_ADAPTER_JAR"
```

The launcher creates a fresh temporary directory, copies the libraries, required
dependencies and EULA, and starts an offline server bound to 127.0.0.1 port 25684.
It never copies the existing world. Check the printed path for the full log.
The test-only mod is compiled into that disposable copy. No client is required.

The server builds three powered ME grids and three powered RS networks.
Each mounts a different face of one physical barrel. Two of each belong to
the test owner, one of each to the rival. The owner also binds the barrel.
All six upstream stock readings must independently show 17 diamonds.
Linked SUM must expose 17 per adapter, one physical backing in total and no
rival progress. The test samples real FTB tasks with server-side bindings.
It also directly exercises invalid or conflicting backing views under an
explicitly permitted scope. Those negative checks use controlled suppliers.

A manual withdrawal tests stale positive readings before the next refresh.
The fixture verifies that repeated sampling leaves the five remaining diamonds
in place. Destroying and replacing the barrel and unloading and reloading the
entire non-spawn chunk must break uptime. The chunk must stay absent for 40
ticks while tasks are sampled. The server stops after its final readback.
