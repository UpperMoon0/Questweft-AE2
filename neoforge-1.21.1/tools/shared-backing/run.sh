#!/usr/bin/env bash
# JDK 21. Supply a stopped EULA-accepted NeoForge 21.1.240 installation and the three built mods.
set -euo pipefail
src=$(realpath "$(dirname "$0")")
seed=$(realpath "${1:?server root}")
grep -qx eula=true "$seed/eula.txt"
run=$(mktemp -d)
echo "Disposable server: $run"
mkdir "$run/mods" "$run/classes" "$run/classes/META-INF"
cp -a "$seed/libraries" "$seed/eula.txt" "$run/"
cp "$seed"/mods/{ae2-*,guideme-*,architectury-*,ftb-*,refined-storage-*}.jar "${2:?core}" "${3:?AE2 adapter}" "${4:?RS adapter}" "$run/mods/"
cd "$run"
cat > server.properties <<'PROPS'
online-mode=false
server-ip=127.0.0.1
server-port=25684
level-type=minecraft:flat
view-distance=2
simulation-distance=3
enable-query=false
enable-rcon=false
spawn-protection=0
PROPS
javac -J-XX:ActiveProcessorCount=1 -proc:none -cp "$(find mods libraries -name '*.jar' | paste -sd:)" -d classes "$src/SharedBacking.java"
cat > classes/META-INF/neoforge.mods.toml <<'TOML'
modLoader="javafml"
loaderVersion="[4,)"
license="MIT"
[[mods]]
modId="sharedcheck"
version="0.0.1"
displayName="Disposable shared backing test"
TOML
jar --create --file mods/sharedcheck.jar -C classes .
timeout -k 10s 480s java -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -Xmx1700m \
    @libraries/net/neoforged/neoforge/21.1.240/unix_args.txt nogui 2>&1 | tee check.log
grep -F 'SHARED_PASS' check.log
