package io.searchforge;
import java.util.List;
import java.util.Map;

public final class RelevanceTest {
    public static void main(String[] args) {
        var index=new FieldIndex(Map.of("title",5.0,"body",1.0));
        index.index("a",Map.of("title","java","body","other"));
        index.index("b",Map.of("title","other","body","java"));
        if (!index.search("java",2).get(0).documentId().equals("a")) throw new AssertionError("weight");
        index.index("a",Map.of("body","changed"));
        if (index.search("java",2).size()!=1) throw new AssertionError("stale field");
        var m=Relevance.evaluate(List.of("a","b"),Map.of("a",3,"b",1),2);
        if (m.recall()!=1||m.reciprocalRank()!=1||Math.abs(m.ndcg()-1)>1e-12) throw new AssertionError(m);
        var worse=Relevance.evaluate(List.of("b","a"),Map.of("a",3,"b",1),1);
        if (worse.recall()!=.5||worse.ndcg()>=1) throw new AssertionError(worse);
        try { Relevance.evaluate(List.of("a","a"),Map.of("a",1),2);throw new AssertionError("duplicate accepted"); }
        catch (IllegalArgumentException expected) { /* expected */ }
        var comparison=RunComparison.compare(Map.of("q",List.of("a")),Map.of("q",List.of("b")),
                Map.of("q",Map.of("a",3,"b",1)),1,0);
        if(comparison.get("q").passed()) throw new AssertionError("regression accepted");
        try { RunComparison.compare(Map.of(),Map.of(),Map.of("q",Map.of("a",1)),1,0);
            throw new AssertionError("missing query accepted"); }
        catch(IllegalArgumentException expected) { /* expected */ }
        var summary=RunComparison.summarize(
                Map.of("q1",List.of("a"),"q2",List.of("b")),
                Map.of("q1",List.of("b"),"q2",List.of("a")),
                Map.of("q1",Map.of("a",1),"q2",Map.of("a",1)),1,0,0);
        if(summary.queries()!=2||summary.baselineMean()!=summary.candidateMean()
                ||summary.regressions()!=1||summary.passed()) throw new AssertionError(summary);
        var profile = new RunComparison.Profile(1, "search", 2, 1, 0, 0);
        var review = RunComparison.review(Map.of("q",List.of("a")),Map.of("q",List.of("b")),
                Map.of("q",Map.of("a",3,"b",1)),profile);
        if (review.summary().passed() || !review.profile().equals(profile)) throw new AssertionError(review);
        var evidence=RunComparison.evidence(Map.of("q",List.of("a")),Map.of("q",List.of("b")),
                Map.of("q",Map.of("a",3,"b",1)),profile);
        var changed=RunComparison.evidence(Map.of("q",List.of("a")),Map.of("q",List.of("b")),
                Map.of("q",Map.of("a",3,"b",2)),profile);
        if(evidence.inputSha256().equals(changed.inputSha256())) throw new AssertionError("judgments not bound");
        if(!evidence.review().equals(review)) throw new AssertionError("review mismatch");
        try { new RunComparison.Profile(1,"search",0,1,0,0); throw new AssertionError("bad revision"); }
        catch (IllegalArgumentException expected) { /* expected */ }
        System.out.println("PASS: field weights, replacement, relevance metrics");
    }
}
