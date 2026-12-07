package com.simblocktower.foundation;

import com.simblocktower.foundation.StationAccessCommissioning.ObservationPlan;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.AsyncCommandLane;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.lift.StationAccessProfile;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.util.*;

/** Save-local preparation of one exact station observation scope. No world writes,
 * body/cabin authorization, driver or independent command pump. Caller supplies a
 * no-load watch lease and invokes post only after the actual world observation Post. */
public final class StationAccessAttachment implements AutoCloseable {
    public interface Watch extends AutoCloseable { @Override void close(); }
    @FunctionalInterface public interface Watches { Watch retain(Set<CellKey> cells); }
    public enum State { OBSERVING, WAIT_ACK, REGISTERED, FAILED, CLOSED }
    private final Thread owner=Thread.currentThread();
    private final SimulationRoot root;
    private final AsyncCommandLane lane;
    private final WorldCellsPort world;
    private final ObservationPlan exact;
    private final Watch watch;
    private AsyncCommandLane.Ticket<Boolean> ticket;
    private State state;
    private long lastPost, after;
    private boolean released;

    private StationAccessAttachment(SimulationRoot root,AsyncCommandLane lane,WorldCellsPort world,
                                    ObservationPlan exact,Watches watches,long ordinal,boolean proposal){
        this.root=root;this.lane=lane;this.world=world;this.exact=exact;
        lastPost=after=ordinal;state=proposal?State.OBSERVING:State.REGISTERED;
        watch=Objects.requireNonNull(watches.retain(exact.cells()));
    }
    public static Optional<StationAccessAttachment> propose(SimulationRoot root,AsyncCommandLane lane,WorldCellsPort world,
                                                           StationAccessProfile proposal,Watches watches,long ordinal){
        if(!root.healthy()||!lane.idle())return Optional.empty();
        return root.stationAccessCommissioning.reviewedProposal(proposal,world)
                .map(p->new StationAccessAttachment(root,lane,world,p,watches,ordinal,true));
    }
    public static Optional<StationAccessAttachment> restore(SimulationRoot root,AsyncCommandLane lane,WorldCellsPort world,
                                                           UUID service,Watches watches,long ordinal){
        if(!root.healthy()||!lane.idle())return Optional.empty();
        return root.stationAccessCommissioning.reviewedPlan(service,world)
                .map(p->new StationAccessAttachment(root,lane,world,p,watches,ordinal,false));
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("station attachment owner only");}
    public State state(){owner();return state;}
    /** One later actual observation Post, before the owning runtime pumps the lane. */
    public void post(long ordinal){
        owner();if(state==State.CLOSED||state==State.FAILED)return;
        if(ordinal<=lastPost)throw new IllegalArgumentException("station observation Post must advance");
        lastPost=ordinal;
        if(!root.healthy()){fail();return;}
        if(state==State.WAIT_ACK){acknowledge(ordinal);return;}
        if(!lane.idle())return;
        if(!logicalCurrent()){fail();return;}
        if(state==State.OBSERVING&&root.stationAccessCommissioning.currentProposal(exact.access(),world).filter(exact::equals).isPresent()){
            var submitted=lane.submit(this::registerCurrent);
            if(submitted.isPresent()){ticket=submitted.orElseThrow();state=State.WAIT_ACK;}
            else fail();
        }
    }
    private boolean logicalCurrent(){
        var c=root.stationAccessCommissioning;
        var plan=state==State.OBSERVING?c.reviewedProposal(exact.access(),world):c.reviewedPlan(exact.access().service(),world);
        return plan.filter(exact::equals).isPresent();
    }
    private Transition<Boolean> registerCurrent(){
        // A queued command must not survive closure or a changed observation scope.
        if(state!=State.WAIT_ACK||!root.stationAccessCommissioning.currentProposal(exact.access(),world).filter(exact::equals).isPresent())
            throw new IllegalStateException("station proposal no longer current");
        return root.stationAccessCommissioning.planRegister(exact.access(),world);
    }
    private void acknowledge(long ordinal){
        switch(ticket.state()){
            case QUEUED,PERSISTING -> { }
            case REJECTED,UNKNOWN -> fail();
            case SUCCEEDED -> {state=State.REGISTERED;after=ordinal;ticket=null;}
        }
    }
    /** Fresh physical room readback only, not a retained positive proof. Re-observe
     * on every call; never release movement authority from this result alone. */
    public Optional<ObservationPlan> currentPlan(){
        owner();if(state!=State.REGISTERED||lastPost<=after||!root.healthy()||!lane.idle())return Optional.empty();
        if(!logicalCurrent()){fail();return Optional.empty();}
        return root.stationAccessCommissioning.currentPlan(exact.access().service(),world).filter(exact::equals);
    }
    private void release(){if(!released){released=true;watch.close();}}
    private void fail(){state=State.FAILED;release();}
    @Override public void close(){owner();state=State.CLOSED;release();}
}
