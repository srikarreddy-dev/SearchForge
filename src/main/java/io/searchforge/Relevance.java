package io.searchforge;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Binary recall/MRR and graded nDCG over unique ranked IDs. */
public final class Relevance {
    private Relevance() {}
    public record Metrics(double recall, double reciprocalRank, double ndcg) {}
    public static Metrics evaluate(List<String> ranked, Map<String,Integer> judgments, int k) {
        if (k <= 0 || k > 10000 || judgments.values().stream().anyMatch(x -> x < 0 || x > 10)) {
            throw new IllegalArgumentException("invalid evaluation contract");
        }
        if (new HashSet<>(ranked).size() != ranked.size()) throw new IllegalArgumentException("duplicate results");
        int relevant = (int) judgments.values().stream().filter(x -> x > 0).count();
        int hits=0;
        double rr=0, dcg=0, idcg=0;
        for (int i=0;i<Math.min(k,ranked.size());i++) {
            int grade=judgments.getOrDefault(ranked.get(i),0);
            if (grade>0) { hits++; if (rr==0) rr=1.0/(i+1); }
            dcg += gain(grade,i);
        }
        var ideal=judgments.values().stream().sorted(java.util.Comparator.reverseOrder()).limit(k).toList();
        for (int i=0;i<ideal.size();i++) idcg+=gain(ideal.get(i),i);
        return new Metrics(relevant==0?0:(double)hits/relevant,rr,idcg==0?0:dcg/idcg);
    }
    private static double gain(int grade,int rank) {
        return (Math.pow(2,grade)-1)/(Math.log(rank+2)/Math.log(2));
    }
}
