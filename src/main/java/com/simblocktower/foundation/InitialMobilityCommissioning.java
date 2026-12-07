package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.util.*;

/** Actual first commissioning command sequence. No durable cursor or new owner:
 * repeat exact commands from the existing paid/route/commission/Fleet facts. No writes
 * to Minecraft, purchase, recruitment, Start, synthetic authority or implicit migration. */
public final class InitialMobilityCommissioning {
    public enum State { PROGRESS, WAIT, COMPLETE, REFUSED }
    public record Step(State state,String reason){}
    private final SimulationRoot root;private final InitialMobilityPlan plan;
    public InitialMobilityCommissioning(SimulationRoot root,InitialMobilityPlan plan){this.root=Objects.requireNonNull(root);this.plan=Objects.requireNonNull(plan);}
    private static Transition<Step> done(State s,String why){return Transition.done(new Step(s,why));}
    private static Transition<Step> advance(Transition<?> t,String why){return new Transition<>(t.events(),new Step(t.events().isEmpty()?State.WAIT:State.PROGRESS,why),t.afterInstall());}
    public boolean administrator(UUID actor){var tower=plan.shaft().service().tower();return root.towers.state().started()&&root.towers.activeCount()==1&&root.towers.administrator(tower).filter(actor::equals).isPresent()&&root.towers.membership(actor).filter(m->m.tower().equals(tower)).isPresent();}
    /** Exact already-paid and finished scope; no raw plan registration here. */
    public boolean paidSection(Section section){
        if(root.builds.section(section.id()).filter(section::equals).isEmpty())return false;
        var order=root.crewOrders.view(section.id()).orElse(null);
        return order!=null&&order.closed()&&order.members().isEmpty()&&!order.order().bootstrap()&&root.buildPayments.consumedPayment(section.id(),section.tower()).filter(order.order().payment()::equals).isPresent();
    }
    private boolean paidAndOwned(Section section){return paidSection(section)&&root.builds.verifiedOwnershipCurrent(section.id());}
    private boolean registeredExact(){
        var p=plan.shaft();var c=root.lifts.soleCar().orElse(null);
        return c!=null&&c.id().equals(p.car())&&c.service().equals(p.service().id())&&root.lifts.service(p.service().id()).filter(p.service()::equals).isPresent()&&root.lifts.layout(p.service().id()).filter(p.layout()::equals).isPresent()&&transferredExact();
    }
    private boolean transferredExact(){var cells=root.builds.shaftTransferCells();return cells.keySet().equals(com.simblocktower.foundation.lift.InitialShaftGeometry.exclusive(plan.shaft().service(),plan.shaft().layout()))&&cells.values().stream().allMatch(plan.shaft().service().id()::equals);}
    public Transition<Step> planStep(UUID actor,WorldCellsPort world,InitialShaftCommissioning.Clearance clearance){
        if(!administrator(actor)||root.hasRuntimeDriver())return done(State.REFUSED,"CURRENT_ADMIN_BEFORE_DRIVER_REQUIRED");
        if(root.reception.layout(plan.shaft().service().tower()).isEmpty())return done(State.WAIT,"RECEPTION_REQUIRED");
        boolean registered=root.lifts.serviceCount()!=0;
        if(registered&&!registeredExact())return done(State.REFUSED,"DIFFERENT_EXISTING_SERVICE");
        if(!identityCompatible())return done(State.REFUSED,"EXISTING_DECLARATION_CHANGED");
        if(!plan.sections().stream().allMatch(this::paidSection))return done(State.WAIT,"EXACT_PAID_CLOSED_SECTIONS_REQUIRED");
        if(!registered&&!plan.shaftSections().stream().allMatch(this::paidAndOwned))return done(State.WAIT,"VERIFIED_SHAFT_CONSTRUCTION_REQUIRED");
        for(var room:plan.rooms()){
            var next=roomStep(room,world);if(next!=null)return next;
        }
        if(!registered)return shaftStep(world,clearance);
        return finishStations(world);
    }
    /** Reject known identity conflicts before doing any additional journal work. */
    private boolean identityCompatible(){
        for(var room:plan.rooms()){
            if(root.routes.node(room.station().id()).filter(n->!n.equals(room.station())).isPresent()||root.routes.node(room.corridor().id()).filter(n->!n.equals(room.corridor())).isPresent())return false;
            if(root.commissioning.view(room.section().id()).filter(v->!v.intent().equals(room.intent())).isPresent()||!edgeCompatible(room.entry())||!edgeCompatible(room.onward()))return false;
        }
        return plan.lifts().stream().allMatch(this::edgeCompatible);
    }
    private boolean edgeCompatible(com.simblocktower.foundation.navigation.RouteNetwork.Edge e){return root.routes.edge(e.id()).filter(old->!old.equals(e)).isEmpty();}
    private Transition<Step> finishStations(WorldCellsPort world){
        var access=plan.access(root,world);var existing=root.lifts.stationAccess(access.service());
        if(existing.isPresent()&&!existing.get().equals(access))return done(State.REFUSED,"DIFFERENT_EXISTING_STATION_ACCESS");
        // Install routes while still lane-only. The station profile is the last commit
        // that makes ordinary scope selection possible, even across a crash/restart.
        if(existing.isEmpty()&&root.stationAccessCommissioning.currentProposal(access,world).isEmpty())return done(State.WAIT,"CURRENT_STATION_PROPOSAL_REQUIRED");
        for(var edge:plan.lifts()){
            var old=root.routes.edge(edge.id());if(old.isEmpty()){
                if(existing.isPresent())return done(State.REFUSED,"EXISTING_PROFILE_WITH_MISSING_LIFT_ROUTE");
                return advance(root.routes.planEdge(edge),"LIFT_ROUTE_REGISTERED");
            }
            if(!old.get().equals(edge))return done(State.REFUSED,"LIFT_ROUTE_CHANGED");
        }
        if(existing.isEmpty())return accessStep(access,world);
        if(root.stationAccessCommissioning.currentPlan(access.service(),world).isEmpty())return done(State.WAIT,"CURRENT_STATIONS_REQUIRED");
        return done(State.COMPLETE,"COMMISSIONED_NOT_MOVEMENT_PROOF");
    }
    private Transition<Step> shaftStep(WorldCellsPort world,InitialShaftCommissioning.Clearance clearance){
        var c=new InitialShaftCommissioning(root);var inspected=c.inspectConstructionHandover(plan.shaft(),world,clearance);
        if(inspected.status()!=InitialShaftCommissioning.Status.READY)return done(State.WAIT,"SHAFT_"+inspected.status());
        return advance(c.planRegisterConstruction(plan.shaft(),world,clearance),"SHAFT_REGISTERED");
    }
    private Transition<Step> accessStep(com.simblocktower.foundation.lift.StationAccessProfile access,WorldCellsPort world){
        if(root.stationAccessCommissioning.currentProposal(access,world).isEmpty())return done(State.WAIT,"CURRENT_STATION_PROPOSAL_REQUIRED");
        return advance(root.stationAccessCommissioning.planRegister(access,world),"STATIONS_REGISTERED");
    }
    private boolean currentRoomConstruction(InitialMobilityPlan.Room room,WorldCellsPort world){
        var profile=new RoomVolumeReadback(room.profile(),root.builds,root.routes,root.world,world);
        return paidAndOwned(room.section())&&paidAndOwned(room.floor())&&world.roomExposureAllowed(profile.expected().keySet())&&root.builds.physicallyCurrent(room.section().id(),world)&&root.builds.physicallyCurrent(room.floor().id(),world);
    }
    private Transition<Step> roomStep(InitialMobilityPlan.Room room,WorldCellsPort world){
        if(!currentRoomConstruction(room,world))return done(State.WAIT,"CURRENT_TRANSIT_CONSTRUCTION_REQUIRED");
        for(var node:List.of(room.station(),room.corridor())){
            var old=root.routes.node(node.id());if(old.isEmpty())return advance(root.routes.planNode(node),"STATION_NODE_REGISTERED");
            if(!old.get().equals(node))return done(State.REFUSED,"STATION_NODE_CHANGED");
        }
        for(var edge:List.of(room.entry(),room.onward())){
            var old=root.routes.edge(edge.id());if(old.isEmpty())return advance(root.routes.planEdge(edge),"WALK_ROUTE_REGISTERED");
            if(!old.get().equals(edge))return done(State.REFUSED,"WALK_ROUTE_CHANGED");
        }
        var v=root.commissioning.view(room.section().id());
        if(v.isEmpty())return advance(root.commissioning.planDeclare(room.intent()),"TRANSIT_DECLARED");
        if(!v.get().intent().equals(room.intent()))return done(State.REFUSED,"TRANSIT_INTENT_CHANGED");
        var read=new RoomVolumeReadback(room.profile(),root.builds,root.routes,root.world,world);
        if(v.get().phase()==RoomCommissioning.Phase.WAITING)return advance(root.roomInputs.planCommissionTransit(read,world),"TRANSIT_COMMISSIONED");
        if(v.get().phase()!=RoomCommissioning.Phase.COMMISSIONED||root.roomInputs.profileState(room.section().id()).filter(p->p.active()&&p.generation()==1&&p.identity().equals(read.profileIdentity())).isEmpty())return done(State.REFUSED,"TRANSIT_PROFILE_CHANGED");
        return null;
    }
}
