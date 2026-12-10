# Index and ranking

Each document is tokenized using NFKC normalization, lowercase conversion and Unicode letter/number boundaries. The inverted index maps a term to document IDs and term frequencies. Document lengths and the corpus total are retained so BM25 can normalize term frequency by average document length.

For a term t and document d, the score uses IDF = ln(1 + (N - df + 0.5)/(df + 0.5)) and the usual BM25 term-frequency saturation with k1=1.2 and b=0.75. Query terms are deduplicated; this implementation does not model query-term frequency.

Re-indexing first removes the previous postings for that document. All public methods are synchronized to protect the mutable in-memory maps, but returned search results are immutable copies. This is not a durable or distributed index.
