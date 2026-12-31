package com.electrifiedded.thetitans.util.perf;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Dev diagnostics (-Dthetitans.itemtrace=true): counts EntityItem spawns per call site, logs the top every 400 calls. */
public final class ItemSpawnTrace {
    public static final boolean ON = Boolean.getBoolean("thetitans.itemtrace");
    private static final Map<String, Integer> counts = new HashMap<>();
    private static int total;

    public static void record() {
        String key = StackWalker.getInstance().walk(s -> s.skip(2).limit(7).map(f -> f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1) + "." + f.getMethodName() + ":" + f.getLineNumber()).collect(Collectors.joining(" < ")));
        counts.merge(key, 1, Integer::sum);
        if (++total % 400 == 0) {
            StringBuilder sb = new StringBuilder("[ItemSpawnTrace] total=" + total);
            counts.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(8).forEach(e -> sb.append("\n  ").append(e.getValue()).append(" ").append(e.getKey()));
            org.apache.logging.log4j.LogManager.getLogger("thetitans").info(sb.toString());
        }
    }
}
