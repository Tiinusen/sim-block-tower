package com.simblocktower.foundation.lift;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import java.util.*;
import java.util.function.Predicate;

/** Deterministic LOOK candidate. Never reverses a car with riders. No physical claims are made here. */
final class DirectionalStopPlanner {
    record Stop(UUID station,Direction direction){}
    Optional<Stop> next(Service s,Car c,LiftQueueIndex q,Predicate<Ticket> callsAllowed){
        var riders=q.custody(c.id());
        if(!riders.isEmpty())return Optional.of(withRiders(s,c,q,riders,callsAllowed));
        return q.oldestEligible(s,callsAllowed).map(t->new Stop(t.from(),s.direction(t.from(),t.to())));
    }
    private Stop withRiders(Service s,Car c,LiftQueueIndex q,List<Ticket> riders,Predicate<Ticket> callsAllowed){
        Direction dir=c.direction();if(dir==Direction.NONE)throw new IllegalStateException("riders require direction");
        int current=s.station(c.station()).height();
        var destinations=new HashSet<UUID>();riders.forEach(t->destinations.add(t.to()));
        List<Station> ordered=s.stations();if(dir==Direction.DOWN)ordered=ordered.reversed();
        for(var station:ordered){
            if(Direction.between(current,station.height())!=dir)continue;
            if(destinations.contains(station.node())||riders.size()<s.capacity()&&q.head(s,station.node(),dir,1).stream().anyMatch(callsAllowed))return new Stop(station.node(),dir);
        }
        throw new IllegalStateException("no forward passenger destination");
    }
}
