#!/usr/bin/env bash
# Makes the Coglings' noises and packs them as Ogg Vorbis into the mod. Needs ffmpeg or VLC for the packing. Usage: bash tools/sounds/make.sh
# build.sh does not run this: the finished files are in src/main/resources.
set -e
cd "$(dirname "$0")/../.."; . tools/env.sh
VLC="${VLC:-/c/Program Files/VideoLAN/VLC/vlc.exe}"
W=build/sounds; O=src/main/resources/assets/create_coglings/sounds/cogling
rm -rf "$W"; mkdir -p "$W" "$O"; rm -f "${O:?}"/*.ogg
"$JDK/java" -Djava.awt.headless=true tools/sounds/SoundGen.java "$W"
if command -v ffmpeg > /dev/null; then pack() { ffmpeg -v error -y -i "$W/$1.wav" -map_metadata -1 -c:a libvorbis -b:a 96k "$O/$1.ogg"; }
else pack() { "$VLC" -I dummy --dummy-quiet --no-repeat --no-loop --no-media-library "$(cygpath -w "$W/$1.wav")" --sout "#transcode{vcodec=none,acodec=vorb,ab=96,channels=1,samplerate=44100}:std{access=file,mux=ogg,dst='$(cygpath -m "$PWD/$O/$1.ogg")'}" vlc://quit 2> "$W/$1.log"; }
fi
for f in "$W"/*.wav; do
  pack "$(basename "$f" .wav)" &
  [ "$(jobs -rp | wc -l)" -lt 6 ] || wait -n
done
wait
"$JDK/java" tools/sounds/Seal.java "$O"
CP="$L/net/neoforged/neoforge/$NF/neoforge-$NF-client.jar;$L/net/minecraft/client/$V/client-$V-srg.jar;$(ls "$L"/org/jcraft/jorbis/*/jorbis-*.jar);$(ls "$L"/org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar);$(libs | paste -sd ";")"
"$JDK/java" -cp "$CP" tools/sounds/Check.java "$W" "$O"
