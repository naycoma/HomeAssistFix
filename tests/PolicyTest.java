package dev.naycoma.homeassistfix;

public final class PolicyTest {
    public static void main(String[] args) {
        String ui = Policy.SYSTEM_UI;
        assert Policy.matches(ui, ui);
        assert !Policy.matches(ui, ui + ":other");
        assert !Policy.matches("android", ui);
        StackTraceElement[] start = {
            new StackTraceElement("other", "helper", null, 1),
            new StackTraceElement(Policy.ASSIST, "startAssist", null, 2)
        };
        StackTraceElement[] other = {
            new StackTraceElement(Policy.ASSIST, "shouldOverrideAssist", null, 1),
            new StackTraceElement("other", "startAssist", null, 2)
        };
        int count = 0;
        for (int mask = 0; mask < 8; mask++) {
            for (int setting : new int[]{-1, 0, 1, 2}) {
                boolean original = (mask & 1) != 0;
                int invocation = (mask & 2) != 0 ? 42 : 43;
                StackTraceElement[] stack = (mask & 4) != 0 ? start : other;
                int[] reads = {0};
                boolean result = Policy.shouldBypass(original, invocation, 42, () -> {
                    assert (original && invocation == 42);
                    return Policy.fromStartAssist(stack);
                }, () -> {
                    reads[0]++;
                    return setting;
                });
                assert result == (mask == 7 && setting == 0);
                assert reads[0] == (mask == 7 ? 1 : 0);
                count++;
            }
        }
        System.out.println("Passed " + count + " routing cases and process checks");
    }
}
