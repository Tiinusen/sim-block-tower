package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes;
import com.simblocktower.foundation.business.RoomCommissioning;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.world.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.IOException;

/** Offline replay and exact read-boundary regression on COPY of actual K2r3 journal.
 * No claim of Minecraft physics. A delayed append is a test instrument, not runtime policy. */
public final class K2ReadBoundaryAudit {
    private static UUID id(long n){return new UUID(0x5342544b32L,n);}
    private static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    private static final class Delayed implements JournalStore {
        final FileJournal file; volatile boolean armed; final CountDownLatch gate=new CountDownLatch(1);final CountDownLatch entered=new CountDownLatch(1);
        Delayed(Path p)throws IOException{file=new FileJournal(p);}
        public List<Transaction> readAll()throws IOException{return file.readAll();}
        public void append(Transaction t)throws IOException{if(!armed){file.append(t);return;}entered.countDown();try{if(!gate.await(10,TimeUnit.SECONDS))throw new IOException("fixture timeout");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException(e);}file.append(t);}
        public void close()throws IOException{file.close();}
    }
    private static final WorldCellsPort ABSENT=new WorldCellsPort(){
        public Observation observe(CellKey c){return new Observation(Availability.UNAVAILABLE,null,1);}
        public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("unexpected write");}
    };
    private static void offline(Path copy)throws Exception{
        Map<String,Integer> kinds=new TreeMap<>();int frames;
        try(var store=new FileJournal(copy)){var tx=store.readAll();frames=tx.size();for(var t:tx)for(var e:t.events())kinds.merge(e.kind(),1,Integer::sum);}
        try(var r=new SimulationRoot(new FileJournal(copy))){
            check(r.builds.summary(id(4)).verified()==80,"all 80 cells must be verified");
            check(r.commissioning.view(id(4)).orElseThrow().phase()==RoomCommissioning.Phase.WAITING,"intent must be waiting");
            check(r.offices.office(id(5)).isEmpty(),"office must not be registered");
            check(kinds.keySet().stream().noneMatch(k->k.startsWith("cash.")||k.equals("cell.stage.v1")||k.equals("office.create.v1")),"unexpected cash/physical mutation/office events");
            System.out.printf("ACTUAL_K2R3_REPLAY frames=%d cursor=%d verified=80 commission=WAITING offices=0 no_cash_or_cell_stage_or_office_create%n",frames,r.calendar.state().orElseThrow().cursor());
            System.out.println("ACTUAL_K2R3_EVENT_COUNTS "+kinds);
        }
    }
    private static void boundary(Path copy)throws Exception{
        var store=new Delayed(copy);try(var r=new SimulationRoot(store)){
            var before=r.calendar.state().orElseThrow();var lane=r.enableRuntime(128,20000);store.armed=true;
            var d=r.driver(new SimulationDriver.Ports(s->false,(o,p,t)->CashTypes.RevenueProof.UNKNOWN,(p,n)->false,(p,t)->false,ABSENT,1),Set.of(Mode.WALK),128);
            long post=0;long target=Math.addExact(before.anchor().vanillaTickAtStart(),before.cursor()+128);int queuedOnly=0,waiting=0,readable=0;
            try{
                while(!lane.metrics().inFlight()&&post<100){var result=r.runtimePost(post++,target,128);check(result.state()==SimulationDriver.State.WORKING,"driver not working");if(lane.metrics().queued()>0&&!lane.metrics().inFlight()){check(r.offices.office(id(5)).isEmpty(),"queued-only safe read");queuedOnly++;}}
                check(queuedOnly>0&&lane.metrics().inFlight()&&store.entered.await(2,TimeUnit.SECONDS),"did not enter actual delayed append");
                try{r.offices.office(id(5));throw new AssertionError("old observer should fail");}catch(IllegalStateException ex){check(ex.getMessage().equals("journal unavailable or commit pending"),"unexpected failure: "+ex);System.out.println("REPRODUCED_OLD_READ "+ex);}
                for(int i=0;i<100;i++){var result=r.runtimePost(post++,target,128);check(result.state()==SimulationDriver.State.WORKING&&r.healthy(),"driver fenced while awaiting normal ACK");if(lane.metrics().inFlight())waiting++;else throw new AssertionError("fixture append completed before release");}
                store.gate.countDown();long deadline=System.nanoTime()+5_000_000_000L;
                while(System.nanoTime()<deadline){var result=r.runtimePost(post++,target,128);check(result.state()!=SimulationDriver.State.HALTED&&result.state()!=SimulationDriver.State.UNANCHORED,"driver fault");if(!lane.metrics().inFlight()){check(r.offices.office(id(5)).isEmpty(),"no offline office registration");readable++;if(r.calendar.state().orElseThrow().cursor()>before.cursor()&&d.commissionMetrics().attempts()>0)break;}else waiting++;Thread.yield();}
                check(waiting>=100&&readable>0&&r.calendar.state().orElseThrow().cursor()>before.cursor()&&d.commissionMetrics().attempts()>0,"guard did not resume after ACK");
                System.out.printf("K2_READ_BOUNDARY_PASS queued_only_reads=%d deferred=%d resumed=%d cursor=%d commission_attempts=%d; synthetic absent port, not physical parity%n",queuedOnly,waiting,readable,r.calendar.state().orElseThrow().cursor(),d.commissionMetrics().attempts());
            }finally{store.gate.countDown();lane.cancelQueuedForShutdown();long deadline=System.nanoTime()+5_000_000_000L;while(!lane.idle()&&System.nanoTime()<deadline){lane.pump();Thread.yield();}check(lane.idle(),"drain timeout");}
        }
    }
    public static void main(String[] args)throws Exception{if(args.length!=1)throw new IllegalArgumentException("actual journal path");var temp=Files.createTempFile("k2r3-review-",".journal");try{Files.copy(Path.of(args[0]),temp,StandardCopyOption.REPLACE_EXISTING);offline(temp);Files.copy(Path.of(args[0]),temp,StandardCopyOption.REPLACE_EXISTING);boundary(temp);}finally{Files.deleteIfExists(temp);}}
}
