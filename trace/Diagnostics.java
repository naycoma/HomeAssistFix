package dev.naycoma.homeassistfix;

import static de.robv.android.xposed.XposedHelpers.*;

import android.os.Bundle;
import android.content.Context;
import android.util.Log;
import android.view.KeyEvent;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

// Observers only. This entry point is packaged exclusively in the diagnostic APK.
public final class Diagnostics implements IXposedHookLoadPackage {
    private static final String TAG = "HomeAssistFix";

    @Override
    public void handleLoadPackage(LoadPackageParam pkg) {
        if (!Policy.matches(pkg.packageName, pkg.processName)) return;
        ClassLoader loader = pkg.classLoader;
        findAndHookMethod(Policy.ASSIST, loader, "shouldOverrideAssist", int.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        Log.i(TAG, "type=" + p.args[0] + " override=" + p.getResult()
                                + " starting=" + Policy.fromStartAssist(Thread.currentThread().getStackTrace()));
                    }
                });
        findAndHookMethod(Policy.ASSIST, loader, "startAssist", Context.class, Bundle.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam p) {
                        Bundle args = (Bundle) p.args[1];
                        Class<?> utils = findClass("com.android.internal.app.AssistUtils", loader);
                        String key = (String) getStaticObjectField(utils, "INVOCATION_TYPE_KEY");
                        Log.i(TAG, "startAssist type=" + (args == null ? -1 : args.getInt(key, -1)));
                    }
                });
        findAndHookMethod(Policy.SYSTEM_UI + ".LauncherProxyService$1", loader, "sendEvent",
                int.class, int.class, int.class, int.class, int.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        if ((int) p.args[1] != KeyEvent.KEYCODE_HOME) return;
                        Log.i(TAG, "HOME action=" + p.args[0] + " display=" + p.args[2]
                                + " repeat=" + p.args[3] + " flags=" + p.args[4]
                                + " accepted=" + p.getResult());
                    }
                });
    }
}
