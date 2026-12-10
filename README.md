# SearchForge

## v0.9.0 development preview

Weighted field search, relevance metrics (recall, MRR, nDCG), synthetic evaluation and snapshot validation improvements. See [milestones and limits](docs/v0.9.md). AI-assisted educational implementation.

## v0.4.0 milestone

Search now scores the union of matching postings rather than all documents. Positional postings support phrase matching without scanning document token lists. Snapshot format remains compatible; positions are rebuilt on load.

## v0.3.0 milestone

Explicit ANY/ALL/PHRASE modes via search(query, limit, mode). Phrase matching checks contiguous normalized tokens; BM25 ranks candidates. No Boolean expression parser or positional index yet.

An educational full-text search engine in Java. It builds an in-memory inverted index, ranks documents using BM25 and can persist/rebuild the index through a versioned binary snapshot.

## Build and test

    mkdir -p build/classes
    javac -Xlint:all -Werror -d build/classes $(find src -name '*.java')
    java -ea -cp build/classes io.searchforge.SearchIndexTest

## v0.2.0

- Unicode-aware NFKC tokenization and inverted postings.
- BM25 ranking with stable document-ID tie-breaking.
- Re-index and delete support with posting cleanup.
- Versioned binary snapshots with length checks and corruption rejection.
- Atomic snapshot replacement when supported by the filesystem.
- Java 17 and 21 CI; no third-party dependencies.

The index remains single-process and in-memory between snapshots. Phrase queries, stemming, stop words, query parsing, incremental segments, distributed search and relevance datasets are not implemented. Snapshot files are not authenticated and should not be loaded from untrusted sources.
