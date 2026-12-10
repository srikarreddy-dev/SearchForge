package io.searchforge;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** In-memory inverted index with BM25 ranking and an explicit snapshot format. */
public final class SearchIndex {
    private static final double K1 = 1.2;
    private static final double B = 0.75;
    private static final byte[] MAGIC = "SFORGE02".getBytes(StandardCharsets.US_ASCII);
    private static final int MAX_DOCUMENTS = 1_000_000;
    private static final int MAX_STRING_BYTES = 64 * 1024 * 1024;

    private record Document(String id, String text, List<String> terms) {}

    private final Map<String, Document> documents = new HashMap<>();
    private final Map<String, Map<String, Integer>> postings = new HashMap<>();
    private final Map<String, Map<String, List<Integer>>> positions = new HashMap<>();
    private long totalTerms;

    public synchronized void index(String id, String text) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("document id must be non-empty");
        if (text == null) throw new IllegalArgumentException("document text cannot be null");
        remove(id);
        List<String> terms = tokenize(text);
        Document document = new Document(id, text, terms);
        documents.put(id, document);
        totalTerms += terms.size();
        for (int i = 0; i < terms.size(); i++) {
            positions.computeIfAbsent(terms.get(i), ignored -> new HashMap<>())
                .computeIfAbsent(id, ignored -> new ArrayList<>()).add(i);
        }
        Map<String, Integer> frequencies = frequencies(terms);
        for (Map.Entry<String, Integer> entry : frequencies.entrySet()) {
            postings.computeIfAbsent(entry.getKey(), ignored -> new HashMap<>()).put(id, entry.getValue());
        }
    }

    public synchronized boolean remove(String id) {
        Document old = documents.remove(id);
        if (old == null) return false;
        totalTerms -= old.terms().size();
        for (String term : frequencies(old.terms()).keySet()) {
            Map<String, Integer> termPostings = postings.get(term);
            termPostings.remove(id);
            var positional = positions.get(term);
            positional.remove(id);
            if (positional.isEmpty()) positions.remove(term);
            if (termPostings.isEmpty()) postings.remove(term);
        }
        return true;
    }

    public synchronized List<SearchResult> search(String query, int limit) {
        if (query == null) throw new IllegalArgumentException("query cannot be null");
        if (limit <= 0 || documents.isEmpty()) return List.of();
        Set<String> terms = new HashSet<>(tokenize(query));
        if (terms.isEmpty()) return List.of();
        double averageLength = totalTerms == 0 ? 1.0 : (double) totalTerms / documents.size();
        List<SearchResult> results = new ArrayList<>();
        Set<String> candidates = new HashSet<>();
        for (String term : terms) {
            var matches = postings.get(term);
            if (matches != null) candidates.addAll(matches.keySet());
        }
        for (String id : candidates) {
            Document document = documents.get(id);
            double score = 0.0;
            for (String term : terms) {
                Map<String, Integer> termPostings = postings.get(term);
                if (termPostings == null) continue;
                Integer frequency = termPostings.get(document.id());
                if (frequency == null) continue;
                double documentFrequency = termPostings.size();
                double idf = Math.log(1.0 + (documents.size() - documentFrequency + 0.5)
                        / (documentFrequency + 0.5));
                double lengthNorm = 1.0 - B + B * document.terms().size() / averageLength;
                double tf = frequency;
                score += idf * (tf * (K1 + 1.0)) / (tf + K1 * lengthNorm);
            }
            if (score > 0.0) results.add(new SearchResult(document.id(), score));
        }
        results.sort(Comparator.comparingDouble(SearchResult::score).reversed()
                .thenComparing(SearchResult::documentId));
        return List.copyOf(results.subList(0, Math.min(limit, results.size())));
    }

    public enum Mode { ANY, ALL, PHRASE }

    public synchronized List<SearchResult> search(String query, int limit, Mode mode) {
        java.util.Objects.requireNonNull(mode);
        if (limit <= 0) return List.of();
        List<String> terms = tokenize(java.util.Objects.requireNonNull(query));
        if (terms.isEmpty()) return List.of();
        List<SearchResult> ranked = search(query, documents.size());
        return ranked.stream().filter(result -> {
            List<String> tokens = documents.get(result.documentId()).terms();
            return switch (mode) {
                case ANY -> true;
                case ALL -> new HashSet<>(tokens).containsAll(terms);
                case PHRASE -> matchesPhrase(result.documentId(), terms);
            };
        }).limit(limit).toList();
    }

    private boolean matchesPhrase(String id, List<String> terms) {
        var first = positions.get(terms.get(0));
        if (first == null || !first.containsKey(id)) return false;
        for (int start : first.get(id)) {
            boolean match = true;
            for (int offset = 1; offset < terms.size(); offset++) {
                var map = positions.get(terms.get(offset));
                var offsets = map == null ? null : map.get(id);
                if (offsets == null || java.util.Collections.binarySearch(offsets, start + offset) < 0) {
                    match = false;
                    break;
                }
            }
            if (match) return true;
        }
        return false;
    }

    public synchronized int size() { return documents.size(); }

    public synchronized void save(Path target) throws IOException {
        Path absolute = target.toAbsolutePath();
        Path parent = absolute.getParent();
        if (parent == null) throw new IOException("snapshot path has no parent");
        Files.createDirectories(parent);
        Path temp = Files.createTempFile(parent, absolute.getFileName().toString() + ".tmp-", ".part");
        try {
            try (DataOutputStream output = new DataOutputStream(Files.newOutputStream(temp,
                    StandardOpenOption.WRITE))) {
                output.write(MAGIC);
                output.writeInt(documents.size());
                for (Document document : documents.values().stream()
                        .sorted(Comparator.comparing(Document::id)).toList()) {
                    writeString(output, document.id());
                    writeString(output, document.text());
                }
                output.flush();
            }
            try {
                Files.move(temp, absolute, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static SearchIndex load(Path source) throws IOException {
        SearchIndex index = new SearchIndex();
        try (DataInputStream input = new DataInputStream(Files.newInputStream(source))) {
            byte[] magic = input.readNBytes(MAGIC.length);
            if (!java.util.Arrays.equals(magic, MAGIC)) throw new IOException("invalid SearchForge snapshot header");
            int count = input.readInt();
            if (count < 0 || count > MAX_DOCUMENTS) throw new IOException("invalid document count");
            for (int i = 0; i < count; i++) {
                String id = readString(input);
                String text = readString(input);
                try {
                    if (index.documents.containsKey(id)) throw new IOException("duplicate document ID");
                    index.index(id, text);
                } catch (IllegalArgumentException invalid) {
                    throw new IOException("invalid document in snapshot", invalid);
                }
            }
            if (input.read() != -1) throw new IOException("trailing bytes after snapshot");
        } catch (EOFException truncated) {
            throw new IOException("truncated SearchForge snapshot", truncated);
        }
        return index;
    }

    public static List<String> tokenize(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        String[] pieces = normalized.split("[^\\p{L}\\p{N}]+");
        List<String> terms = new ArrayList<>();
        for (String piece : pieces) if (!piece.isBlank()) terms.add(piece);
        return List.copyOf(terms);
    }

    private static Map<String, Integer> frequencies(List<String> terms) {
        Map<String, Integer> result = new HashMap<>();
        for (String term : terms) result.merge(term, 1, Integer::sum);
        return result;
    }

    private static void writeString(DataOutputStream output, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_STRING_BYTES) throw new IOException("snapshot string exceeds size limit");
        output.writeInt(bytes.length);
        output.write(bytes);
    }

    private static String readString(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > MAX_STRING_BYTES) throw new IOException("invalid snapshot string length");
        byte[] bytes = input.readNBytes(length);
        if (bytes.length != length) throw new EOFException("truncated snapshot string");
        return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
    }
}
