# HomeAssistFix

## TL;DR

LineageOS 24.0 の3ボタンナビゲーションで、囲って検索がオフのときにホーム長押しで既定のアシスタントが起動しない問題を修正する LSPosed モジュールです。ホーム長押しの設定は「検索アシスタント」のまま、SystemUI が Launcher に起動を委ねる判定だけを変更します。

**スコープ**　`com.android.systemui` のみ（Xposed API 82）

## Background

LineageOS 24.0 では、囲って検索を無効にした状態でホームボタンの長押しに「検索アシスタント」を割り当てても、既定のアシスタントが起動しない問題があります。

一方、同じアクションをホームボタンのダブルタップに割り当てた場合は正常に起動します。

同じアクションでも、[PhoneWindowManager](https://github.com/LineageOS/android_frameworks_base/blob/a13cf5bff16adc794aabde96c1855f2851fcbd4f/services/core/java/com/android/server/policy/PhoneWindowManager.java#L2514-L2531) が SystemUI に渡す起動種別は異なります。ダブルタップは `INVOCATION_TYPE_UNKNOWN`、長押しは `INVOCATION_TYPE_HOME_BUTTON_LONG_PRESS` です。

[AssistManager.startAssist](https://github.com/LineageOS/android_frameworks_base/blob/a13cf5bff16adc794aabde96c1855f2851fcbd4f/packages/SystemUI/src/com/android/systemui/assist/AssistManager.java#L318) は、Launcher が引き受けると指定した起動種別なら、処理を委譲した時点で終了します。実機ではホーム長押しを受けた Launcher3 が `Contextual Search invocation failed: setting disabled` を記録して処理を中止しました。SystemUI には、委譲先が処理を中止した場合に既定のアシスタントを起動する経路がありません。

## How It Works

[フック](src/Hooks.java) は `AssistManager.shouldOverrideAssist(int)` の戻り値を、次の[条件](src/Policy.java)がすべて揃ったときだけ `true` から `false` に変更します。

- 起動種別が `INVOCATION_TYPE_HOME_BUTTON_LONG_PRESS`
- 呼び出しスタックに `AssistManager.startAssist` がある
- 現在のユーザーの `SEARCH_ALL_ENTRYPOINTS_ENABLED` が `0`（未設定時は ROM の `config_searchAllEntrypointsEnabledDefault` を参照）

これで Launcher への委譲をスキップし、SystemUI がそのまま既定のアシスタントを起動します。キーイベントの再送や設定の書き換えは行いません。

対象ビルドでは `shouldOverrideAssist(Bundle)` がインライン化されています。`int` 版は [NavBarHelper](https://github.com/LineageOS/android_frameworks_base/blob/a13cf5bff16adc794aabde96c1855f2851fcbd4f/packages/SystemUI/src/com/android/systemui/navigationbar/NavBarHelper.java#L494) も長押し設定の判定に使うため、`startAssist` を経由しない呼び出しでは元の戻り値を保持します。

## Build

JDK 21、Android SDK Platform 35、Build Tools 35.0.0 を使用します。`ANDROID_HOME` に SDK のルートを指定してください。

```sh
./build.sh
```

テストの通過後、通常版は `build/homeassistfix.apk`、診断版は `build/homeassistfix-trace.apk` に出力されます。どちらもデバッグ署名付きです。

## Test Status

LineageOS 24.0（2026-12-24 Nightly）で問題を再現しました。

## Reference Patch

[assist-trial.patch](assist-trial.patch) は、LineageOS を自分でビルドする人向けの参考差分です。**HomeAssistFix の APK には含まれず、モジュールを有効にしても ROM にパッチは適用されません。**

この差分では、SystemUI の `AssistManager.java` で `shouldOverrideAssist(Bundle)` を直接変更します。アシスタント起動時の委譲判定だけを変更できるため、モジュールで行っている呼び出しスタックの確認は不要です。差分を適用した ROM は実機未検証です。

## License

MIT (code). Documentation CC BY 4.0.
