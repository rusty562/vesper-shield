#!/bin/bash
# The version of a Shield build, the same on the Mac and on GitHub. Prints "<name> <code>", such as "1.9.0.133 109000133".
# Usage: build-number.sh <source folder> <official commit>
# The build number is 100 + the official commits so far + the commits that changed shield-changes/ (one more while it
# has changes that aren't committed). So a new official version, an official fix without a new version, and a change of
# yours each give a higher number, and the Shield sees an update.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
official="$(git -C "$1" show "$2:launcher/AndroidManifest.xml" | sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p')"
[[ "$official" =~ ^([0-9]{1,2})\.([0-9]{1,2})\.([0-9]{1,2})$ ]] || { echo "the official version is \"$official\", a test version or a new kind of number" >&2; exit 1; }
core=$(( 10#${BASH_REMATCH[1]} * 10000 + 10#${BASH_REMATCH[2]} * 100 + 10#${BASH_REMATCH[3]} ))
[ "$(git -C "$here" rev-parse --is-shallow-repository)" = false ] || { echo "the history of the changes isn't complete here" >&2; exit 1; }
commits="$(git -C "$1" rev-list --count "$2")"
mine="$(git -C "$here" rev-list --count HEAD -- . 2>/dev/null || echo 0)"
[ -z "$(git -C "$here" status --porcelain -- .)" ] || mine=$(( mine + 1 ))
build=$(( 100 + commits + mine ))
[ "$build" -le 9999 ] && [ "$core" -le 209999 ] || { echo "the build number no longer fits" >&2; exit 1; }
echo "$official.$build $(( core * 10000 + build ))"
