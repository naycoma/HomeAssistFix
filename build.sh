#!/bin/bash
set -euo pipefail
sdk=${ANDROID_HOME:?}
bt=${BUILD_TOOLS:-$sdk/build-tools/35.0.0}
android=$sdk/platforms/android-35/android.jar
version_args=()
if [[ $# -ne 0 ]]; then
    # Fixed-width components preserve Android update ordering across releases.
    component='(0|[1-9][0-9]{0,2})'
    if [[ $# != 1 || ! $1 =~ ^v${component}\.${component}\.${component}$ ]]; then
        echo 'Expected vMAJOR.MINOR.PATCH (0..999 per component, no leading zeros)' >&2
        exit 2
    fi
    code=$((BASH_REMATCH[1] * 1000000 + BASH_REMATCH[2] * 1000 + BASH_REMATCH[3] + 1))
    version_args=(--replace-version --version-code "$code" --version-name "${1#v}")
fi
cd "$(dirname "$0")"
./test.sh
cd build
if ! test -f api.jar; then
    curl -fsSL https://raw.githubusercontent.com/rovo89/XposedBridge/gh-pages/de/robv/android/xposed/api/82/api-82.jar -o api.jar
fi
echo 'f48c635f1c7469fdec0e00ad2ea0b7a6b2f5b55065784a35b7ca3a84615e8e25  api.jar' | sha256sum -c -
if ! test -f debug.jks; then
    keytool -genkeypair -keystore debug.jks -alias debug -storepass android -keypass android -keyalg RSA -validity 3650 -dname CN=Debug
fi
work=$(mktemp -d "$PWD/work.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
for mode in homeassistfix homeassistfix-trace; do
    source=../src/Hooks.java
    assets=../assets
    resources=(-S ../res)
    if [[ $mode == homeassistfix-trace ]]; then
        source=../trace/Diagnostics.java
        assets=../trace/assets
        resources=(-S ../trace/res -S ../res)
    fi
    out="$work/$mode"
    mkdir -p "$out/classes"
    javac --release 8 -classpath "$android:api.jar" -d "$out/classes" ../src/Policy.java "$source"
    "$bt/d8" --min-api 35 --lib "$android" --classpath api.jar --output "$out" \
        "$out"/classes/dev/naycoma/homeassistfix/*.class
    "$bt/aapt" package -f "${version_args[@]}" -M ../AndroidManifest.xml "${resources[@]}" -A "$assets" \
        -I "$android" -F "$out/unsigned.apk"
    (cd "$out" && "$bt/aapt" add unsigned.apk classes.dex)
    "$bt/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
    "$bt/apksigner" sign --ks debug.jks --ks-pass pass:android --out "$out/$mode.apk" "$out/aligned.apk"
    "$bt/apksigner" verify "$out/$mode.apk"
    "$bt/zipalign" -c 4 "$out/$mode.apk"
    cmp "$assets/xposed_init" <(unzip -p "$out/$mode.apk" assets/xposed_init)
    if [[ $mode == homeassistfix ]]; then
        mv "$out/aligned.apk" homeassistfix-unsigned.apk
    fi
    mv "$out/$mode.apk" "$mode.apk"
    if [[ -f "$out/$mode.apk.idsig" ]]; then
        mv "$out/$mode.apk.idsig" "$mode.apk.idsig"
    fi
    sha256sum "$mode.apk"
done
