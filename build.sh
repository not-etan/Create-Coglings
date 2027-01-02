#!/usr/bin/env bash
# Builds build/create_coglings-<version>.jar without Gradle or any download. Usage: bash build.sh   (the version is the one in neoforge.mods.toml)
set -e
cd "$(dirname "$0")"; . tools/env.sh
VERSION=$(sed -n 's/^version = "\(.*\)"/\1/p' src/main/resources/META-INF/neoforge.mods.toml); JAR=build/create_coglings-$VERSION.jar
rm -rf build/classes build/nested; mkdir -p build/classes build/nested
unzip -qoj "$CREATE" 'META-INF/jarjar/*.jar' -d build/nested   # Flywheel, Ponder and Registrate live inside Create's jar
CP="$L/net/neoforged/neoforge/$NF/neoforge-$NF-client.jar;$L/net/neoforged/neoforge/$NF/neoforge-$NF-universal.jar;$L/net/minecraft/client/$V/client-$V-srg.jar;$(libs | paste -sd ';');$CREATE;$JADE;$JEI"
unzip -qoj "$L/net/neoforged/neoforge/$NF/neoforge-$NF-universal.jar" "META-INF/jarjar/mixinextras*.jar" -d build/nested
unzip -qoj "$SABLE" "META-INF/jarjar/sable-companion*.jar" -d build/nested; unzip -qoj "$AERO" "META-INF/jarjar/*.jar" -d build/nested
for j in build/nested/*.jar; do CP="$CP;$j"; done
CP="$CP;$AUTO;$SABLE;$PANELS;$SUB;$WALK;$RAILS;$TFMG;$NEWAGE;$CEI;$MELODIES;$TIDE"
export MSYS2_ARG_CONV_EXCL="*"; mkdir -p build/tools
"$JDK/javac" -nowarn -d build/tools tools/ArtGen.java tools/looks/{LookKit,Recast,Original,Foreman,Apprentice,Oldtimer,Kettle,Mantel,Unicog,Scuttler,AutoKit,Trundler,Diver,Paddler,Coiler,Crawler,LookExport}.java
"$JDK/java" -Xmx256m -Djava.awt.headless=true -cp build/tools LookExport . >/dev/null
if grep -rnE '[0-9]\.[^0-9]' src/main/resources/assets/create_coglings/models src/main/resources/assets/create_coglings/blockstates | grep -v '"' | head -3 | grep .; then echo "malformed number"; exit 1; fi
if grep -rlE '[0-9]\.[],}]' src/main/resources/assets/create_coglings/models; then echo "malformed number"; exit 1; fi
"$JDK/java" -Xmx128m tools/SceneGen.java . >/dev/null
find src/main/java -name '*.java' > build/sources.txt
"$JDK/javac" -J-Xmx600m --release 21 -proc:none -encoding UTF-8 -Xlint:-options -Xmaxerrs 200 -cp "$CP" -d build/classes @build/sources.txt 2> build/javac.log || { grep -A3 'error:' build/javac.log; exit 1; }
cp -r src/main/resources/. build/classes/; cp LICENSE build/classes/LICENSE_create_coglings
"$JDK/jar" --create --file "$JAR" -C build/classes .
ls -l "$JAR"
