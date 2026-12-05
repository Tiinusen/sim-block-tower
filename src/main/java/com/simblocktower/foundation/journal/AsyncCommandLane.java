package com.simblocktower.foundation.journal;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
/** Bounded FIFO, one disk append in flight. Pump only on owner thread; never waits for I/O. */
public final class AsyncCommandLane {
    public enum State { QUEUED, PERSISTING, SUCCEEDED, REJECTED, UNKNOWN }
    public static final class Ticket<T>{
        private final Thread owner=Thread.currentThread();private State state=State.QUEUED;private T value;private String reason="";
        private void check(){if(Thread.currentThread()!=owner)throw new IllegalStateException("ticket owner only");}
        public State state(){check();return state;}public String reason(){check();return reason;}
        public T value(){check();if(state!=State.SUCCEEDED)throw new IllegalStateException("no durable result");return value;}
    }
    private record Work<T>(Supplier<Transition<T>> command,Ticket<T> ticket){}
    private record Pending<T>(Work<T> work,Transition<T> plan,JournalStore.Transaction tx){}
    private record Ack(long sequence,Throwable error){}
    private final JournalEngine journal;private final int capacity;
    private final ArrayDeque<Work<?>> queue=new ArrayDeque<>();
    private final ExecutorService disk=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"sbt-journal-writer");t.setDaemon(true);return t;});
    private final ArrayBlockingQueue<Ack> completions=new ArrayBlockingQueue<>(1);
    private Pending<?> pending;private boolean stopping,closed,timeoutReported,finalSubmitted;
    private final long timeoutNanos;private long pendingSince;
    private long submitted,rejected,completed,failed,pumps;
    public record Metrics(long submitted,long rejected,long completed,long failed,long pumps,int queued,boolean inFlight){}
    AsyncCommandLane(JournalEngine journal,int capacity,long timeoutMillis){this.journal=journal;if(capacity<1||capacity>65536||timeoutMillis<1||timeoutMillis>600_000)throw new IllegalArgumentException("capacity/timeout");this.capacity=capacity;timeoutNanos=TimeUnit.MILLISECONDS.toNanos(timeoutMillis);}
    public <T> Optional<Ticket<T>> submit(Supplier<Transition<T>> command){journal.checkThread();Objects.requireNonNull(command);if(stopping||closed||!journal.healthy()||queue.size()+(pending==null?0:1)>=capacity){rejected++;return Optional.empty();}var t=new Ticket<T>();queue.add(new Work<>(command,t));submitted++;return Optional.of(t);}
    /** One final lifecycle journal command after cancellation/drain; no gameplay work may
     * enter the lane after stop. The caller must wait for ACK before publishing a save marker. */
    public Optional<Ticket<SaveIdentity.WorldBoundary>> sealWorldAfterDrain(SaveIdentity save,String evidenceDigest){
        journal.checkThread();Objects.requireNonNull(save);if(!stopping||closed||finalSubmitted||!idle()||!journal.healthy()||!save.boundTo(journal))return Optional.empty();
        finalSubmitted=true;var t=new Ticket<SaveIdentity.WorldBoundary>();queue.add(new Work<>(()->save.planSealWorldSession(evidenceDigest),t));submitted++;return Optional.of(t);
    }
    /** At most one completion and one planning invocation per pump; no joins/get/sleep. */
    public void pump(){journal.checkThread();if(closed)return;pumps++;if(pending!=null){var ack=completions.poll();if(ack==null){if(!timeoutReported&&System.nanoTime()-pendingSince>=timeoutNanos){timeoutReported=true;journal.fence();unknown(pending.work,new IllegalStateException("JOURNAL_ACK_TIMEOUT; physical mutations fenced"));}if(!journal.healthy())failQueuedOne();return;}if(!timeoutReported)finish(pending,ack);pending=null;timeoutReported=false;}
        if(!journal.healthy()){failQueuedOne();return;}if(!queue.isEmpty())start(queue.remove());}
    /** Start just the caller's newly submitted FIFO head, without polling an ACK.
     * Used after an idle pump that did not plan work; does not bypass older work. */
    public boolean startSubmitted(Ticket<?> ticket){
        journal.checkThread();Objects.requireNonNull(ticket);
        if(closed||stopping||!journal.healthy()||pending!=null||queue.isEmpty()||queue.peek().ticket()!=ticket)return false;
        start(queue.remove());return true;
    }
    private <T> void start(Work<T> work){Transition<T> plan;try{plan=journal.plan(work.command());}catch(RuntimeException e){work.ticket.state=journal.healthy()?State.REJECTED:State.UNKNOWN;work.ticket.reason=e.toString();failed++;return;}
        if(plan.events().isEmpty()){try{journal.finishNoWrite(plan);succeed(work,plan);}catch(RuntimeException e){journal.fence();unknown(work,e);}return;}
        JournalStore.Transaction tx;try{tx=journal.begin(plan);}catch(RuntimeException e){journal.fence();unknown(work,e);return;}
        pending=new Pending<>(work,plan,tx);pendingSince=System.nanoTime();timeoutReported=false;work.ticket.state=State.PERSISTING;
        try{disk.execute(()->{Throwable error=null;try{journal.appendOnDisk(tx);}catch(Throwable e){error=e;}if(!completions.offer(new Ack(tx.sequence(),error)))throw new IllegalStateException("duplicate disk completion");});}
        catch(RuntimeException e){journal.fence();unknown(work,e);pending=null;}}
    private <T> void finish(Pending<T> p,Ack ack){if(ack.error()!=null||ack.sequence()!=p.tx.sequence()){journal.fence();unknown(p.work,ack.error()==null?new IllegalStateException("completion identity mismatch"):ack.error());return;}try{journal.install(p.tx,p.plan);succeed(p.work,p.plan);}catch(RuntimeException e){journal.fence();unknown(p.work,e);}}
    private <T> void succeed(Work<T> work,Transition<T> plan){work.ticket.value=plan.value();work.ticket.state=State.SUCCEEDED;completed++;}
    private void unknown(Work<?> w,Throwable e){w.ticket.state=State.UNKNOWN;w.ticket.reason=e.toString();failed++;}
    private void failQueuedOne(){if(!queue.isEmpty()){var w=queue.remove();unknown(w,new IllegalStateException("journal fenced; command not executed"));}}
    public Metrics metrics(){journal.checkThread();return new Metrics(submitted,rejected,completed,failed,pumps,queue.size(),pending!=null);}
    public void stopAccepting(){journal.checkThread();stopping=true;}
    /** During server shutdown do not start queued world commands. An in-flight commit is still drained. */
    public void cancelQueuedForShutdown(){journal.checkThread();stopping=true;while(!queue.isEmpty()){var w=queue.remove();w.ticket.state=State.REJECTED;w.ticket.reason="SHUTDOWN_NOT_EXECUTED";failed++;}}
    /** Shutdown deadline exceeded. Never install a late ACK; close the writer on its own lane if it returns. */
    public void abandonAfterTimeout(){journal.checkThread();cancelQueuedForShutdown();if(closed)return;if(pending!=null&&!timeoutReported)unknown(pending.work,new IllegalStateException("SHUTDOWN_ACK_UNKNOWN"));journal.abandonAsync();closed=true;disk.execute(()->{try{journal.closeAbandonedDisk();}catch(IOException e){System.err.println("SBT journal close after abandoned shutdown: "+e);}});disk.shutdown();}
    public boolean idle(){journal.checkThread();return pending==null&&queue.isEmpty();}
    /** Lifecycle shutdown only, AFTER pump drained; never called by tick. No pending disk work. */
    public void closeDrained()throws IOException{journal.checkThread();if(!stopping||!idle())throw new IllegalStateException("stop/drain first");if(!closed){closed=true;disk.shutdown();journal.closeAsyncStore();}}
}
