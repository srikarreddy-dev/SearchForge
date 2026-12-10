# Index, ranking and snapshot format

Each document is tokenized using NFKC normalization, lowercase conversion and Unicode letter/number boundaries. The inverted index maps a term to document IDs and term frequencies. BM25 uses k1=1.2 and b=0.75. Query terms are deduplicated.

A snapshot starts with the eight-byte SFORGE02 magic, then a signed 32-bit document count. Each document stores a 32-bit UTF-8 byte length followed by ID bytes and text bytes. Loading rebuilds postings by re-tokenizing the original text. Counts and string lengths are bounded and trailing or truncated bytes are rejected. Saving writes a temporary sibling file and atomically replaces the target when supported.

The format is educational and unauthenticated. It is not a compatibility or secure interchange format.
