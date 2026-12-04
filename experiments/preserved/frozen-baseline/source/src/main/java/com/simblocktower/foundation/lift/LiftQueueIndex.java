package com.simblocktower.foundation.lift;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import java.util.*;
import java.util.function.Predicate;

/** Derived indexes; only tickets are durable. Opposite directions retain independent FIFO order. */
final class LiftQueueIndex {
    private record Key(UUID service,UUID station,Direction direction){}
    private static final Comparator<Ticket> AGE=Comparator.comparingLong(Ticket::order).thenComparing(Ticket::person);
    private final Map<Key,NavigableSet<Ticket>> queues=new HashMap<>();
    private final Map<UUID,NavigableSet<Ticket>> custody=new HashMap<>();
    private Key key(Service s,Ticket t){return new Key(s.id(),t.from(),s.direction(t.from(),t.to()));}
    void add(Service s,Ticket t){
        if(t.state()==TicketState.WAITING){queues.computeIfAbsent(key(s,t),k->new TreeSet<>(AGE)).add(t);}
        else custody.computeIfAbsent(Objects.requireNonNull(t.car()),k->new TreeSet<>(AGE)).add(t);
    }
    void remove(Service s,Ticket t){
        if(t.state()==TicketState.WAITING){remove(queues,key(s,t),t);}else remove(custody,t.car(),t);
    }
    private static <K>void remove(Map<K,NavigableSet<Ticket>> map,K key,Ticket t){var set=map.get(key);if(set==null||!set.remove(t))throw new IllegalStateException("queue index mismatch");if(set.isEmpty())map.remove(key);}
    List<Ticket> head(Service s,UUID station,Direction direction,int limit){return queues.getOrDefault(new Key(s.id(),station,direction),Collections.emptyNavigableSet()).stream().limit(limit).toList();}
    /** At most two heads per registered station. Blocked heads do not stall other stations. */
    Optional<Ticket> oldestEligible(Service s,Predicate<Ticket> eligible){
        var oldest=Optional.<Ticket>empty();
        for(var station:s.stations())for(var direction:List.of(Direction.UP,Direction.DOWN)){
            var head=head(s,station.node(),direction,1);
            if(!head.isEmpty()&&eligible.test(head.getFirst())&&(oldest.isEmpty()||AGE.compare(head.getFirst(),oldest.get())<0))oldest=Optional.of(head.getFirst());
        }
        return oldest;
    }
    boolean hasWaiting(Service s){return oldestEligible(s,t->true).isPresent();}
    List<Ticket> custody(UUID car){return List.copyOf(custody.getOrDefault(car,Collections.emptyNavigableSet()));}
}
