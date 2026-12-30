# Forge 1.12.2 ME drive replacement and network partition

Run the [traffic setup](traffic.md#reproduction) with the third argument `topology`. The [fixture](../../../tools/forge-1.12.2/TrafficTrial.java) uses the pinned modules on an offline loopback server, seed 1122. Each half has an independent creative energy cell so both remain active when the single glass cable is broken. Measurements call the registered Questweft probes after allowing for channel recalculation. This checks capacity and identity at settled points. It does not check a player's sustained timer, channel convergence time, or active jobs crossing the partition.

## Pinned evidence for rv6-stable-7

To inspect the same mapped dependency after building, run this from the repo root with JDK 8.

```bash
jar=$(sed -n 's/^Classpath: //p' forge-1.12.2/build/reobfJar/log.txt | grep 'applied-energistics-2-223794-2747063_mapped' | head -1)
javap -classpath "$jar" -p -c appeng.me.cluster.implementations.CraftingCPUCluster \
  appeng.container.implementations.ContainerWirelessTerm appeng.helpers.WirelessTerminalGuiObject \
  appeng.fluids.parts.PartFluidImportBus appeng.fluids.parts.PartFluidExportBus
```

- `CraftingCPUCluster.finalOutput` has type `IAEItemStack`. The vanilla rv6 CPU field used by the adapter carries an item job. No fluid credit is inferred from a container or from storage flow.
- `ContainerWirelessTerm.detectAndSendChanges` checks `WirelessTerminalGuiObject.rangeCheck` at bytecode offset 8 and can invalidate the container at 45. The object checks the grid at 37 in `rangeCheck` and access point activity at 119 in `testWap`. There is session evidence upstream. The existing wireless metric counts access points only. Live session measurement remains open.
- In `PartFluidImportBus.doBusWork`, offset 88 simulates draining, 137 performs the modulating ME insertion, and 183 drains the accepted portion from the tank. In `PartFluidExportBus.doBusWork`, 149 simulates ME extraction, 173 fills the target, and 206 performs ME extraction. The adapter counts the accepting side, in mB per 20 completed ticks. This assumes compliant tanks and does not certify a recipe, production or end-to-end provenance.

## Results

The [server evidence](topology.txt) uses AE2 integration sources based on `54c7403`, core `4e1ec81e` and the dependency pins in the traffic notes. The first run covers the topology only. The updated run includes filter validation. The updated module passed 22 JVM tests.

The connected drives each reported two cells and 2048 bytes. Each isolated side reported one cell and 1024 bytes. Reconnecting restored the original totals. Removing the right drive left one cell and an empty replacement still saw only one. The old drive reference was unavailable. Inserting a fresh 1k cell restored two cells and 2048 bytes on both ends.

A cell selector now checks the registry item and rv6 `ICellRegistry.isCellHandled` before computing a total. Count, capacity, usage and fill all returned -1 for a diamond, a view cell, air, an unregistered ID and malformed input. All four probes accepted the installed 1k cell and the empty wildcard. A valid absent fluid 4k cell returned zero count, capacity and usage and unavailable fill. The tests use FTB registered probes directly and do not submit a player exact-zero quest. A bare registry ID identifies a cell type and does not select arbitrary metadata, contents or upgrades.

## Physical fluid trial

Use the same runner with the third argument `fluids`. The fixture installs a real 1k fluid cell, an ME fluid import bus and a water-filtered fluid export bus. Two note blocks expose 4000 mB Forge tanks. Each tick the test reads the registered `imported_fluid` and `exported_fluid` probes and requires both item flows to stay at zero.

The [initial failure and repeat](fluids.txt) use identical adapter and core JARs. The first test assumed all 1500 mB would import by tick 350. It failed with 875 mB still in the source, 625 in storage and 12500 mB-ticks measured. The repeated fixture offers 250 mB within the same interval. A full destination accepted zero. Freeing 125 mB allowed half to export, then freeing another 125 allowed the remainder. Moving 125 back into the input caused another import and export. The final destination held 4000 mB, the source and cell were empty, and summing the sliding windows yielded 7500 mB-ticks each way, exactly 375 mB observed over 20 ticks per transfer. The smaller trial covers conservation and attribution only. It does not establish a sustained throughput limit.

## Optional cell NBT and shared storage

The [later topology run](cell-nbt.txt) used the same settings with core `d48b2f5b`. Both drives held identical 1k item cell types. Only the first was named Alpha. The selector `appliedenergistics2:storage_cell_1k{display:{Name:Alpha}}` yielded one cell and 1024 bytes. A different name gave zero. Omitting the tag still gave both. A malformed compound returned -1 for count, usage, capacity and percentage. All split, merge and replacement assertions passed. The module passed 25 JVM tests.

Use an optional SNBT compound immediately after the registry ID for a subset match against the cell stack's stored tag. Additional tag fields are allowed. Numeric tag types must match. The complete selector is limited to 512 characters. This selects existing per-stack data and does not invent a recipe or a storage tier.

See the [two-provider shared chest](shared-chest.md) for repeated storage buses on one target and the corresponding RS external storage checks. That trial checked idle wireless clients only.
