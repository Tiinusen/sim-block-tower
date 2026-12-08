package com.simblocktower.neoforge;

import com.simblocktower.foundation.CanonicalMobilityScope;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.navigation.RouteNetwork.Leg;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.CashTypes;
import com.simblocktower.foundation.lift.LiftFleet;
import com.simblocktower.foundation.lift.LiftTypes.Service;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.Person;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.world.*;
import java.util.*;

/** Actual ordinary lifecycle for the first supported existing save. It is not a
 * first-construction recipe. A missing/stale/unsupported profile grants nothing. */
final class OrdinaryMobilityRuntime implements AutoCloseable {
    private final ServerFoundationRuntime runtime;
    private final NativePlayerCarrier.Wire wire;
    private CanonicalMobilityScope selected;
    private CanonicalMobilityScope.Effects effects;
    private NativeLiftAccess lift;private NativeLiftCalls calls;
    private boolean installed,revoked,closed;
    private long checkedSequence=-1;
    OrdinaryMobilityRuntime(ServerFoundationRuntime runtime,NativePlayerCarrier.Wire wire){this.runtime=runtime;this.wire=Objects.requireNonNull(wire);}
    /** Only after the real port Post, never in the journal replay or on a client packet. */
    void advance(){
        if(closed||revoked||!runtime.root.healthy())return;
        if(installed){calls.advance();return;}
        if(!runtime.lane.idle())return;
        if(selected==null){
            if(checkedSequence==runtime.root.sequence())return;
            checkedSequence=runtime.root.sequence();
            var candidate=CanonicalMobilityScope.select(runtime.root,runtime.port).orElse(null);
            if(candidate!=null&&runtime.restoreStationAccess(candidate.service().id()))selected=candidate;
            return;
        }
        if(!selected.current(runtime.root,runtime.port)){
            runtime.closeStationPreparation();selected=null;checkedSequence=-1;return;
        }
        if(runtime.currentStationPlan().filter(selected.stations()::equals).isEmpty())return;
        compose();
    }
    private void compose(){
        var p=selected.stations();
        var presence=runtime.installStationPresence(p.rooms());var movement=runtime.installMovement();
        runtime.installPlayerCarrier(wire);
        var stops=p.access().stops().stream().map(t->new NativeLiftAccess.StationAccess(t.station(),t.queue(),t.egress(),t.through(),t.walk())).toList();
        lift=runtime.openLiftAccess(selected.service().id(),p.access().palette(),stops);
        effects=new CanonicalMobilityScope.Effects(runtime.root,selected);calls=new NativeLiftCalls(runtime,lift,selected);
        // Missing proof ports remain negative. No free build/payment path, no new
        // population, no virtual mobility and no inferred revenue.
        var driver=runtime.root.driver(new SimulationDriver.Ports(presence::qualified,(o,period,t)->CashTypes.RevenueProof.UNKNOWN,movement,(person,trip)->false,null,0,null,0,movement),Set.of(Mode.WALK,Mode.LIFT),64,null,0,null,null,lift.ports(accessPolicy()));
        driver.installRunGuard(this::current);
        runtime.installRoomInputProducer(driver,128);
        runtime.closeStationPreparation();
        checkedSequence=runtime.root.sequence();installed=true;
        runtime.enableDriverPosts(()->ServerFoundationRuntime.ordinaryDayTime(runtime.level()),1000);
    }
    private LiftFleet.AccessPolicy accessPolicy(){
        return new LiftFleet.AccessPolicy(){
            public boolean allowed(Person person,Service s){return current()&&s.equals(selected.service());}
            // Do not invent a public admission policy or a player interaction. The
            // existing real ticket can retain its original custody, never a new one.
            public boolean allowedPlayer(UUID player,Service s){return current()&&s.equals(selected.service())&&runtime.root.lifts.ticket(player).filter(t->t.player()&&t.service().equals(s.id())).isPresent();}
        };
    }
    /** Logical configuration can be reused only within the installed journal
     * sequence. Native body/block/chunk evidence is never cached here. */
    boolean current(){
        if(!installed||closed||revoked||!runtime.root.healthy()||runtime.lane.metrics().inFlight())return false;
        if(checkedSequence!=runtime.root.sequence()){
            checkedSequence=runtime.root.sequence();
            if(!selected.current(runtime.root,runtime.port)){
                halt();return false;
            }
        }
        return true;
    }
    void halt(){if(!revoked){revoked=true;if(calls!=null)calls.close();if(selected!=null)runtime.root.lifts.invalidateShaftObservation(selected.service().id());}}
    boolean stationsCurrent(){return current()&&runtime.root.stationAccessCommissioning.currentPlan(selected.service().id(),runtime.port).filter(selected.stations()::equals).isPresent();}
    boolean walkCell(UUID person,long trip,int leg,CellKey cell){
        if(!current())return false;
        var t=runtime.root.trips.trip(person).orElse(null);
        return t!=null&&t.serial()==trip&&t.index()==leg&&t.current().mode()==Mode.WALK&&selected.walkAllows(new Leg(t.current().edge(),t.current().revision()),cell)&&lift.ordinaryWalkReady(cell);
    }
    boolean anchorCell(UUID node,CellKey cell){return current()&&selected.anchorAllows(node,cell)&&lift.ordinaryWalkReady(cell);}
    boolean revoked(){return revoked||closed;}
    boolean permits(MutationIntent i){return effects!=null&&current()&&effects.permits(i);}
    Transition<WorldMutationGateway.Result> group(CellGroup g,boolean recovery,CellGroup.Port port){
        if(!stationsCurrent())return Transition.done(new WorldMutationGateway.Result(WorldMutationGateway.Code.PENDING,"ORDINARY_PROFILE_WAIT"));
        return effects.execute(g,recovery,runtime.port,()->recovery?runtime.root.world.planReopenRestoredGroup(g,port):runtime.root.world.planGroupAdvance(g,port));
    }
    void openCall(net.minecraft.server.level.ServerPlayer player,CellKey at){if(calls!=null&&!revoked)calls.open(player,at);else player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Lift is not in service."));}
    void chooseCall(net.minecraft.server.level.ServerPlayer player,UUID nonce,UUID station){if(calls!=null&&!revoked)calls.choose(player,nonce,station);}
    @Override public void close(){if(closed)return;closed=true;if(calls!=null)calls.close();if(lift!=null){lift.close();lift=null;}}
}
