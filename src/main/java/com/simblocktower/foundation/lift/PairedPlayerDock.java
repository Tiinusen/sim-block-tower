package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.core.Ids.CellKey;
import java.util.*;
import java.util.function.BiPredicate;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import static com.simblocktower.foundation.lift.ShaftSpaceIndex.*;

/** A bounded two-player STANDARD dock geometry, derived from the exact reviewed
 * station profile. Distinct columns, no overlapping terminal slots, no new
 * durable seat owner and no native body, block or movement proof. */
public final class PairedPlayerDock {
    public record Column(int index,CellKey seat,CellKey landing,Set<CellKey> path){
        public Column{path=Set.copyOf(path);}
        public boolean contains(Collection<CellKey> footprint){return !footprint.isEmpty()&&path.containsAll(footprint);}
    }
    private final UUID service;
    private final Map<UUID,List<Column>> stops;
    private PairedPlayerDock(UUID service,Map<UUID,List<Column>> stops){this.service=service;this.stops=Map.copyOf(stops);}
    public static Optional<PairedPlayerDock> reviewed(Service s,Layout l,StationAccessProfile profile){
        if(s.capacity()!=2||s.profile()!=Profile.STANDARD||!CabinGeometry.matches(s,l)||!profile.service().equals(s.id())||!profile.roomBound()||profile.stops().size()!=s.stations().size())return Optional.empty();
        var stops=new HashMap<UUID,List<Column>>();
        for(int i=0;i<s.stations().size();i++){
            var station=s.stations().get(i);var access=profile.stops().get(i);
            if(!station.node().equals(access.station())||access.queue().size()<2)return Optional.empty();
            var columns=new ArrayList<Column>();
            for(int across=1;across<=2;across++){
                var c=column(l,station.height(),across);
                if(!reviewedColumn(c,l,station.height(),access))return Optional.empty();
                columns.add(c);
            }
            stops.put(station.node(),List.copyOf(columns));
        }
        return Optional.of(new PairedPlayerDock(s.id(),stops));
    }
    private static Column column(Layout l,int y,int across){
        var path=new HashSet<CellKey>();for(int depth=9;depth<=16;depth++)path.add(l.localCell(across,y,depth));
        return new Column(across,l.localCell(across,y,9),l.localCell(across,y,16),path);
    }
    private static boolean reviewedColumn(Column c,Layout l,int y,StationAccessProfile.Stop access){
        for(int depth=13;depth<=15;depth++)if(!access.through().contains(l.localCell(c.index(),y,depth)))return false;
        return access.egress().contains(c.landing())&&access.walk().contains(c.landing());
    }
    public List<Column> columns(UUID station){return stops.getOrDefault(station,List.of());}
    public Optional<Column> at(UUID station,Collection<CellKey> footprint){return columns(station).stream().filter(c->c.contains(footprint)).findFirst();}
    public Optional<Column> seat(UUID station,CellKey cell){return columns(station).stream().filter(c->c.seat().equals(cell)).findFirst();}
    public Optional<Column> landing(UUID station,CellKey cell){return columns(station).stream().filter(c->c.landing().equals(cell)).findFirst();}
    /** Two distinct original tickets, in FIFO order. An already observed entering or deep
     * occupant retains its column. The other offer may only use the other
     * rear seat, not another cell behind/in front of the occupant. */
    public Optional<Map<UUID,Column>> assign(Car car,List<Ticket> custody,Map<UUID,Column> occupied,BiPredicate<Ticket,Column> available){
        var columns=columns(car.station());
        if(car.phase()!=Phase.BOARD||!service.equals(car.service())||columns.size()!=2||!pair(car,custody)||!observed(custody,columns,occupied))return Optional.empty();
        var result=new HashMap<>(occupied);var free=new ArrayList<>(columns);free.removeAll(occupied.values());
        for(var t:custody.stream().sorted(Comparator.comparingLong(Ticket::order)).toList()){
            if(result.containsKey(t.person()))continue;
            if(t.state()!=TicketState.OFFERED||!t.from().equals(car.station()))return Optional.empty();
            var next=free.stream().filter(c->available.test(t,c)).findFirst().orElse(null);
            if(next==null)return Optional.empty();result.put(t.person(),next);free.remove(next);
        }
        return Optional.of(Map.copyOf(result));
    }
    public static boolean pair(Car car,List<Ticket> custody){
        if(custody.size()!=2||custody.getFirst().person().equals(custody.getLast().person())||custody.getFirst().order()==custody.getLast().order())return false;
        return custody.stream().allMatch(t->t.player()&&car.id().equals(t.car())&&car.service().equals(t.service())&&(t.state()==TicketState.RIDING||t.state()==TicketState.OFFERED&&car.phase()==Phase.BOARD&&t.from().equals(car.station())));
    }
    private static boolean observed(List<Ticket> custody,List<Column> columns,Map<UUID,Column> occupied){
        return occupied.keySet().stream().allMatch(id->custody.stream().anyMatch(t->t.person().equals(id)))&&columns.containsAll(occupied.values())&&new HashSet<>(occupied.values()).size()==occupied.size();
    }
}
