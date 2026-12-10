package io.searchforge;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** In-memory inverted index with BM25 ranking. */
public final class SearchIndex {
    private static final double K1 = 1.2;
    private static final double B = 0.75;

    private record Document(String id, List<String> terms) {}

    private final Map<String, Document> documents = new HashMap<>();
    private final Map<String, Map<String, Integer>> postings = new HashMap<>();
    private long totalTerms;

    public synchronized void index(String id, String text) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("document id must be non-empty");
        }
        if (text == null) {
            throw new IllegalArgumentException("document text cannot be null");
        }
        remove(id);
        List<String> terms = tokenize(text);
        Document document = new Document(id, terms);
        documents.put(id, document);
        totalTerms += terms.size();
        Map<String, Integer> frequencies = frequencies(terms);
        for (Map.Entry<String, Integer> entry : frequencies.entrySet()) {
            postings.computeIfAbsent(entry.getKey(), ignored -> new HashMap<>())
                    .put(id, entry.getValue());
        }
    }

    public synchronized boolean remove(String id) {
        Document old = documents.remove(id);
        if (old == null) {
            return false;
        }
        totalTerms -= old.terms().size();
        for (String term : frequencies(old.terms()).keySet()) {
            Map<String, Integer> termPostings = postings.get(term);
            termPostings.remove(id);
            if (termPostings.isEmpty()) {
                postings.remove(term);
            }
        }
        return true;
    }

    public synchronized List<SearchResult> search(String query, int limit) {
        if (query == null) {
            throw new IllegalArgumentException("query cannot be null");
        }
        if (limit <= 0 || documents.isEmpty()) {
            return List.of();
        }
        Set<String> terms = new HashSet<>(tokenize(query));
        if (terms.isEmpty()) {
            return List.of();
        }
        double averageLength = totalTerms == 0 ? 1.0
                : (double) totalTerms / documents.size();
        List<SearchResult> results = new ArrayList<>();
        for (Document document : documents.values()) {
            double score = 0.0;
            for (String term : terms) {
                Map<String, Integer> termPostings = postings.get(term);
                if (termPostings == null) {
                    continue;
                }
                Integer frequency = termPostings.get(document.id());
                if (frequency == null) {
                    continue;
                }
                double documentFrequency = termPostings.size();
                double idf = Math.log(1.0 + (documents.size() - documentFrequency + 0.5)
                        / (documentFrequency + 0.5));
                double lengthNorm = 1.0 - B + B * document.terms().size() / averageLength;
                double tf = frequency;
                score += idf * (tf * (K1 + 1.0)) / (tf + K1 * lengthNorm);
            }
            if (score > 0.0) {
                results.add(new SearchResult(document.id(), score));
            }
        }
        results.sort(Comparator.comparingDouble(SearchResult::score).reversed()
                .thenComparing(SearchResult::documentId));
        return List.copyOf(results.subList(0, Math.min(limit, results.size())));
    }

    public synchronized int size() {
        return documents.size();
    }

    public static List<String> tokenize(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT);
        String[] pieces = normalized.split("[^\\p{L}\\p{N}]+");
        List<String> terms = new ArrayList<>();
        for (String piece : pieces) {
            if (!piece.isBlank()) {
                terms.add(piece);
            }
        }
        return List.copyOf(terms);
    }

    private static Map<String, Integer> frequencies(List<String> terms) {
        Map<String, Integer> result = new HashMap<>();
        for (String term : terms) {
            result.merge(term, 1, Integer::sum);
        }
        return result;
    }
}
