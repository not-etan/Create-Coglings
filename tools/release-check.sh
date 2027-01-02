#!/usr/bin/env bash
# Looks a finished jar over before it is uploaded anywhere. Usage: bash tools/release-check.sh build/create_coglings-1.1.0.jar
# It compares the jar with the last commit, so commit first. Needs git, unzip and sha1sum (all part of Git Bash).
export LC_ALL=C; JAR="$1"; [ -f "$JAR" ] || { echo "Usage: release-check.sh <jar>"; exit 2; }
JAR="$(cd "$(dirname "$JAR")" && pwd)/$(basename "$JAR")"; cd "$(dirname "$0")/.."; BAD=0; T=$(mktemp -d)
no() { echo "NOT READY: $*"; BAD=1; }
unzip -qo "$JAR" -d "$T"
V=$(sed -n 's/^version = "\(.*\)"/\1/p' "$T/META-INF/neoforge.mods.toml")
case "$(basename "$JAR")" in "create_coglings-$V.jar") ;; *) no "the file is called $(basename "$JAR"), but holds version $V";; esac
grep -q "^## $V\$" CHANGELOG.md || no "CHANGELOG.md has no heading '## $V'"
grep -q "^## Unreleased" CHANGELOG.md && no "CHANGELOG.md still has an 'Unreleased' part"
[ -f "$T/LICENSE_create_coglings" ] || no "the license is missing"
[ -f "$T/net/coglings/Coglings.class" ] && [ -f "$T/net/coglings/machine/PilotDial.class" ] && [ -f "$T/net/coglings/machine/ParkDial.class" ] || no "classes are missing"
OTHER=$(cd "$T" && find . -name '*.class' ! -path './net/coglings/*' | head -3); [ -z "$OTHER" ] || no "classes of someone else: $OTHER"
# Every picture, sound and model must be the one in the repository: nothing of a resource pack may slip in
( cd "$T" && find assets data create_coglings.png -type f | sort | xargs -d '\n' git hash-object --no-filters | paste -d ' ' - <(find assets data create_coglings.png -type f | sort) ) > "$T/jar.txt"
git ls-tree -r HEAD src/main/resources | sed 's#^[0-9]* blob \([0-9a-f]*\)\tsrc/main/resources/#\1 #' | sort > "$T/repo.txt"
grep -E '\.(png|ogg)$' "$T/jar.txt" | sort | comm -23 - "$T/repo.txt" > "$T/odd.txt"
[ -s "$T/odd.txt" ] && no "pictures or sounds that are not the committed ones:" && cut -d ' ' -f 2- "$T/odd.txt" | head
comm -13 <(cut -d ' ' -f 2- "$T/jar.txt" | sort) <(cut -d ' ' -f 2- "$T/repo.txt" | grep -E '^(assets|data)/' | sort) > "$T/gone.txt"
[ -s "$T/gone.txt" ] && no "files of the repository that are not in the jar:" && head "$T/gone.txt"
echo "$(basename "$JAR"): version $V, $(wc -l < "$T/jar.txt") files of assets and data, $(du -k "$JAR" | cut -f 1) KB"
rm -r "$T"; [ $BAD = 0 ] && echo "Ready to upload."; exit $BAD
