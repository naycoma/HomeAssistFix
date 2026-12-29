#!/bin/sh
set -eu
adb() { "${ADB:-adb}" -s "${ANDROID_SERIAL:?Specify ANDROID_SERIAL}" "$@"; }
[ "$(adb get-state | tr -d '\r')" = device ] || exit 1
adb shell 'u=$(am get-current-user)
case "$u" in ""|*[!0-9]*) exit 1;; esac
echo user=$u
for k in ro.build.fingerprint ro.build.version.release ro.build.version.sdk ro.lineage.version ro.product.device; do
 echo "$k=$(getprop "$k")"
done
home=$(cmd package resolve-activity --brief --user "$u" -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1)
echo "HOME=$home"
for p in "${home%%/*}" com.android.systemui com.google.android.gms com.google.android.googlequicksearchbox; do
 echo "$p"
 pm path --user "$u" "$p" | head -1
 dumpsys package "$p" | grep -m1 versionName=
done
for k in search_all_entrypoints_enabled assist_long_press_home_enabled search_long_press_home_enabled assistant voice_interaction_service; do
 echo "$k=$(settings --user "$u" get secure "$k")"
done
for k in key_home_long_press_action key_home_double_tap_action; do
 content query --user "$u" --uri content://lineagesettings/system/$k --projection name:value
done
dumpsys window windows | grep -A4 -E "Window #.*(NavigationBar|Taskbar)" | grep -E "Window #|mOwnerUid"
cmd overlay lookup --user "$u" android android:bool/config_searchAllEntrypointsEnabledDefault
dumpsys activity service SystemUIService | grep -iE "LongPressHome|HomeButtonLongPress|TaskbarDelegate|NavigationBarController" || echo "No matching dump lines"'
