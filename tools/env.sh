# Where the build finds Java, Minecraft, NeoForge, Create and the mods it has support for. Nothing is downloaded: all of it is read from a Prism Launcher
# installation with NeoForge and a mods folder that holds the jars named below. Set these three in tools/env.local.sh (not in git) if the defaults are not right:
#   PRISM=...   JDK=.../bin   MODS=.../minecraft/mods
[ -f tools/env.local.sh ] && . tools/env.local.sh
PRISM="${PRISM:-$(cygpath -m "$APPDATA")/PrismLauncher}"; L="$PRISM/libraries"; JDK="${JDK:-/c/Program Files/Java/jdk-21/bin}"
[ -n "$MODS" ] || { echo "Set MODS in tools/env.local.sh, see tools/env.sh"; exit 1; }
NF=21.1.268; V=1.21.1-20240808.144430
PANELS_JAR="dashpanels-2.1+neoforge1.21.1.jar"
GSON="$L/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar"
CREATE="$MODS/create-1.21.1-6.0.10.jar"; JADE="$MODS/Jade-1.21.1-NeoForge-15.11.0.jar"; JEI="$MODS/jei-1.21.1-neoforge-19.76.1.484.jar"
PANELS="$MODS/$PANELS_JAR"; SUB="$MODS/create_submarine-3.4.8.jar"; SABLE="$MODS/sable-neoforge-1.21.1-2.0.6.jar"; AERO="$MODS/create-aeronautics-bundled-1.21.1-1.3.3.jar" # only compiled against, never needed to play
WALK="$MODS/let_it_walk-1.0.0.jar"; RAILS="$MODS/railways-0.3.0-beta.2+neoforge-mc1.21.1.jar"; TFMG="$MODS/tfmg-1.2.0.jar"; NEWAGE="$MODS/create-new-age-1.2.0+neoforge-mc1.21.1.jar" # likewise
AUTO="$MODS/automobility-0.5.0.h+1.21.1-neoforge.jar" # likewise
CEI="$MODS/create-enchantment-industry-2.4.2.jar" # likewise
MELODIES="$MODS/immersive_melodies-neoforge-0.8.6+1.21.1.jar" # likewise
TIDE="$MODS/tide-neoforge-1.21.1-2.1.1.jar" # likewise
INST="$L/net/neoforged/neoforge/$NF/neoforge-$NF-installer.jar"
libs() { unzip -p "$INST" data/win_args.txt | tr -d '\r' | grep '^-DlegacyClassPath=' | sed 's/^-DlegacyClassPath=//' | tr ';' '\n' | grep -v native-epoll | sed "s#^libraries/#$L/#g"; }
