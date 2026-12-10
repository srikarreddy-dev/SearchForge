package io.searchforge;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.Comparator;

/** Field-specific BM25 fusion with explicit positive weights. */
public final class FieldIndex {
    private final Map<String, SearchIndex> fields = new java.util.TreeMap<>();
    private final Map<String, Double> weights = new java.util.TreeMap<>();

    public FieldIndex(Map<String, Double> configuration) {
        if (configuration.isEmpty() || configuration.size() > 32) throw new IllegalArgumentException("invalid field count");
        for (var entry : configuration.entrySet()) {
            if (entry.getKey().isBlank() || !Double.isFinite(entry.getValue()) ||
                entry.getValue() <= 0 || entry.getValue() > 1000) throw new IllegalArgumentException("invalid field weight");
            weights.put(entry.getKey(), entry.getValue());
            fields.put(entry.getKey(), new SearchIndex());
        }
    }

    public synchronized void index(String id, Map<String, String> values) {
        if (id == null || id.isBlank() || !fields.keySet().containsAll(values.keySet()) ||
            values.values().stream().anyMatch(java.util.Objects::isNull)) throw new IllegalArgumentException("invalid document");
        for (var entry : fields.entrySet()) entry.getValue().index(id, values.getOrDefault(entry.getKey(), ""));
    }

    public synchronized void remove(String id) {
        for (var index : fields.values()) index.remove(id);
    }

    public synchronized List<SearchResult> search(String query, int limit) {
        if (limit <= 0) return List.of();
        Map<String, Double> scores = new HashMap<>();
        for (var entry : fields.entrySet()) {
            for (var result : entry.getValue().search(query, entry.getValue().size())) {
                scores.merge(result.documentId(), result.score() * weights.get(entry.getKey()), Double::sum);
            }
        }
        var results = new ArrayList<SearchResult>();
        scores.forEach((id,score) -> results.add(new SearchResult(id,score)));
        results.sort(Comparator.comparingDouble(SearchResult::score).reversed().thenComparing(SearchResult::documentId));
        return List.copyOf(results.subList(0, Math.min(limit, results.size())));
    }
}
