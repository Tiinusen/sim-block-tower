package com.simblocktower.foundation;

import com.simblocktower.foundation.business.RoomCommissioning;
import com.simblocktower.foundation.business.RoomInputBook;
import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.lift.LiftFleet;
import com.simblocktower.foundation.lift.LiftTypes.Service;
import com.simblocktower.foundation.lift.StationAccessProfile;
import com.simblocktower.foundation.lift.StationAccessProfile.Stop;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.util.*;

/** Application coordination only: exact reviewed room identity, commissioned room and
 * current full-volume readback for an explicitly proposed Fleet station configuration.
 * No second registry, world write, body/cabin proof or automatic runtime attachment. */
public final class StationAccessCommissioning {
    private final LiftFleet fleet;
    private final RoomInputBook rooms;
    private final RoomCommissioning commissioning;
    private final BuildPlanRegistry builds;
    StationAccessCommissioning(LiftFleet fleet,RoomInputBook rooms,RoomCommissioning commissioning,BuildPlanRegistry builds){
        this.fleet=fleet;this.rooms=rooms;this.commissioning=commissioning;this.builds=builds;
    }
    /** Exact logical footprint for watch acquisition, not evidence of loaded availability. */
    public record ObservationPlan(StationAccessProfile access,List<RoomVolumeReadback.Profile> rooms,Set<CellKey> cells){
        public ObservationPlan{Objects.requireNonNull(access);rooms=List.copyOf(rooms);cells=Set.copyOf(cells);}
    }
    /** Trusted server command, not a client-supplied positive qualification. Fleet owns the frame. */
    public Transition<Boolean> planRegister(StationAccessProfile profile,WorldCellsPort world){
        if(!profile.roomBound())throw new IllegalArgumentException("exact reviewed station room required");
        return fleet.planStationAccess(profile,(service,layout,candidate)->resolve(service,candidate,world).filter(StationAccessCommissioning::physicallyCurrent).isPresent());
    }
    /** Before the first registration: check the proposed configuration with the existing
     * Fleet owner and derive the watch footprint without observing or journaling anything. */
    public Optional<ObservationPlan> reviewedProposal(StationAccessProfile profile,WorldCellsPort world){return proposal(profile,world,false);}
    /** Fresh readback after watch acquisition; not a journal commit or movement grant. */
    public Optional<ObservationPlan> currentProposal(StationAccessProfile profile,WorldCellsPort world){return proposal(profile,world,true);}
    private Optional<ObservationPlan> proposal(StationAccessProfile profile,WorldCellsPort world,boolean physical){
        if(!profile.roomBound())return Optional.empty();
        try{fleet.validateStationAccessProposal(profile);}catch(IllegalArgumentException ex){return Optional.empty();}
        var resolved=resolve(fleet.service(profile.service()).orElseThrow(),profile,world);
        if(physical)resolved=resolved.filter(StationAccessCommissioning::physicallyCurrent);
        return resolved.map(list->describe(profile,list));
    }
    /** Derive the exact observation footprint before acquiring watches; never observes blocks. */
    public Optional<ObservationPlan> reviewedPlan(UUID service,WorldCellsPort world){return plan(service,world,false);}
    /** Fresh owner and loaded-volume readback after watch acquisition. Not body/cabin proof. */
    public Optional<ObservationPlan> currentPlan(UUID service,WorldCellsPort world){return plan(service,world,true);}
    public Optional<List<RoomVolumeReadback.Profile>> currentRooms(UUID service,WorldCellsPort world){return currentPlan(service,world).map(ObservationPlan::rooms);}
    private Optional<ObservationPlan> plan(UUID service,WorldCellsPort world,boolean physical){
        var access=fleet.stationAccess(service).orElse(null);
        if(access==null||!access.roomBound())return Optional.empty();
        var resolved=resolve(fleet.service(service).orElseThrow(),access,world);
        if(physical)resolved=resolved.filter(StationAccessCommissioning::physicallyCurrent);
        return resolved.map(list->describe(access,list));
    }
    private static ObservationPlan describe(StationAccessProfile access,List<RoomVolumeReadback> rooms){
        var cells=new HashSet<CellKey>();rooms.forEach(r->cells.addAll(r.expected().keySet()));
        return new ObservationPlan(access,rooms.stream().map(RoomVolumeReadback::profile).toList(),cells);
    }
    private static boolean physicallyCurrent(List<RoomVolumeReadback> rooms){return rooms.stream().allMatch(r->r.current(r.profile().section()));}
    private Optional<List<RoomVolumeReadback>> resolve(Service service,StationAccessProfile profile,WorldCellsPort world){
        Objects.requireNonNull(world);var result=new ArrayList<RoomVolumeReadback>();var nodes=new HashSet<UUID>();
        for(var stop:profile.stops()){
            var room=resolveRoom(service,stop,world).orElse(null);
            if(room==null)return Optional.empty();
            for(var node:room.profile().nodes())if(!nodes.add(node.id()))return Optional.empty();
            result.add(room);
        }
        // Bounded first native configuration (NativeStationPresence retains at most 32 nodes).
        return nodes.size()>32?Optional.empty():Optional.of(List.copyOf(result));
    }
    private Optional<RoomVolumeReadback> resolveRoom(Service service,Stop stop,WorldCellsPort world){
        var ref=stop.room();if(ref==null)return Optional.empty();
        var state=rooms.profileState(ref.section()).orElse(null);
        if(!matches(state,service,ref))return Optional.empty();
        var commissioned=commissioning.view(ref.section()).orElse(null);
        if(commissioned==null||commissioned.phase()!=RoomCommissioning.Phase.COMMISSIONED||!commissioned.intent().room().equals(ref.room())||!commissioned.intent().tower().equals(service.tower()))return Optional.empty();
        return rooms.resolveBoundProfile(ref.section(),world).filter(room->covers(room,stop));
    }
    private static boolean matches(RoomInputBook.ProfileState state,Service service,StationAccessProfile.RoomBinding ref){
        return state!=null&&state.active()&&state.room().equals(ref.room())&&state.tower().equals(service.tower())&&state.identity().equals(ref.identity())&&state.generation()==ref.generation();
    }
    private boolean covers(RoomVolumeReadback room,Stop stop){
        var profile=room.profile();
        if(profile.nodes().stream().noneMatch(n->n.id().equals(stop.station())))return false;
        var free=new HashSet<>(stop.walk());free.removeAll(stop.queue());free.removeAll(stop.egress());
        for(var leg:List.of(stop.entry(),stop.onward())){
            if(profile.edges().stream().noneMatch(e->e.id().equals(leg.edge())&&e.revision()==leg.revision()))return false;
            if(!free.containsAll(profile.walks().get(leg.edge())))return false;
        }
        var dynamic=new HashSet<CellKey>();profile.functionalStates().forEach(g->dynamic.addAll(g.cells()));
        return stop.walk().stream().allMatch(c->staticFootprint(room.expected(),dynamic,c)&&ownedFootprint(room,c));
    }
    /** This first supported configuration is two-block static clearance and full-block support.
     * Fingerprint coverage is not native collision or dynamic occupancy proof. */
    private static boolean staticFootprint(Map<CellKey,String> expected,Set<CellKey> dynamic,CellKey feet){
        var head=offset(feet,1);var support=offset(feet,-1);
        return !dynamic.contains(feet)&&!dynamic.contains(head)&&!dynamic.contains(support)
                &&"air".equals(expected.get(feet))&&"air".equals(expected.get(head))
                &&("stone".equals(expected.get(support))||"iron".equals(expected.get(support)));
    }
    private boolean ownedFootprint(RoomVolumeReadback room,CellKey feet){
        for(var c:List.of(offset(feet,-1),feet,offset(feet,1))){
            var claim=builds.claimAt(c).orElse(null);
            if(claim==null||!claim.tower().equals(room.profile().section().tower())||!claim.spec().target().equals(room.expected().get(c))||!builds.verifiedTaskOwnershipCurrent(claim))return false;
        }
        return true;
    }
    private static CellKey offset(CellKey c,int delta){return new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),delta),c.z());}
}
