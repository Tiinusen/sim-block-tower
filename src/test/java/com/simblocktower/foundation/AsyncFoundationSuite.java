package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldMutationGateway.Code;
import com.simblocktower.foundation.scheduler.DurableScheduler;
import com.simblocktower.foundation.application.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static com.simblocktower.foundation.FoundationSuite.*;
/** Actual production command lane/reducers, controlled disk port plus real FileJournal. */
public final class AsyncFoundationSuite {
    private static int checks, groups;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_ASYNC "+s);}
    private static final class ControlledDisk implements JournalStore {
        final List<Transaction> frames=new ArrayList<>();
        volatile CountDownLatch entered,release;volatile boolean fail,ambiguous;volatile Thread appendThread;
        public List<Transaction> readAll(){return List.copyOf(frames);}
        public void append(Transaction tx)throws IOException{
            appendThread=Thread.currentThread();var e=entered;var r=release;if(e!=null){e.countDown();try{if(!r.await(10,TimeUnit.SECONDS))throw new IOException("test latch deadline");}catch(InterruptedException ex){throw new IOException(ex);}entered=null;release=null;}
            if(fail){if(ambiguous)frames.add(tx);throw new IOException("injected append error");}frames.add(tx);
        }
        void hold(){entered=new CountDownLatch(1);release=new CountDownLatch(1);}
        void waitEntered()throws Exception{ok(entered.await(3,TimeUnit.SECONDS),"disk entered");}
        void unblock(){release.countDown();}
        public void close(){}
    }
    private static boolean terminal(AsyncCommandLane.Ticket<?> t){return switch(t.state()){case SUCCEEDED,REJECTED,UNKNOWN->true;default->false;};}
    private static void await(AsyncCommandLane lane,AsyncCommandLane.Ticket<?> t)throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);while(!terminal(t)){lane.pump();if(System.nanoTime()>deadline)throw new AssertionError("ticket deadline "+t.state());Thread.sleep(1);}}
    private static <T> T run(AsyncCommandLane lane,Supplier<Transition<T>> s)throws Exception{var t=lane.submit(s).orElseThrow();await(lane,t);if(t.state()!=AsyncCommandLane.State.SUCCEEDED)throw new AssertionError("command failed "+t.reason());return t.value();}
    private static void drain(SimulationRoot r,AsyncCommandLane lane)throws Exception{lane.stopAccepting();long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);while(!lane.idle()){lane.pump();if(System.nanoTime()>deadline)throw new AssertionError("drain deadline");Thread.sleep(1);}r.close();}
    private static void stallAndRejoin()throws Exception{
        var d=new ControlledDisk();var w=new World();var a=intent(901,1,cell(901),0,"air","stone");var b=intent(902,2,cell(902),0,"air","stone");var r=new SimulationRoot(d);var lane=r.enableRuntime(3);
        try{
            for(var i:List.of(a,b)){ok(run(lane,()->r.world.planClaim(i.cell(),i.tower(),"air",w)).code()==Code.ACCEPTED,"claim");ok(run(lane,()->r.world.planStage(i)).code()==Code.ACCEPTED,"stage");}
            long prior=r.sequence();d.hold();var attempt=lane.submit(()->r.world.planAdvance(a.id(),w)).orElseThrow();lane.pump();d.waitEntered();
            var pending=lane.submit(()->r.world.planAdvance(a.id(),w)).orElseThrow();var remote=lane.submit(()->r.world.planAdvance(b.id(),w)).orElseThrow();ok(lane.submit(()->r.world.planAdvance(b.id(),w)).isEmpty(),"bounded backpressure");
            // Repeated tick calls complete while worker is waiting on a latch; no timing-only oracle.
            for(int k=0;k<1000;k++){lane.pump();ok(w.writes==0&&r.sequence()==prior&&attempt.state()==AsyncCommandLane.State.PERSISTING,"no effect or premature receipt");}
            ok(d.appendThread!=Thread.currentThread(),"disk worker separate");ok(r.healthy(),"busy not faulted");
            w.unloaded.add(a.cell());w.generation++;d.unblock();await(lane,pending);await(lane,remote);
            ok(attempt.value().reason().equals("ATTEMPT_DURABLE"),"durable attempt receipt");ok(pending.value().reason().equals("STALE_OR_UNLOADED_NO_WRITE"),"unload before physical step");ok(w.writes==0,"no unloaded write");
            ok(run(lane,()->r.world.planAdvance(b.id(),w)).code()==Code.COMPLETED,"independent tower completed");ok(w.writes==1,"remote write once");
            w.unloaded.remove(a.cell());w.generation++;ok(run(lane,()->r.world.planAdvance(a.id(),w)).reason().equals("ATTEMPT_DURABLE"),"rejoin starts new attempt");
            d.hold();var receipt=lane.submit(()->r.world.planAdvance(a.id(),w)).orElseThrow();lane.pump();d.waitEntered();ok(w.writes==2&&r.world.status(a.id()).code()==Code.PENDING,"world write is not durable receipt");
            for(int k=0;k<1000;k++){lane.pump();ok(receipt.state()==AsyncCommandLane.State.PERSISTING&&r.world.status(a.id()).code()==Code.PENDING,"no premature completed");}
            d.unblock();await(lane,receipt);ok(receipt.value().code()==Code.COMPLETED,"receipt after ACK");ok(run(lane,()->r.world.planAdvance(a.id(),w)).code()==Code.COMPLETED&&w.writes==2,"terminal repeat safe");
            ok(r.outbox.pending(10).size()==2,"both durable outbox entries");
            boolean syncRejected=false;try{r.world.advance(a.id(),w);}catch(IllegalStateException ex){syncRejected=true;}ok(syncRejected,"sync disabled in runtime");
        }finally{if(d.release!=null)d.unblock();drain(r,lane);}
        pass("stalled disk + bounded FIFO + unload between attempt and physical write + rejoin + receipt barrier + independent tower");
    }
    private static void readinessRace()throws Exception{
        var d=new ControlledDisk();var w=new World();var i=intent(904,1,cell(904),0,"air","stone");var r=new SimulationRoot(d);var lane=r.enableRuntime(8);
        var port=new WorldCellsPort(){
            public Observation observe(com.simblocktower.foundation.core.Ids.CellKey c){return w.observe(c);}
            public WriteReadiness preflight(MutationIntent intent,Observation o){return w.refuse?WriteReadiness.WAIT_BODY:WriteReadiness.READY;}
            public WriteResult compareWrite(MutationIntent intent,Observation o){return w.compareWrite(intent,o);}
        };
        try{
            run(lane,()->r.world.planClaim(i.cell(),i.tower(),"air",port));run(lane,()->r.world.planStage(i));
            long prior=r.sequence();d.hold();var attempt=lane.submit(()->r.world.planAdvance(i.id(),port)).orElseThrow();lane.pump();d.waitEntered();
            w.refuse=true; // obstruction appeared AFTER the advisory read, during the actual append
            ok(w.writes==0&&r.sequence()==prior,"no write before acknowledgement");d.unblock();await(lane,attempt);
            ok(attempt.value().reason().equals("ATTEMPT_DURABLE")&&r.sequence()==prior+1,"actual attempt acknowledged");
            ok(run(lane,()->r.world.planAdvance(i.id(),port)).reason().equals("REFUSED_NO_WRITE")&&r.sequence()==prior+2&&w.writes==0,"late obstacle denied after ACK");
            long prepared=r.sequence();for(int n=0;n<128;n++)ok(run(lane,()->r.world.planAdvance(i.id(),port)).reason().equals("WAIT_BODY"),"fresh advisory wait");
            ok(r.sequence()==prepared&&r.world.operation(i.id()).orElseThrow().phase()==WorldMutationGateway.Phase.PREPARED,"no durable retry churn after late refusal");
            w.refuse=false;ok(run(lane,()->r.world.planAdvance(i.id(),port)).reason().equals("ATTEMPT_DURABLE"),"same original attempts after clearance");
            ok(run(lane,()->r.world.planAdvance(i.id(),port)).code()==Code.COMPLETED&&w.writes==1&&r.outbox.pending(10).size()==1,"exactly one original world receipt");
        }finally{if(d.release!=null)d.unblock();drain(r,lane);}
        pass("actual async ACK race: late body refusal, 128 write-free waits, same original resumes");
    }
    private static void faults()throws Exception{
        for(boolean ambiguous:List.of(false,true))for(int phase=0;phase<2;phase++){
            var d=new ControlledDisk();var w=new World();var i=intent(910+phase,1,cell(910),0,"air","stone");var r=new SimulationRoot(d);var lane=r.enableRuntime(4);
            run(lane,()->r.world.planClaim(i.cell(),i.tower(),"air",w));run(lane,()->r.world.planStage(i));if(phase==1)run(lane,()->r.world.planAdvance(i.id(),w));
            d.fail=true;d.ambiguous=ambiguous;var t=lane.submit(()->r.world.planAdvance(i.id(),w)).orElseThrow();await(lane,t);ok(t.state()==AsyncCommandLane.State.UNKNOWN&&!r.healthy(),"failure fences");ok(r.world.status(i.id()).code()==Code.UNKNOWN,"no public completion");ok(w.writes==phase,"effect only after attempt ACK");drain(r,lane);d.fail=false;
            try(var reopened=new SimulationRoot(d)){if(phase==1&&ambiguous)ok(reopened.world.status(i.id()).code()==Code.COMPLETED,"replayed committed receipt");else if(phase==1||ambiguous)ok(reopened.world.advance(i.id(),w).code()==Code.QUARANTINED,"orphan durable attempt");else ok(reopened.world.advance(i.id(),w).code()==Code.COMPLETED,"uncommitted attempt retry");ok(w.writes<=1,"no duplicate effect");}
        }pass("four async commit failure windows incl ambiguous acknowledgement and replay");
    }
    private static void realFile()throws Exception{
        Path dir=Files.createTempDirectory("sbt-async-");Path p=dir.resolve("journal");var i=intent(920,1,cell(920),0,"air","stone");var w=new World();var r=new SimulationRoot(new FileJournal(p));var lane=r.enableRuntime(8);DurableScheduler.Claim old;
        try{
            var job=new DurableScheduler.Job(i.id(),i.tower(),10,"work");ok(run(lane,()->r.scheduler.planSchedule(job)),"durable schedule");old=run(lane,()->r.scheduler.planClaimDue(10,4,20)).orElseThrow();
            run(lane,()->r.world.planClaim(i.cell(),i.tower(),"air",w));run(lane,()->r.world.planStage(i));run(lane,()->r.world.planAdvance(i.id(),w));ok(run(lane,()->r.world.planAdvance(i.id(),w)).code()==Code.COMPLETED,"real async file write");
            var e=r.outbox.pending(1).getFirst();ok(run(lane,()->r.inbox.planAccept(e,List.of())),"inbox");ok(run(lane,()->r.outbox.planAcknowledge(r.inbox,e.key())),"outbox ack");
            var fence=cell(921);run(lane,()->r.resources.planMarkPhysicalFence(fence,i.id()));
        }finally{drain(r,lane);}
        var reopened=new SimulationRoot(new FileJournal(p));var again=reopened.enableRuntime(4);try{ok(reopened.world.status(i.id()).code()==Code.COMPLETED&&reopened.outbox.pending(10).isEmpty(),"replayed receipt and ACK");ok(reopened.resources.fenced(cell(921)),"persistent safety fence");ok(!run(again,()->reopened.scheduler.planAcknowledge(old,10)),"old boot claim rejected");var c=run(again,()->reopened.scheduler.planClaimDue(10,4,20)).orElseThrow();ok(run(again,()->reopened.scheduler.planAcknowledge(c,10)),"reclaimed job ACK");}finally{drain(reopened,again);Files.delete(p);Files.delete(dir);}
        pass("real FileJournal async append/force/reopen + scheduler + inbox/outbox + safety fence");
    }
    private static void timeoutAndShutdown()throws Exception{
        var d=new ControlledDisk();var w=new World();var i=intent(930,1,cell(930),0,"air","stone");var r=new SimulationRoot(d);var lane=r.enableRuntime(8,250);
        try{
            run(lane,()->r.world.planClaim(i.cell(),i.tower(),"air",w));run(lane,()->r.world.planStage(i));
            d.hold();var t=lane.submit(()->r.world.planAdvance(i.id(),w)).orElseThrow();lane.pump();d.waitEntered();
            var queued=lane.submit(()->r.world.planAdvance(i.id(),w)).orElseThrow();await(lane,t);await(lane,queued);
            ok(t.state()==AsyncCommandLane.State.UNKNOWN&&queued.state()==AsyncCommandLane.State.UNKNOWN&&!r.healthy()&&w.writes==0,"timeout fences while disk remains in flight");ok(!lane.idle(),"timed out writer not falsely idle");
            d.unblock();long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(!lane.idle()){lane.pump();if(System.nanoTime()>deadline)throw new AssertionError("late ack deadline");Thread.sleep(1);}ok(t.state()==AsyncCommandLane.State.UNKNOWN&&w.writes==0,"late ACK not installed");
        }finally{if(d.release!=null)d.unblock();drain(r,lane);}
        try(var reopened=new SimulationRoot(d)){ok(reopened.world.advance(i.id(),w).code()==Code.QUARANTINED,"durable orphan reconciled after timeout");}
        var d2=new ControlledDisk();var r2=new SimulationRoot(d2);var lane2=r2.enableRuntime(4);var t=lane2.submit(()->r2.world.planClaim(i.cell(),i.tower(),"air",w)).orElseThrow();lane2.cancelQueuedForShutdown();ok(t.state()==AsyncCommandLane.State.REJECTED&&lane2.idle(),"queued world command cancelled without execution");r2.close();
        pass("IO deadline fail-closed + late ACK ignored + shutdown cancels unstarted commands");
    }
    private static void startSubmittedOrder()throws Exception{
        var d=new ControlledDisk();var w=new World();var i=intent(950,1,cell(950),0,"air","stone");var r=new SimulationRoot(d);var lane=r.enableRuntime(8);
        try{
            run(lane,()->r.world.planClaim(i.cell(),i.tower(),"air",w));run(lane,()->r.world.planStage(i));
            long seq=r.sequence();d.hold();var attempt=lane.submit(()->r.world.planAdvance(i.id(),w)).orElseThrow();
            var effect=lane.submit(()->r.world.planAdvance(i.id(),w)).orElseThrow();
            ok(!lane.startSubmitted(effect),"later command cannot bypass FIFO head");
            ok(lane.startSubmitted(attempt),"explicit head starts without another tick");d.waitEntered();
            for(int n=0;n<16;n++){ok(!lane.startSubmitted(effect)&&w.writes==0&&r.sequence()==seq,"no effect before durable attempt ACK");}
            d.unblock();await(lane,effect);ok(effect.value().code()==Code.COMPLETED&&w.writes==1,"one original effect after ACK");
            ok(!lane.startSubmitted(effect),"completed ticket cannot start again");
            var cancelled=lane.submit(()->r.world.planAdvance(i.id(),w)).orElseThrow();lane.cancelQueuedForShutdown();ok(!lane.startSubmitted(cancelled)&&w.writes==1,"stopped lane cannot start cancelled work");
        }finally{if(d.release!=null)d.unblock();drain(r,lane);}
        pass("explicit FIFO head start, no ACK polling or bypass, no effect before durable attempt, shutdown guard");
    }
    public static void main(String[] args)throws Exception{stallAndRejoin();readinessRace();faults();realFile();timeoutAndShutdown();startSubmittedOrder();System.out.println("I0.2b ASYNC PASS_JVM "+groups+" groups / "+checks+" checks; Minecraft NOT_RUN");}
}
