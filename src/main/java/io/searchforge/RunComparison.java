package io.searchforge;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Offline relevance comparison for the same explicit judgment set. */
public final class RunComparison {
    private RunComparison() {}
    public record Delta(double baselineNdcg, double candidateNdcg, boolean passed) {}
    public record Summary(int queries, double baselineMean, double candidateMean,
            long regressions, boolean passed, Map<String, Delta> perQuery) {}
    public record Profile(int schemaVersion, String profileId, int revision,
            int k, double maxQueryDrop, double maxMeanDrop) {
        public Profile {
            if (schemaVersion != 1 || profileId == null || !profileId.matches("[A-Za-z0-9_-]{1,64}")
                    || revision < 1 || k < 1 || k > 10000
                    || !Double.isFinite(maxQueryDrop) || maxQueryDrop < 0 || maxQueryDrop > 1
                    || !Double.isFinite(maxMeanDrop) || maxMeanDrop < 0 || maxMeanDrop > 1) {
                throw new IllegalArgumentException("invalid relevance profile");
            }
        }
    }
    public record Review(Profile profile, Summary summary) {}
    public static Review review(Map<String, List<String>> baseline,
            Map<String, List<String>> candidate, Map<String, Map<String, Integer>> judgments,
            Profile profile) {
        return new Review(profile, summarize(baseline, candidate, judgments,
                profile.k(), profile.maxQueryDrop(), profile.maxMeanDrop()));
    }
    public record Evidence(Review review, String inputSha256) {}
    public static Evidence evidence(Map<String, List<String>> baseline,
            Map<String, List<String>> candidate, Map<String, Map<String, Integer>> judgments,
            Profile profile) {
        var review = review(baseline, candidate, judgments, profile);
        var fields = new java.util.ArrayList<String>(List.of("searchforge-input-v1",
                profile.profileId(), Integer.toString(profile.revision()), Integer.toString(profile.k()),
                Double.toHexString(profile.maxQueryDrop()), Double.toHexString(profile.maxMeanDrop())));
        for (var entry : new TreeMap<>(judgments).entrySet()) {
            String query = entry.getKey();
            fields.add(query);
            fields.add(Integer.toString(entry.getValue().size()));
            for (var grade : new TreeMap<>(entry.getValue()).entrySet()) {
                fields.add(grade.getKey());
                fields.add(Integer.toString(grade.getValue()));
            }
            fields.add(Integer.toString(baseline.get(query).size()));
            fields.addAll(baseline.get(query));
            fields.add(Integer.toString(candidate.get(query).size()));
            fields.addAll(candidate.get(query));
        }
        return new Evidence(review, evidenceDigest(fields.toArray(String[]::new)));
    }

    private static String evidenceDigest(String... fields) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            for (String field : fields) {
                byte[] raw = field.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                digest.update(java.nio.ByteBuffer.allocate(4).putInt(raw.length).array());
                digest.update(raw);
            }
            return java.util.HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
    }

    public static Summary summarize(Map<String, List<String>> baseline,
            Map<String, List<String>> candidate, Map<String, Map<String, Integer>> judgments,
            int k, double maxQueryDrop, double maxMeanDrop) {
        if (!Double.isFinite(maxMeanDrop) || maxMeanDrop < 0 || maxMeanDrop > 1) {
            throw new IllegalArgumentException("invalid aggregate threshold");
        }
        var rows = compare(baseline, candidate, judgments, k, maxQueryDrop);
        double before = rows.values().stream().mapToDouble(Delta::baselineNdcg).average().orElseThrow();
        double after = rows.values().stream().mapToDouble(Delta::candidateNdcg).average().orElseThrow();
        long regressions = rows.values().stream().filter(row -> !row.passed()).count();
        return new Summary(rows.size(), before, after, regressions,
                regressions == 0 && before - after <= maxMeanDrop + 1e-12, rows);
    }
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
