package com.simblocktower.k3;

import net.minecraft.server.level.ServerLevel;
import java.util.*;
import static com.simblocktower.k3.IndependentBatch.*;

/** Physical test source component, not a mod entrypoint. Four independent vanilla cases share
 * one normal-Post batch. Require actual target effect AND both exact palette/LevelChunk witnesses.
 * The result is a scoped mutation-path diagnostic, never G-U0 authority. No case resets or cleanup writes. */
public final class K3IngressBatch {
    private final ServerLevel level;private final IndependentBatch batch;private volatile LevelChunkTraceBridge bridge;
    public K3IngressBatch(ServerLevel level,int boundaryX,int paletteBaseY,int z){this.level=Objects.requireNonNull(level);
        var plans=VanillaIngressCases.fixtures(boundaryX,paletteBaseY,z).stream().map(c->new Plan(new Ingress(c),400,10,c.timeout()+2)).toList();batch=new IndependentBatch(plans);}
    public void post(long normalPost,boolean globalIntegrity){batch.post(normalPost,globalIntegrity);}
    public void signal(ServerLevel from,int x,int z,boolean load){var b=bridge;if(b!=null)b.signal(from,x,z,load);}
    public void abort(String reason){batch.abort(reason);}
    public boolean done(){return batch.done();}public boolean passed(){return batch.passed();}
    public Optional<String> current(){return batch.current();}public List<Outcome> outcomes(){return batch.outcomes();}
    private final class Ingress implements Fixture {
        private final VanillaIngressCases.Case c;private final VanillaIngressCases vanilla=new VanillaIngressCases(level);
        private RejoinMutationTrace trace;private VanillaIngressCases.Outcome last;
        Ingress(VanillaIngressCases.Case c){this.c=c;}
        public String id(){return c.id();}public boolean ready(){return vanilla.available(c);}public void setup(){vanilla.setup(c);}
        public void begin(long post){trace=new RejoinMutationTrace(c.initial().toString(),512);trace.post(post);bridge=new LevelChunkTraceBridge(level,c.target(),trace);vanilla.begin(c);}
        public Optional<Outcome> poll(long post){trace.post(post);last=vanilla.post();if(last.result()==VanillaIngressCases.Result.RUNNING)return Optional.empty();
            var status=switch(last.result()){
                case PASS_OBSERVED_PATH->trace.observedChangeTo(last.actual())?Status.PASS:Status.FAIL;
                case FAIL_MISSED_MUTATION->Status.FAIL;
                case INCONCLUSIVE_NO_EFFECT,NOT_RUN_UNAVAILABLE->Status.INCONCLUSIVE;
                default->throw new IllegalStateException("nonterminal case");
            };
            return Optional.of(new Outcome(c.id(),status,last.result()+"; exact LevelChunk witness="+trace.observedChangeTo(last.actual()),diagnostics()));}
        public List<String> diagnostics(){var rows=new ArrayList<String>();if(last!=null)rows.add(last.toString());if(trace!=null)trace.rows().forEach(r->rows.add(r.toString()));return List.copyOf(rows);}
        public void close(){vanilla.abandon();var b=bridge;bridge=null;if(b!=null)b.close();}
    }
}
