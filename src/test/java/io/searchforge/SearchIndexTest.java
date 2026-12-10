package io.searchforge;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class SearchIndexTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) throws IOException {
        SearchIndex index = new SearchIndex();
        index.index("short", "java");
        index.index("guide", "Java search engine search ranking");
        index.index("other", "distributed systems and queues");
        List<SearchResult> results = index.search("java search", 10);
        check(results.size() == 2, "expected two matching documents");
        check(results.get(0).documentId().equals("guide"), "BM25 should rank the more relevant guide first");
        check(results.get(0).score() > results.get(1).score(), "scores should be ordered descending");
        check(index.search("unknown", 10).isEmpty(), "unknown term should not match");
        check(index.search("java", 0).isEmpty(), "zero limit should return no results");
        check(index.search("java", 1).size() == 1, "limit should be respected");

        index.index("short", "database internals");
        check(index.search("java", 10).size() == 1, "re-index should remove old postings");
        check(index.search("database", 10).get(0).documentId().equals("short"), "new terms should be indexed");
        check(index.remove("short"), "existing document should be removed");
        check(!index.remove("short"), "second removal should report absent");
        check(index.size() == 2, "document count should remain correct");

        List<String> tokens = SearchIndex.tokenize("Ｃafé, naïve-42");
        check(tokens.contains("café") && tokens.contains("naïve") && tokens.contains("42"),
                "NFKC, Unicode and numeric tokenization should work");
        boolean rejected = false;
        try {
            index.index("bad", null);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        check(rejected, "null document text should be rejected");

        Path snapshot = Files.createTempFile("searchforge-", ".bin");
        try {
            index.index("guide", "reliable search engine");
            index.save(snapshot);
            SearchIndex loaded = SearchIndex.load(snapshot);
            check(loaded.size() == index.size(), "snapshot should preserve document count");
            check(loaded.search("reliable", 5).get(0).documentId().equals("guide"),
                    "snapshot should rebuild searchable postings");
            byte[] bytes = Files.readAllBytes(snapshot);
            bytes[0] ^= 1;
            Files.write(snapshot, bytes);
            boolean corruptRejected = false;
            try {
                SearchIndex.load(snapshot);
            } catch (IOException expected) {
                corruptRejected = true;
            }
            check(corruptRejected, "corrupt snapshot header must be rejected");
        } finally {
            Files.deleteIfExists(snapshot);
        }
        SearchIndex phrase = new SearchIndex();
        phrase.index("a", "red blue green");
        phrase.index("b", "blue red");
        phrase.index("c", "red");
        check(phrase.search("red blue", 10, SearchIndex.Mode.ANY).size() == 3, "ANY");
        check(phrase.search("red blue", 10, SearchIndex.Mode.ALL).size() == 2, "ALL");
        check(phrase.search("red blue", 10, SearchIndex.Mode.PHRASE).get(0).documentId().equals("a"), "PHRASE");
        check(phrase.search("red blue", 10, SearchIndex.Mode.PHRASE).size() == 1, "phrase order");
        phrase.index("a", "red red blue");
        check(phrase.search("red red", 10, SearchIndex.Mode.PHRASE).size() == 1, "repeated phrase");
        phrase.remove("a");
        check(phrase.search("red red", 10, SearchIndex.Mode.PHRASE).isEmpty(), "positions removed");
        phrase.index("b", "green red blue");
        check(phrase.search("red blue", 10, SearchIndex.Mode.PHRASE).get(0).documentId().equals("b"), "positions rebuilt");
        System.out.println("PASS: BM25 index, updates, deletion, Unicode, snapshot round-trip and corruption rejection");
    }
}
