#!/usr/bin/env bash
# look.sh <ClassName> <id> : builds one look and draws looks/<id>/sheet.png (poses) and looks/<id>/texture.png (the sheet, enlarged)
export MSYS2_ARG_CONV_EXCL="*"
cd "$(dirname "$0")/../.."; . tools/env.sh; O=build/looks-$2; GSON="$(cygpath -m "$GSON")"; mkdir -p $O
"$JDK/javac" -nowarn -cp "$GSON" -d $O tools/ArtGen.java tools/looks/LookKit.java tools/looks/LookPreview.java $(ls tools/looks/Recast.java tools/looks/Original.java 2>/dev/null) $([ $1 = Original ] || echo tools/looks/$1.java) || exit 1
"$JDK/java" -Xmx200m -Djava.awt.headless=true -cp "$O;$GSON" $1 && "$JDK/java" -Xmx300m -Djava.awt.headless=true -cp "$O;$GSON" LookPreview $2 looks/$2/sheet.png looks/$2/texture.png && ls looks/$2
