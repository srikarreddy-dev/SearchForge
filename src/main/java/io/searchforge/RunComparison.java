package io.searchforge;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Offline relevance comparison for the same explicit judgment set. */
public final class RunComparison {
    private RunComparison() {}
    public record Delta(double baselineNdcg, double candidateNdcg, boolean passed) {}
    public static Map<String, Delta> compare(Map<String, List<String>> baseline,
            Map<String, List<String>> candidate, Map<String, Map<String, Integer>> judgments,
            int k, double maxDrop) {
        if (!Double.isFinite(maxDrop) || maxDrop < 0 || maxDrop > 1
                || judgments.isEmpty() || judgments.size() > 10000
                || !baseline.keySet().equals(judgments.keySet())
                || !candidate.keySet().equals(judgments.keySet())) {
            throw new IllegalArgumentException("invalid comparison contract");
        }
        var result = new TreeMap<String, Delta>();
        for (var entry : judgments.entrySet()) {
            String query = entry.getKey();
            if (entry.getValue().isEmpty()) throw new IllegalArgumentException("missing judgments");
            double before = Relevance.evaluate(baseline.get(query), entry.getValue(), k).ndcg();
            double after = Relevance.evaluate(candidate.get(query), entry.getValue(), k).ndcg();
            result.put(query, new Delta(before, after, before - after <= maxDrop + 1e-12));
        }
        return java.util.Collections.unmodifiableMap(result);
    }
}
