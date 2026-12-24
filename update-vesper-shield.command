#!/bin/bash
# Updates your Shield fork of Vesper to the newest official version and installs it on the Shield.
# Double-click in Finder. Your settings stay. If anything goes wrong, nothing on the Shield changes.
# How: it takes the official version fresh, then adds your changes on top (shield-changes/). A change that no
# longer fits is left out and named at the end; the rest of the update still goes in. Only "fork-updates" (updates from
# your own builds, inside Vesper) is never left out: if that doesn't fit, the update stops and nothing changes.
# GitHub runs this same script every day (.github/workflows/update.yml) for updates without the Mac.
#
# Options:  NO_INSTALL=1  build only      REBUILD=1  rebuild and reinstall even if already up to date
#           SHIELD=<ip>:5555  use this address instead of searching

ROOT="$(cd "$(dirname "$0")" && pwd)"
CODE="$ROOT/src/vesper"
OUT="$ROOT/shield-build"
export JAVA_HOME="${VESPER_JAVA:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
export PATH="$JAVA_HOME/bin:/opt/homebrew/bin:$PATH"
export ANDROID_HOME="${VESPER_SDK:-/opt/homebrew/share/android-commandlinetools}"
export BUILD_TOOLS=34.0.0

finish() { echo; read -r -p "Press Return to close." _ 2>/dev/null; exit "${1:-0}"; }
fail() { echo; echo "STOPPED: $1"; finish 1; }
version() { sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$CODE/launcher/AndroidManifest.xml"; }
git_me() { git -c user.name=local -c user.email=local@localhost "$@"; }
limit() { perl -e 'alarm shift; exec @ARGV' "$@"; }   # adb can hang on a sleeping TV

# Connects and checks it really is a Shield (your Firestick also has ADB on).
is_shield() {
  limit 8 adb connect "$1" >/dev/null 2>&1
  limit 8 adb -s "$1" shell getprop ro.product.model 2>/dev/null | grep -q SHIELD
}

# The Shield's address changes now and then, so: the one given, the last one that worked, then a search.
find_shield() {
  local c net
  for c in "$SHIELD" "$(cat "$OUT/shield-address" 2>/dev/null)"; do
    [ -n "$c" ] && is_shield "$c" && { TV="$c"; return 0; }
  done
  adb kill-server >/dev/null 2>&1; adb start-server >/dev/null 2>&1
  net="$(ipconfig getifaddr en0 || ipconfig getifaddr en1)"; net="${net%.*}"
  [ -n "$net" ] || return 1
  echo "Searching the network for the Shield..."
  for c in $( for i in $(seq 1 254); do (nc -z -G 1 "$net.$i" 5555 2>/dev/null && echo "$net.$i:5555") & done; wait ); do
    is_shield "$c" && { TV="$c"; return 0; }
  done
  return 1
}

# These three files run on your Mac during a build, next to your signing key. These are the versions that
# were checked (build.sh again on 15 Dec 2026 for 1.7.0: translation checks; and 21 Dec 2026 for 1.9.0: licence files);
# if the developer changes one, the update waits for a human to read it.
SCRIPTS_OK="d8275e93be83d0586a8463ef322be3ce11e82bca3469f234853731a7906e9383  launcher/build.sh
cb0a399b80d17bc744589c49a337e476e6fce53981fbf59977273decacfff10b  launcher/sign.sh
590468f6f5895853f7a46a92df015ff2cab4752724e8f83d727e0bf600d6a218  launcher/strip_mp.py"

CHANGES="$ROOT/shield-changes"
APPLY="$CHANGES/apply-shield-changes.py"

[ -d "$CODE" ] || fail "Can't find the source folder. Keep this script inside 'Vesper Shield fork'."
[ -f "$APPLY" ] || fail "Can't find the 'shield-changes' folder next to this script."
[ -x "$JAVA_HOME/bin/java" ] && [ -d "$ANDROID_HOME/build-tools/$BUILD_TOOLS" ] || fail "The Java or Android build tools aren't installed any more."
cd "$CODE" || fail "Can't open the source folder."

echo "Your version: $(version)"
echo "Checking the official Vesper for updates..."
git fetch -q origin main || fail "Couldn't reach GitHub. Check the internet connection."

# What's installed is the official version plus your changes: when neither changed, there's nothing to do.
numbers="$("$CHANGES/build-number.sh" "$CODE" origin/main 2>&1)" || fail "Can't number this build: $numbers."
export VERSION_NAME="${numbers% *}" VERSION_CODE="${numbers#* }"   # build.sh puts these in the app
key="$(git rev-parse origin/main) $(cat "$CHANGES"/*.java "$APPLY" "$CHANGES/build-number.sh" | shasum -a 256 | cut -c1-64)"
if [ -z "$REBUILD$NO_INSTALL" ] && [ "$(cat "$OUT/installed-key" 2>/dev/null)" = "$key" ]; then
  echo "You're already up to date. Nothing to do."; finish 0
fi

# Checked on the new version before any of it is used.
if [ "$(for f in launcher/build.sh launcher/sign.sh launcher/strip_mp.py; do echo "$(git show "origin/main:$f" | shasum -a 256 | cut -c1-64)  $f"; done)" != "$SCRIPTS_OK" ]; then
  fail "The developer changed the build scripts. Ask Claude to check them before updating."
fi

before="$(git rev-parse HEAD)"
fresh() { git checkout -q -f -- . && git clean -fdq -- launcher/src launcher/tests; }   # drops files a try added
undo() { fresh; git checkout -q -f -B shield "$before"; }

echo "Taking the new official version fresh..."
fresh
git checkout -q -f -B shield origin/main || { undo; fail "Couldn't switch to the new version."; }
[ -f "$OUT/local.keystore" ] && cp "$OUT/local.keystore" launcher/local.keystore
log="$(mktemp)"
jar="$ANDROID_HOME/platforms/android-30/android.jar"

# Fresh official source + the named changes, built and checked. Returns 0 when it all passes.
try() {
  fresh
  python3 -I "$APPLY" "$CODE" "$@" >/dev/null || return 1
  # The redirect to your own builds is in Http.get: it only counts while the updater asks through that
  grep -qF 'Http.get(RELEASE_API)' launcher/src/com/vesper/home/Updater.java ||
    { echo "The in-app updater no longer asks GitHub through Http.get, so it would look at the official builds." >"$log"; return 1; }
  launcher/build.sh >"$log" 2>&1 || return 1
  rm -rf launcher/build/test-classes && mkdir -p launcher/build/test-classes
  { javac -cp "launcher/build/classes:$jar" -d launcher/build/test-classes launcher/tests/RefreshRegression.java &&
    java -cp "launcher/build/test-classes:launcher/build/classes:$jar" com.vesper.home.RefreshRegression; } >>"$log" 2>&1
}

echo "Adding your changes on top..."
report="$(fresh && python3 -I "$APPLY" "$CODE" 2>&1)" || {
  echo "$report" | tail -3 | sed 's/^/  - /'; undo
  fail "The developer rewrote code the in-app updater needs. Nothing was changed. Ask Claude to fit it to the new version."
}
fits=($(echo "$report" | sed -n 's/^ok //p'))
skipped="$(echo "$report" | sed -n 's/^skip //p')"
fresh

echo "Building $VERSION_NAME with your changes..."
kept=("${fits[@]}")
if ! try "${kept[@]}"; then
  # Something no longer builds or passes Vesper's checks. Find which of your changes still do, one at a time.
  echo "Not everything fits the new version. Finding which of your changes still work (a few minutes)..."
  if ! try fork-updates; then
    tail -15 "$log"; undo
    fail "The new official version doesn't build or pass its checks here, even without your extras. Nothing changed. Ask Claude to look."
  fi
  kept=(fork-updates fork-address)
  for c in "${fits[@]}"; do
    case "$c" in fork-updates|fork-address) continue ;; esac   # always in
    if try "${kept[@]}" "$c"; then kept+=("$c"); else skipped+=$'\n'"$c: doesn't build or pass Vesper's checks with the new version"; fi
  done
  if ! try "${kept[@]}"; then
    tail -15 "$log"; undo
    fail "The final build failed. Nothing changed. Ask Claude to look."
  fi
