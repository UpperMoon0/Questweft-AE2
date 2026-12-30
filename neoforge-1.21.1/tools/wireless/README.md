# Offline wireless sessions on NeoForge 1.21.1

Use a graphical test display and a Questweft 1.21.1 multiplayer development
profile prepared by Gradle. Supply the generated directory containing
`runClient.json` and `runGameTestServer.json`, a matching core release jar,
both adapter release jars, AE2, GuideME and RS. The profile already includes
FTB Quests and its dependencies. The profile's empty test structure is reused.

```sh
python3 run.py "$PROFILE" "$CORE" "$AE2_ADAPTER" "$RS_ADAPTER" "$AE2" "$GUIDEME" "$RS"
```

The script creates a fresh disposable game directory and unpacks the supplied
core into a private test profile. Test-only classes run from that copy. The
server accepts one deterministic offline player, WeftA, on 127.0.0.1 port 25686.
Each process uses a single active processor and at most 2 GiB of Java heap.

The server places an ME access point and RS transmitter and powers both.
It binds the test player's charged ME terminal and creative RS grid using the
upstream link handler and use-on-block interaction respectively. The fixture
invokes each item's normal use method. Both the live server menu and a
client-side screen acknowledgment are required. It checks each FTB meter before
opening, while connected and after closing, with a second powered network for
each mod assigned to another team. No task credits a held but closed device.
The commands and physical actions are automated.
