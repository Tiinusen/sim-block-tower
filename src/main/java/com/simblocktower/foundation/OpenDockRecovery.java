package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.lift.StationDoor;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.Layout;
import com.simblocktower.foundation.world.CellGroup;
import com.simblocktower.foundation.world.WorldMutationGateway;
import java.util.*;
import java.util.function.Predicate;

/** Read-only original opening evidence and passenger roles for a stationary open
 * dock. A journal receipt does not re-arm a car or prove any current native body,
 * door, support, or client observation. No new recovery journal owner. */
public final class OpenDockRecovery {
    private OpenDockRecovery(){}
    private static final int MAX_OPEN_REVISIONS=256;
    public enum Role { BOARDING, RETAINED, EXITING }
    public static boolean supported(Phase phase){return phase==Phase.BOARD||phase==Phase.ALIGHT;}

    /** No waiting/offered passenger is accepted as an already arrived rider.
     * Only the destination's still-custodial rider may be outside the deep cabin. */
    public static Optional<Role> role(Car car,Ticket ticket){
        if(!supported(car.phase())||!car.id().equals(ticket.car())||!car.service().equals(ticket.service()))return Optional.empty();
        if(ticket.state()==TicketState.OFFERED)return car.phase()==Phase.BOARD&&car.station().equals(ticket.from())?Optional.of(Role.BOARDING):Optional.empty();
        if(ticket.state()!=TicketState.RIDING)return Optional.empty();
        if(car.station().equals(ticket.to()))return car.phase()==Phase.ALIGHT?Optional.of(Role.EXITING):Optional.empty();
        return Optional.of(Role.RETAINED);
    }
    /** Required new player frame arm state at a separately verified supported
     * pose. Departing riders remain disarmed even when still deep in the cab.
     * Retained riders may never recover from an exterior pose. */
    public static Optional<Boolean> arm(Role role,boolean deep){
        Objects.requireNonNull(role);
        if(role==Role.RETAINED&&!deep)return Optional.empty();
        return Optional.of(role!=Role.EXITING&&deep);
    }
    /** Check the original operation, exact geometry and current cell revisions.
     * No fallback to a more distant receipt when a nearer candidate is invalid. */
    public static Optional<CellGroup> reviewed(SimulationRoot root,Action action){
        var car=root.lifts.car(action.car()).orElse(null);
        if(car==null||!supported(car.phase())||root.lifts.reconciledCar(car.id())||!root.lifts.action(car.id()).filter(action::equals).isPresent())return Optional.empty();
        var service=root.lifts.service(car.service()).orElseThrow();var layout=root.lifts.layout(car.service()).orElse(null);
        if(layout==null)return Optional.empty();
        var firstOffset=car.phase()==Phase.ALIGHT?1:2;
        for(int offset=firstOffset;offset<=MAX_OPEN_REVISIONS&&offset<action.revision();offset++){
            long revision=action.revision()-offset;
            var opening=new Action(action.car(),revision,action.session(),action.observationEpoch(),Phase.OPENING);
            var entry=root.world.group(StationDoor.id(opening)).orElse(null);if(entry==null)continue;
            return matches(service,layout,car.station(),opening,entry,d->baseline(root,service,d))?Optional.of(entry.intent()):Optional.empty();
        }
        return Optional.empty();
    }
    /** Logical receipt matching, separate from actual native door/cabin/body
     * readback. The supplied baseline predicate cannot create a receipt. */
    static boolean matches(Service service,Layout layout,UUID station,Action opening,WorldMutationGateway.GroupEntry entry,Predicate<CellGroup.Delta> baseline){
        var group=entry.intent();
        if(opening.phase()!=Phase.OPENING||entry.phase()!=WorldMutationGateway.Phase.VERIFIED||!group.id().equals(StationDoor.id(opening))||!group.subject().equals(opening.car())||!group.tower().equals(service.tower())||group.revision()!=opening.revision()||!group.command().equals(StationDoor.COMMAND))return false;
        var open=StationDoor.shape(service,layout,station,true);var closed=StationDoor.shape(service,layout,station,false);
        var keys=new HashSet<>(open.leaves().keySet());keys.addAll(open.supports());
        return keys.equals(group.keys())&&group.cells().stream().allMatch(d->doorDelta(d,open,closed)&&baseline.test(d));
    }
    private static boolean doorDelta(CellGroup.Delta d,StationDoor.Shape open,StationDoor.Shape closed){
        if(open.leaves().containsKey(d.key()))return closed.leaves().get(d.key()).equals(d.before())&&open.leaves().get(d.key()).equals(d.after());
        return open.supports().contains(d.key())&&!d.changes()&&StationDoor.support(d.after());
    }
    private static boolean baseline(SimulationRoot root,Service s,CellGroup.Delta d){
        var cell=root.world.cellState(d.key()).orElse(null);
        return cell!=null&&!cell.quarantined()&&cell.owner().equals(s.tower())&&cell.revision()==d.revision()+(d.changes()?1:0)&&cell.expected().equals(d.after())&&root.world.activeOperation(d.key()).isEmpty()&&!root.world.hasPhysicalFence(d.key());
    }
}
