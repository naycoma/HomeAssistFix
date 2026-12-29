package dev.naycoma.homeassistfix;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

final class Policy {
    static final String SYSTEM_UI = "com.android.systemui";
    static final String ASSIST = SYSTEM_UI + ".assist.AssistManager";

    private Policy() {}

    static boolean matches(String pkg, String process) {
        return SYSTEM_UI.equals(pkg) && SYSTEM_UI.equals(process);
    }

    // NavBarHelper also calls shouldOverrideAssist to configure the navigation bar.
    static boolean fromStartAssist(StackTraceElement[] stack) {
        for (StackTraceElement frame : stack) {
            if (ASSIST.equals(frame.getClassName()) && "startAssist".equals(frame.getMethodName())) {
                return true;
            }
        }
        return false;
    }

    static boolean shouldBypass(boolean original, int invocation, int home,
            BooleanSupplier starting, IntSupplier searchEnabled) {
        return original && invocation == home && starting.getAsBoolean()
                && searchEnabled.getAsInt() == 0;
    }
}
