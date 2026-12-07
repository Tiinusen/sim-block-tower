package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.Event;
import com.simblocktower.foundation.navigation.RouteNetwork.Leg;
import java.util.*;
import java.util.stream.Collectors;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import static com.simblocktower.foundation.lift.ShaftSpaceIndex.*;

/** Immutable commissioned access configuration, not body, block or chunk proof.
 * LiftFleet owns its durable identity. Native observation must still qualify every use. */
public record StationAccessProfile(UUID service, CabinGeometry.Palette palette, List<Stop> stops) {
    /** Exact durable reviewed-room generation; not a current observation. */
    public record RoomBinding(UUID section, UUID room, String identity, long generation) {
        public RoomBinding {
            Objects.requireNonNull(section); Objects.requireNonNull(room);
            if(identity==null||!identity.matches("[0-9a-f]{64}")||generation<1)throw new IllegalArgumentException("station room binding");
        }
    }
    public record Stop(UUID station, List<CellKey> queue, List<CellKey> egress,
                       Set<CellKey> through, Set<CellKey> walk, Leg entry, Leg onward, RoomBinding room) {
        /** Legacy unbound v1 configuration remains readable, never ordinary attachment authority. */
        public Stop(UUID station,List<CellKey> queue,List<CellKey> egress,Set<CellKey> through,Set<CellKey> walk,Leg entry,Leg onward){
            this(station,queue,egress,through,walk,entry,onward,null);
        }
        public Stop {
            Objects.requireNonNull(station); Objects.requireNonNull(entry); Objects.requireNonNull(onward);
            queue=List.copyOf(queue); egress=List.copyOf(egress); through=Set.copyOf(through); walk=Set.copyOf(walk);
            if(queue.isEmpty()||queue.size()>128||egress.isEmpty()||egress.size()>64||through.isEmpty()||walk.size()>256)
                throw new IllegalArgumentException("station access budget");
            var reserved=new HashSet<CellKey>();
            for(var c:queue)if(!reserved.add(c))throw new IllegalArgumentException("duplicate queue cell");
            for(var c:egress)if(!reserved.add(c))throw new IllegalArgumentException("overlapping queue/egress");
            for(var c:through)if(!reserved.add(c))throw new IllegalArgumentException("through line reserved");
            if(!walk.containsAll(reserved))throw new IllegalArgumentException("station walk scope");
            for(int i=1;i<queue.size();i++)if(!adjacent(queue.get(i-1),queue.get(i)))throw new IllegalArgumentException("discontinuous queue");
        }
        private static boolean adjacent(CellKey a,CellKey b){return a.dimension().equals(b.dimension())&&a.y()==b.y()&&Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z())==1;}
        public boolean connected(CellKey anchor){
            if(!walk.contains(anchor))return false;
            var free=new HashSet<>(walk);free.removeAll(queue);free.removeAll(egress);
            return reachable(anchor,walk).size()==walk.size()&&reachable(anchor,free).containsAll(through);
        }
        private static Set<CellKey> reachable(CellKey anchor,Set<CellKey> cells){
            var reached=new HashSet<CellKey>();if(!cells.contains(anchor))return reached;
            var pending=new ArrayDeque<CellKey>();reached.add(anchor);pending.add(anchor);
            while(!pending.isEmpty()){var a=pending.remove();for(var b:cells)if(!reached.contains(b)&&adjacent(a,b)){reached.add(b);pending.add(b);}}
            return reached;
        }
    }
    public StationAccessProfile {
        Objects.requireNonNull(service); Objects.requireNonNull(palette); stops=List.copyOf(stops);
        if(!StationDoor.support(palette.deck())||!Set.of("stone","iron","glass","obsidian").containsAll(List.of(palette.roof(),palette.ends())))throw new IllegalArgumentException("unsupported static cabin palette");
        if(stops.size()<2||stops.size()>128||stops.stream().map(Stop::station).distinct().count()!=stops.size())throw new IllegalArgumentException("distinct station access required");
        validateRoomBindings(stops);
    }
    public boolean roomBound(){return stops.getFirst().room()!=null;}
    private static void validateRoomBindings(List<Stop> stops){
        if(stops.getFirst().room()==null){if(stops.stream().anyMatch(t->t.room()!=null))throw new IllegalArgumentException("mixed station room binding");return;}
        var sections=new HashSet<UUID>();var rooms=new HashSet<UUID>();
        for(var t:stops)if(t.room()==null||!sections.add(t.room().section())||!rooms.add(t.room().room()))throw new IllegalArgumentException("distinct station room binding required");
    }
    /** Structural parity with loaded adapter; does not establish collision/support/availability. */
    static void validate(Service s,Layout l,Stop stop,CellKey anchor){
        var station=s.station(stop.station());
        if(!CabinGeometry.matches(s,l))throw new IllegalArgumentException("registered physical layout required");
        boolean shared=s.capacity()>CabinGeometry.dockFeet(s,l,station.node(),true).size();
        if(shared&&(s.profile()!=Profile.STANDARD||s.capacity()>21))throw new IllegalArgumentException("unsupported shared-seat profile");
        if(stop.egress().size()<(s.profile()==Profile.STANDARD?Math.max(21,s.capacity()):s.capacity())||!stop.connected(anchor)||stop.queue().contains(anchor)||stop.egress().contains(anchor)||stop.through().contains(anchor))throw new IllegalArgumentException("station anchor/capacity/connectivity");
        for(var foot:CabinGeometry.dockFeet(s,l,station.node(),true))for(boolean exiting:List.of(false,true))if(!stop.through().contains(CabinGeometry.doorApproach(l,foot,exiting)))throw new IllegalArgumentException("station door approach not kept clear");
        validateWalk(s,l,stop,station);
    }
    private static void validateWalk(Service s,Layout l,Stop stop,Station station){
        var shaft=l.volume(s);var door=StationDoor.shape(s,l,station.node(),true).leaves();
        for(var c:stop.walk())if(!c.dimension().equals(l.dimension())||c.y()!=station.height()||shaft.contains(c)||door.containsKey(c))throw new IllegalArgumentException("station walk outside access envelope");
    }
    // Each event stays within the bounded journal field size; sets are canonicalized, queue/exit order preserved.
    private static String cells(Collection<CellKey> cells,boolean ordered){
        var stream=cells.stream().map(c->c.x()+","+c.y()+","+c.z());return (ordered?stream:stream.sorted()).collect(Collectors.joining(";"));
    }
    private static List<CellKey> cells(String value,String dim){
        return Arrays.stream(value.split(";",-1)).map(v->{var a=v.split(",",-1);if(a.length!=3)throw new IllegalArgumentException("station cell encoding");return new CellKey(dim,Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));}).toList();
    }
    static Event encode(String kind,UUID service,CabinGeometry.Palette palette,Stop stop){
        var base=Event.of(kind,service,stop.station(),palette.deck(),palette.roof(),palette.ends(),cells(stop.queue(),true),cells(stop.egress(),true),cells(stop.through(),false),cells(stop.walk(),false),stop.entry().edge(),stop.entry().revision(),stop.onward().edge(),stop.onward().revision());
        if(stop.room()==null)return base;
        var r=stop.room();var fields=new ArrayList<>(base.fields());fields.addAll(List.of(r.section().toString(),r.room().toString(),r.identity(),Long.toString(r.generation())));
        return new Event(kind,fields);
    }
    private static Set<CellKey> distinct(List<CellKey> cells){var set=Set.copyOf(cells);if(set.size()!=cells.size())throw new IllegalArgumentException("duplicate station set member");return set;}
    static Stop decode(Event event,String dim){
        var f=event.fields();boolean bound=event.kind().endsWith(".v2");
        if(f.size()!=(bound?17:13))throw new IllegalArgumentException("station access event shape");
        var room=bound?new RoomBinding(UUID.fromString(f.get(13)),UUID.fromString(f.get(14)),f.get(15),Long.parseLong(f.get(16))):null;
        return new Stop(UUID.fromString(f.get(1)),cells(f.get(5),dim),cells(f.get(6),dim),distinct(cells(f.get(7),dim)),distinct(cells(f.get(8),dim)),new Leg(UUID.fromString(f.get(9)),Long.parseLong(f.get(10))),new Leg(UUID.fromString(f.get(11)),Long.parseLong(f.get(12))),room);
    }
}
