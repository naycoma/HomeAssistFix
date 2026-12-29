#!/usr/bin/env bash
set -euo pipefail
umask 077
tag=${1:?Expected release tag}
[[ $tag =~ ^v[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}$ ]] || exit 2
bt=${BUILD_TOOLS:-$ANDROID_HOME/build-tools/35.0.0}
: "${KEYSTORE_BASE64:?}" "${KEYSTORE_PASSWORD:?}" "${KEY_ALIAS:?}" "${KEY_PASSWORD:?}"
key=$(mktemp)
trap 'rm -f "$key"' EXIT
printf '%s' "$KEYSTORE_BASE64" | base64 --decode > "$key"
unset KEYSTORE_BASE64
mkdir -p build/release
apk="HomeAssistFix-${tag#v}.apk"
"$bt/apksigner" sign --ks "$key" --ks-key-alias "$KEY_ALIAS" \
    --ks-pass env:KEYSTORE_PASSWORD --key-pass env:KEY_PASSWORD \
    --out "build/release/$apk" build/homeassistfix-unsigned.apk
unset KEYSTORE_PASSWORD KEY_PASSWORD
cd build/release
"$bt/apksigner" verify --verbose --print-certs "$apk"
"$bt/zipalign" -c 4 "$apk"
metadata=$("$bt/aapt" dump badging "$apk")
[[ "$metadata" == "package: name='dev.naycoma.homeassistfix' "* && "$metadata" == *"versionName='${tag#v}'"* ]]
[[ $(unzip -p "$apk" assets/xposed_init) == dev.naycoma.homeassistfix.Hooks ]]
sha256sum "$apk" > "$apk.sha256"
