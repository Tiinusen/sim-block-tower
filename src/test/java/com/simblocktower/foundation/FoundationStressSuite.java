package com.simblocktower.foundation;

import com.simblocktower.foundation.application.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.scheduler.DurableScheduler;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/** Additional executable JVM regression cases, not a Minecraft TPS benchmark. */
public final class FoundationStressSuite {
    private static int checks;
    private static void check(boolean condition,String label){checks++;if(!condition)throw new AssertionError(label);}
    private static OperationId op(long n){return new OperationId(new UUID(2,n));}
    private static TowerId tower(long n){return new TowerId(new UUID(3,n));}
    private static final class Store implements JournalStore {
        final List<Transaction> data=new ArrayList<>();
        boolean fail,commitDespiteFailure;
        public List<Transaction> readAll(){return List.copyOf(data);}
        public void append(Transaction tx)throws IOException{
            if(fail){fail=false;if(commitDespiteFailure)data.add(tx);throw new IOException("injected");}
            data.add(tx);
        }
        public void close(){}
    }
    private static void fairness()throws Exception{
        var store=new Store();var completed=new HashSet<OperationId>();long n=0;
        try(var root=new SimulationRoot(store)){
            for(int t=1;t<=5;t++)for(int i=0;i<400;i++){
                var job=new DurableScheduler.Job(op(++n),tower(t),t==1?10000:1,"work");
                check(root.scheduler.schedule(job),"new stable job");
            }
            // The first tower stays blocked until 10000. Others must make forward progress.
            for(int round=0;round<400;round++){
                var batch=root.scheduler.claimDue(1,4,5,4);
                check(batch.size()==4,"one due job per non-blocked tower");
                check(batch.stream().map(c->c.job().tower()).distinct().count()==4,"fair tower rotation");
                for(var claim:batch){check(claim.job().tower().equals(tower(1))==false,"blocked tower not dispatched");check(completed.add(claim.job().id()),"unique ACK");check(root.scheduler.acknowledge(claim,1),"claimed job ACK");}
            }
            check(root.scheduler.claimDue(1,5,5,4).isEmpty(),"all due work done");
            check(completed.size()==1600,"no job lost");
        }
        try(var root=new SimulationRoot(store)){
            for(int round=0;round<100;round++){
                var batch=root.scheduler.claimDue(10000,4,5,4);check(batch.size()==4,"delayed work dispatch");
                for(var claim:batch){check(completed.add(claim.job().id()),"no replay");check(root.scheduler.acknowledge(claim,10000),"delayed ACK");}
            }
            check(completed.size()==2000&&root.scheduler.claimDue(10000,5,5,4).isEmpty(),"all 2000 exactly once");
        }
        System.out.println("PASS_JVM 5 towers, 2000 jobs, 1600 independent ACKs while 400 delayed; restart and finish exactly once");
    }
    private static void atomicInbox()throws Exception{
        for(boolean ambiguous:List.of(false,true)){
            var store=new Store();var effect=new EffectOutbox.Effect(new EffectOutbox.Key(op(900),"test-owner","step"),"example","one");
            int[] value={0};
            try(var journal=new JournalEngine(store)){
                var inbox=new EffectInbox(journal);journal.register("test.apply.v1",e->value[0]++);journal.open();
                store.fail=true;store.commitDespiteFailure=ambiguous;boolean failed=false;
                try{inbox.accept(effect,List.of(Event.of("test.apply.v1","one")));}catch(IllegalStateException e){failed=true;}
                check(failed&&value[0]==0&&!journal.healthy(),"no RAM-only consumer effect");
            }
            value[0]=0;
            try(var journal=new JournalEngine(store)){
                var inbox=new EffectInbox(journal);journal.register("test.apply.v1",e->value[0]++);journal.open();
                check(value[0]==(ambiguous?1:0),"durable outcome recovered");
                check(inbox.accept(effect,List.of(Event.of("test.apply.v1","one")))!=ambiguous,"retry only if not committed");
                check(value[0]==1,"exactly one applied business effect");
                check(!inbox.accept(effect,List.of(Event.of("test.apply.v1","one"))),"no duplicate business effect");
            }
        }
        System.out.println("PASS_JVM inbox dedupe and consumer event in one commit, both ambiguous and absent durable outcome");
    }
    private static void wrongThread()throws Exception{
        try(var root=new SimulationRoot(new Store())){
            var result=new AtomicReference<Throwable>();var thread=new Thread(()->{
                try{root.scheduler.schedule(new DurableScheduler.Job(op(1),tower(1),0,"illegal thread"));}
                catch(Throwable t){result.set(t);}
            });thread.start();thread.join();
            check(result.get() instanceof IllegalStateException,"off-owner thread rejected");
            check(root.scheduler.entry(op(1)).isEmpty(),"no side effect from wrong thread");
        }
        System.out.println("PASS_JVM owner-thread boundary");
    }
    public static void main(String[] args)throws Exception{
        fairness();atomicInbox();wrongThread();System.out.println("I0.2a STRESS PASS_JVM 3 groups / "+checks+" checks; Minecraft NOT_RUN");
    }
}
