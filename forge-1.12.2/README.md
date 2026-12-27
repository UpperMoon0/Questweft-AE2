# Questweft AE2 for Forge 1.12.2

Install the matching Questweft core, its FTB dependencies and appliedenergistics2 rv6-stable-7. This adapter is experimental. Use a separate test world. Use JDK 8 and Gradle 5.6.4. Publish the core locally first and run `./gradlew build -PquestweftMaven="file://$HOME/.m2/repository"` from this directory.

The native tasks support team links and the core detection scopes. This target registers the following measurements.

- `questweft_ae2:online`
- `questweft_ae2:devices`
- `questweft_ae2:power`
- `questweft_ae2:power_capacity`
- `questweft_ae2:consumption`
- `questweft_ae2:cpu_count`
- `questweft_ae2:cpu_bytes`
- `questweft_ae2:coprocessors`
- `questweft_ae2:jobs`

Link active network endpoints with the Questweft Linker. For online status, leave the registry filter blank. Two endpoints on the same network contribute once. For an uptime quest use online, minimum 1 and 12000 ticks. Power measurements truncate to whole native units. Jobs measure current activity. Completed crafting is outside this adapter's scope.

## Stored resources

Use `item_stock` with `minecraft:iron_ingot` or `fluid_stock` with `water`. Both require a filter. Match the default untagged variant, including any accessible external storage. The result measures available stock. Transfers can change this total. For a ten-minute reserve set minimum 10000 and duration 12000. Leave the filter empty on all other network tasks.

Smoothed drain uses milli-AE per tick. The power and capacity tasks use whole AE.

For ForgeGradle development launches, the build selects the official Forge 2864 Side enum and applies FTBLib's access rules. The normal mod jar includes neither the Forge enum nor dependency access rules.
