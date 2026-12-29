package dev.naycoma.homeassistfix;

import static de.robv.android.xposed.XposedHelpers.*;

import android.content.Context;
import android.provider.Settings;
import android.util.Log;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public final class Hooks implements IXposedHookLoadPackage {
    private static final String TAG = "HomeAssistFix";

    @Override
    public void handleLoadPackage(LoadPackageParam pkg) {
        if (!Policy.matches(pkg.packageName, pkg.processName)) return;
        try {
            Class<?> utils = findClass("com.android.internal.app.AssistUtils", pkg.classLoader);
            int home = getStaticIntField(utils, "INVOCATION_TYPE_HOME_BUTTON_LONG_PRESS");
            String setting = (String) getStaticObjectField(Settings.Secure.class,
                    "SEARCH_ALL_ENTRYPOINTS_ENABLED");
            findAndHookMethod(Policy.ASSIST, pkg.classLoader, "shouldOverrideAssist", int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            if (p.hasThrowable()) return;
                            try {
                                if (Policy.shouldBypass(Boolean.TRUE.equals(p.getResult()),
                                        (int) p.args[0], home,
                                        () -> Policy.fromStartAssist(Thread.currentThread().getStackTrace()),
                                        () -> readSearchSetting(p.thisObject, setting))) {
                                    p.setResult(false);
                                }
                            } catch (RuntimeException | LinkageError
                                    | ClassNotFoundError | InvocationTargetError e) {
                                Log.w(TAG, "Keeping original assistant routing", e);
                            }
                        }
                    });
        } catch (RuntimeException | LinkageError | ClassNotFoundError | InvocationTargetError e) {
            Log.w(TAG, "Unsupported SystemUI, hook disabled", e);
        }
    }

    // Mirror NavBarHelper's current user and overlay default on every invocation.
    private static int readSearchSetting(Object manager, String name) {
        Context context = (Context) getObjectField(manager, "mContext");
        int user = (int) callMethod(getObjectField(manager, "mUserTracker"), "getUserId");
        int id = context.getResources().getIdentifier(
                "config_searchAllEntrypointsEnabledDefault", "bool", "android");
        if (user < 0 || id == 0) return -1;
        int fallback = context.getResources().getBoolean(id) ? 1 : 0;
        return (int) callStaticMethod(Settings.Secure.class, "getIntForUser",
                context.getContentResolver(), name, fallback, user);
    }
}
