# SearchForge

[Product guide and edition roadmap](docs/product-guide.md) — usage, limits and planned commercial tiers.

**An educational full-text search engine in Java.**  
**Version:** 1.0.0-rc.1 · **Status:** Release candidate, not a distributed search service.

SearchForge builds an in-memory inverted index, ranks results with BM25, supports term and phrase modes, and persists the index through a validated binary snapshot.

## Capabilities

- Unicode-aware NFKC tokenization and inverted postings.
- BM25 ranking with deterministic document-ID tie-breaking.
- ANY, ALL and contiguous PHRASE query modes.
- Positional postings for candidate phrase matching.
- Field-specific indexes with weighted score fusion.
- Binary snapshot validation and rebuild of positional data.
- Recall, mean reciprocal rank (MRR) and graded nDCG evaluation helpers.

## Build and test

Requires Java 17+; no third-party runtime dependencies.

\`\`\`bash
mkdir -p build/classes
javac -Xlint:all -Werror -d build/classes $(find src -name '*.java')
java -ea -cp build/classes io.searchforge.SearchIndexTest
java -ea -cp build/classes io.searchforge.RelevanceTest
java -ea -cp build/classes io.searchforge.SearchBenchmark
\`\`\`

## Architecture and limits

Field weighting is a weighted fusion of per-field BM25 scores, not a formal BM25F implementation. The index is single-process and in-memory between snapshots. There is no stemming, stop-word pipeline, query-expression parser, incremental segment merge, distributed search or authenticated snapshot format. Synthetic benchmark judgments demonstrate metric calculations; they are not evidence of real-world relevance quality.

See [v0.9 implementation notes](docs/v0.9.md) and the [v1.0 release gate](docs/v1.0-release-checklist.md).

## License status

No LICENSE file or SPDX license is currently declared. Do not assume reuse or redistribution rights until the maintainer chooses and records a license.
