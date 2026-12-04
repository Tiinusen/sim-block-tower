package com.simblocktower.k3;

import java.util.*;

/** Test-only normal-Post runner. No production loop, no world writes of its own. Local case failures
 * do not hide other outcomes; loss of global integrity or failed scope cleanup stops later cases.
 * Fixture author is responsible for spatial/identity independence. No retries/reset of red cases. */
public final class IndependentBatch {
    public enum Status { PASS, FAIL, INCONCLUSIVE, NOT_RUN }
    public record Outcome(String id,Status status,String detail,List<String> evidence){
        public Outcome{Objects.requireNonNull(id);Objects.requireNonNull(status);Objects.requireNonNull(detail);evidence=List.copyOf(evidence);if(evidence.size()>4096)throw new IllegalArgumentException("evidence budget");}
    }
    public interface Fixture {
        String id();boolean ready();void setup();void begin(long post);Optional<Outcome> poll(long post);void close();
        default List<String> diagnostics(){return List.of();}
    }
    public record Plan(Fixture fixture,int waitLimit,int settlePosts,int runLimit){
        public Plan{Objects.requireNonNull(fixture);if(waitLimit<1||settlePosts<0||runLimit<1)throw new IllegalArgumentException("case timing");}
    }
    private enum Stage { READY, SETTLE, RUN }
    private final List<Plan> plans;private final List<Outcome> outcomes=new ArrayList<>();
    private int index,age;private long lastPost=-1;private Stage stage=Stage.READY;
    private boolean done;
    public IndependentBatch(List<Plan> plans){this.plans=List.copyOf(plans);if(plans.isEmpty()||plans.size()>32||plans.stream().map(p->p.fixture().id()).distinct().count()!=plans.size())throw new IllegalArgumentException("batch plan");}
    public boolean done(){return done;}
    public Optional<String> current(){return done?Optional.empty():Optional.of(plans.get(index).fixture().id());}
    public List<Outcome> outcomes(){return List.copyOf(outcomes);}
    public boolean passed(){return done&&outcomes.size()==plans.size()&&outcomes.stream().allMatch(o->o.status()==Status.PASS);}
    public void post(long post,boolean globallySafe){
        if(done)return;if(!globallySafe||post<0||lastPost>=0&&post!=lastPost+1){abort("global integrity or normal-Post gap");return;}lastPost=post;
        var plan=plans.get(index);var f=plan.fixture();age++;
        try{switch(stage){
            case READY -> {if(f.ready()){f.setup();stage=Stage.SETTLE;age=0;}else if(age>=plan.waitLimit())complete(result(f,Status.INCONCLUSIVE,"fixture unavailable"));}
            case SETTLE -> {if(age>=plan.settlePosts()){f.begin(post);stage=Stage.RUN;age=0;}}
            case RUN -> {var outcome=f.poll(post);if(outcome.isPresent()){if(!outcome.get().id().equals(f.id()))throw new IllegalStateException("wrong result identity");complete(outcome.get());}else if(age>=plan.runLimit())complete(result(f,Status.INCONCLUSIVE,"case timeout"));}
        }}catch(RuntimeException ex){complete(result(f,Status.FAIL,ex.toString()));}
    }
    private Outcome result(Fixture f,Status status,String detail){List<String> evidence;try{evidence=f.diagnostics();}catch(RuntimeException ex){evidence=List.of("diagnostics failed: "+ex);}if(evidence.size()>4096){status=Status.FAIL;detail+="; evidence overflow";evidence=evidence.subList(0,4096); }return new Outcome(f.id(),status,detail,evidence);}
    private void complete(Outcome outcome){var f=plans.get(index).fixture();try{f.close();}catch(RuntimeException ex){outcomes.add(new Outcome(f.id(),Status.FAIL,outcome.status()+": "+outcome.detail()+"; scope cleanup failed: "+ex,outcome.evidence()));index++;remaining("unsafe scope cleanup");return;}
        outcomes.add(outcome);index++;stage=Stage.READY;age=0;done=index==plans.size();}
    public void abort(String reason){if(done)return;var f=plans.get(index).fixture();var outcome=result(f,stage==Stage.READY?Status.NOT_RUN:Status.INCONCLUSIVE,"interrupted: "+reason);complete(outcome);if(!done)remaining(reason);}
    private void remaining(String reason){for(;index<plans.size();index++)outcomes.add(new Outcome(plans.get(index).fixture().id(),Status.NOT_RUN,reason,List.of()));done=true;}
}
