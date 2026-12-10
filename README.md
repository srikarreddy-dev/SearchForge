# SearchForge

An educational full-text search engine in Java. It builds an in-memory inverted index and ranks documents using BM25.

## Build and test

    mkdir -p build/classes
    javac -Xlint:all -Werror -d build/classes $(find src -name '*.java')
    java -ea -cp build/classes io.searchforge.SearchIndexTest

## v0.1.0

- Unicode-aware NFKC tokenization.
- Inverted postings with per-document term frequencies.
- BM25 ranking with stable document-ID tie-breaking.
- Re-index and delete support with posting cleanup.
- Java 17 and 21 CI; no third-party dependencies.

The index is in-memory and single-process. Phrase queries, stemming, stop words, persistence, incremental segment merging, distributed search and concurrent snapshot isolation are not implemented. BM25 parameters are fixed educational defaults; no relevance dataset or production search-quality claim is made.
