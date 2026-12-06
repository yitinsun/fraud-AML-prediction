package com.yitinsun.framl.batchgraph;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GraphScore {
    private GraphScore() {
    }

    public static int minHops(Map<String, List<String>> edges, Set<String> sar, String start) {
        if (sar.contains(start)) {
            return 0;
        }
        ArrayDeque<String> queue = new ArrayDeque<>();
        Map<String, Integer> dist = new HashMap<>();
        queue.add(start);
        dist.put(start, 0);
        while (!queue.isEmpty()) {
            String current = queue.remove();
            int next = dist.get(current) + 1;
            if (next > 4) {
                return -1;
            }
            for (String neighbor : edges.getOrDefault(current, List.of())) {
                if (dist.containsKey(neighbor)) {
                    continue;
                }
                if (sar.contains(neighbor)) {
                    return next;
                }
                dist.put(neighbor, next);
                queue.add(neighbor);
            }
        }
        return -1;
    }

    public static double gnn(double fanIn, double sharedDevices, int hops) {
        double hopTerm = hops < 0 ? 0 : 0.20 / hops;
        return Math.min(1, 0.05 * fanIn + 0.05 * sharedDevices + hopTerm);
    }
}
