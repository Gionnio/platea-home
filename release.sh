#!/usr/bin/env bash
# Prepares a public release: the APK with the default config and latest.json, which every Platea Home reads to update
# itself (Update.java). Raise versionCode and versionName in app/AndroidManifest.xml first.
#   ./release.sh                         builds and checks, publishes nothing
#   ./release.sh --publish "<notes>"     also creates the GitHub release v<version>
# It must be signed with the key of the published APKs: with another one no TV could update.
set -euo pipefail
cd "$(dirname "$0")"
REPO=Gionnio/platea-home
BT="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}/build-tools/36.0.0"
[ -f "${KEYSTORE:-keys/platea-home.keystore}" ] || { echo "[!!] Signing key not found"; exit 1; }
CONFIG=config/default.json ./build.sh
APK=build/platea-home.apk
OLD="$(mktemp)"; trap 'rm -f "$OLD"' EXIT
curl -fsSL "https://github.com/$REPO/releases/latest/download/latest.json" -o "$OLD" 2>/dev/null || : > "$OLD"
CERT="$("$BT/apksigner" verify --print-certs "$APK" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1)"
BADGING="$("$BT/aapt2" dump badging "$APK" | head -1)"
python3 - "$APK" "$CERT" "$BADGING" "$OLD" <<'PY'
import hashlib, json, re, sys
apk, cert, badging, old = sys.argv[1:]
data = open(apk, "rb").read()
new = {"versionCode": int(re.search(r"versionCode='(\d+)'", badging)[1]), "versionName": re.search(r"versionName='([^']+)'", badging)[1],
       "file": "platea-home.apk", "size": len(data), "sha256": hashlib.sha256(data).hexdigest(), "cert": cert}
text = open(old).read().strip()
if text:
    was = json.loads(text)
    if was["versionCode"] >= new["versionCode"]: sys.exit(f"[!!] {new['versionName']} is not newer than the published {was['versionName']}: raise versionCode")
    if was["cert"] != cert: sys.exit("[!!] Signed with another key than the published APK")
json.dump(new, open("build/latest.json", "w"), indent=2)
print(f"[OK] build/latest.json: {new['versionName']} ({new['versionCode']}), {new['size']} bytes")
PY
if [ "${1:-}" = "--publish" ]; then
  [ -n "${2:-}" ] || { echo "[!!] Write the release notes: ./release.sh --publish \"<notes>\""; exit 1; }
  V="$(python3 -c "import json;print(json.load(open('build/latest.json'))['versionName'])")"
  gh release create "v$V" "$APK" build/latest.json --repo "$REPO" --title "Platea Home $V" --notes "$2" --latest
  echo "[OK] Published v$V"
fi