fi
skipped="$(echo "$skipped" | sed '/^$/d')"

git add -A && git_me commit -q --allow-empty -m "Shield changes on Vesper $VERSION_NAME: ${kept[*]:-none}" || { undo; fail "Couldn't save the merged source."; }
[ -f "$OUT/local.keystore" ] || cp launcher/local.keystore "$OUT/local.keystore" || fail "Couldn't save your signing key."

new="$OUT/VesperHome-Shield.apk"
[ -f "$new" ] && ! cmp -s "$new" launcher/build/VesperHome.apk && cp "$new" "$OUT/VesperHome-Shield-previous.apk"
cp launcher/build/VesperHome.apk "$new"
printf '%s' "$skipped" >"$OUT/left-out"
echo "Built $VERSION_NAME."

summary() {
  echo
  echo "Your changes in this version: ${kept[*]:-none}"
  if [ -n "$skipped" ]; then
    echo "LEFT OUT this time (everything else is updated):"
    echo "$skipped" | sed 's/^/  - /'
    echo "  When convenient, ask Claude to bring these back. Running this again later is fine meanwhile."
  fi
}

[ -z "$NO_INSTALL" ] || { summary; echo "Not installing (NO_INSTALL)."; finish 0; }

find_shield || fail "Couldn't find the Shield. Check it's on, on the same Wi-Fi, with Network debugging on, then run this again."
# GitHub's copy of this build, or a newer one, that the Shield installed by itself: nothing to install.
installed="$(limit 8 adb -s "$TV" shell dumpsys package com.vesper.home 2>/dev/null | sed -n 's/.*versionCode=\([0-9]*\).*/\1/p' | head -1)"
if [ -z "$REBUILD" ] && [ "${installed:-0}" -ge "$VERSION_CODE" ] && [ -z "$(git -C "$ROOT" status --porcelain -- shield-changes)" ]; then
  echo "$TV" >"$OUT/shield-address"; echo "$key" >"$OUT/installed-key"
  echo "The Shield already has this version ($VERSION_NAME). Nothing to install."; summary; finish 0
fi
echo "Installing on the Shield at $TV..."
limit 120 adb -s "$TV" install -r "$new" || fail "The Shield refused the install. Your old version is still there."
echo "$TV" >"$OUT/shield-address"
git rev-parse HEAD >"$OUT/installed-commit"
echo "$key" >"$OUT/installed-key"
sleep 3
adb -s "$TV" shell input keyevent KEYCODE_HOME
summary
echo
echo "Done. The Shield is now on Vesper $VERSION_NAME."
finish 0
