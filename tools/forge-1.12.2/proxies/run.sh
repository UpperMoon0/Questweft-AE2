#!/usr/bin/env bash
set -euo pipefail
server=$(realpath "${1:?prepared Forge installation}")
core=$(realpath "${2:?Questweft core JAR}")
rs=$(realpath "${3:?built Questweft Refined Storage module}")
cd "$(dirname "$0")/.."
ae=../../forge-1.12.2
work=$(mktemp -d "$PWD/trial.XXXXXX")
echo "$work"
grep -qx 'eula=true' "$server/eula.txt"
cp "$server"/{forge-*.jar,minecraft_server*.jar,eula.txt} "$work/"
ln -s "$server/libraries" "$work/libraries"
mkdir "$work"/{classes,mods}
cp "$core" "$ae"/build/libs/*-0.0.1.jar "$rs"/build/libs/*-0.0.1.jar "$work/mods/"
cp "$server"/mods/{ftb-library-*,ftb-quests-*,item-filters-*,applied-energistics-*,KDvYkUg3}.jar "$work/mods/"
cp=$(sed -n 's/^Classpath: //p' "$ae/build/reobfJar/log.txt" "$rs/build/reobfJar/log.txt" | paste -sd:)
javac -proc:none -cp "$cp" -d "$work/classes" proxies/*.java
jar cf "$work/dev.jar" -C "$work/classes" .
java -Xmx512m -cp "$cp" net.md_5.specialsource.SpecialSource --in-jar "$work/dev.jar" --out-jar "$work/mods/trial.jar" --srg-in "$ae/build/createMcpToSrg/output.tsrg" --live
mkdir -p "$work/config/ftbquests/normal"
cp -a "$ae/examples/chapters" "$work/config/ftbquests/normal/"
echo '{version: 9}' >"$work/config/ftbquests/normal/file.snbt"
cd "$work"
sha256sum mods/*.jar
touch fresh-proxies
printf '%s\n' server-ip=127.0.0.1 server-port=25783 online-mode=false level-type=FLAT level-seed=1122 generate-structures=false snooper-enabled=false view-distance=3 >server.properties
timeout 250 java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -Xmx1g -jar forge-*.jar nogui >server.log 2>&1
grep 'PROXIES ' server.log
grep -q 'PROXIES PASS' server.log
