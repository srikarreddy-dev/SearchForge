package io.searchforge;
import java.util.Map;
public final class SearchBenchmark {
    public static void main(String[] args) {
        var index=new FieldIndex(Map.of("title",4.0,"body",1.0));
        for (int i=0;i<2000;i++) index.index("d"+i,Map.of("title","topic"+(i%100),"body","synthetic document "+i));
        long start=System.nanoTime();
        double recall=0, ndcg=0;
        for (int i=0;i<100;i++) {
            var results=index.search("topic"+i,10).stream().map(SearchResult::documentId).toList();
            var labels=new java.util.HashMap<String,Integer>();
            for (int j=i;j<2000;j+=100) labels.put("d"+j,1);
            var metrics=Relevance.evaluate(results,labels,10);
            recall+=metrics.recall();ndcg+=metrics.ndcg();
        }
        if (Math.abs(recall/100-.5)>1e-9||Math.abs(ndcg/100-1)>1e-9) throw new AssertionError("synthetic relevance");
        System.out.printf(java.util.Locale.ROOT,"rows=2000 queries=100 recall@10=%.4f ndcg@10=%.4f total_ms=%.3f%n",recall/100,ndcg/100,(System.nanoTime()-start)/1e6);
    }
}
