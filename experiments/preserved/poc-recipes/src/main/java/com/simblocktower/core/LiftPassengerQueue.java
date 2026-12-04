package com.simblocktower.core;

import java.util.*;

/** One shaft's physically verified, FIFO hallway queues.
 *
 * A request is NOT a completed trip. The world adapter must physically observe
 * boarding and alighting before this controller changes either state. This
 * keeps server-owned players and future villagers under identical rules.
 * The controller never moves an entity, guesses a position, or teleports riders.
 */
public final class LiftPassengerQueue {
    public enum Status { WAITING, RIDING, ARRIVED, CANCELLED }
    public enum Direction { UP, DOWN, IDLE }
    public record Ticket(UUID rider, int from, int to, long order, Status status) {}
    private final int minFloor,maxFloor,capacity,maxWaiting;
    private final LinkedHashMap<UUID,Ticket> tickets=new LinkedHashMap<>();
    private long nextOrder;
    private Direction direction=Direction.IDLE;

    public LiftPassengerQueue(int minFloor,int maxFloor,int capacity,int maxWaiting){
        if(minFloor<Geometry.MIN_BASEMENT_FLOOR||maxFloor<=minFloor||capacity<1||maxWaiting<1)
            throw new IllegalArgumentException("invalid shaft, capacity or queue size");
        this.minFloor=minFloor;this.maxFloor=maxFloor;
        this.capacity=capacity;this.maxWaiting=maxWaiting;
    }
    public int capacity(){return capacity;}
    public int maxWaiting(){return maxWaiting;}
    public Direction direction(){return direction;}
    public Optional<Ticket> ticket(UUID id){return Optional.ofNullable(tickets.get(id));}
    public List<Ticket> waitingAt(int floor){
        return tickets.values().stream().filter(t->t.status()==Status.WAITING && t.from()==floor).toList();
    }
    public List<Ticket> riding(){return tickets.values().stream().filter(t->t.status()==Status.RIDING).toList();}
    public int waitingCount(){return (int)tickets.values().stream().filter(t->t.status()==Status.WAITING).count();}
    public int indexInQueue(UUID id){
        Ticket t=require(id);
        if(t.status()!=Status.WAITING)return -1;
        List<Ticket> line=waitingAt(t.from());
        for(int i=0;i<line.size();i++)if(line.get(i).rider().equals(id))return i;
        throw new IllegalStateException("ticket missing from its line");
    }
    public Ticket enqueue(UUID id,int from,int to){
        Objects.requireNonNull(id);
        if(from<minFloor||from>maxFloor||to<minFloor||to>maxFloor||from==to)
            throw new IllegalArgumentException("destination must be a different served floor");
        Ticket previous=tickets.get(id);
        if(previous!=null&&(previous.status()==Status.WAITING||previous.status()==Status.RIDING))
            throw new IllegalStateException("traveller already queued or onboard");
        if(waitingAt(from).size()>=maxWaiting)throw new IllegalStateException("hallway queue is full");
        Ticket ticket=new Ticket(id,from,to,++nextOrder,Status.WAITING);
        // LinkedHashMap.put on an existing CANCELLED/ARRIVED ticket keeps its
        // old insertion slot. A requeued actor must join at its NEW order.
        if(previous!=null)tickets.remove(id);
        tickets.put(id,ticket);
        return ticket;
    }
    /** Cancel even from the very back of the line. Reindex remaining waiters. */
    public boolean cancelWaiting(UUID id){
        Ticket ticket=tickets.get(id);
        if(ticket==null||ticket.status()!=Status.WAITING)return false;
        tickets.put(id,new Ticket(id,ticket.from(),ticket.to(),ticket.order(),Status.CANCELLED));
        return true;
    }
    /** Called only for a confirmed entity death, never for a logout/unload. */
    public void removeDead(UUID id){tickets.remove(id);}
    /** Only the front passenger may enter. No phantom boarding/line cutting. */
    public boolean confirmBoarding(UUID id,int atFloor,boolean actuallyInside,boolean doorsOpen){
        Ticket ticket=tickets.get(id);
        if(ticket==null||ticket.status()!=Status.WAITING||ticket.from()!=atFloor
                ||!doorsOpen||!actuallyInside||riding().size()>=capacity)return false;
        List<Ticket> line=waitingAt(atFloor);
        if(line.isEmpty()||!line.getFirst().rider().equals(id))return false;
        tickets.put(id,new Ticket(id,ticket.from(),ticket.to(),ticket.order(),Status.RIDING));
        return true;
    }
    /** Do not mark arrival until the person physically left at their selected floor. */
    public boolean confirmExit(UUID id,int atFloor,boolean physicallyOutside,boolean doorsOpen){
        Ticket ticket=tickets.get(id);
        if(ticket==null||ticket.status()!=Status.RIDING||ticket.to()!=atFloor
                ||!physicallyOutside||!doorsOpen)return false;
        tickets.put(id,new Ticket(id,ticket.from(),ticket.to(),ticket.order(),Status.ARRIVED));
        return true;
    }
    /** Aborting a ride is allowed only once the person is genuinely out at an open stop. */
    public boolean cancelOnboard(UUID id,boolean physicallyOutside,boolean doorsOpen){
        Ticket t=tickets.get(id);
        if(t==null||t.status()!=Status.RIDING||!physicallyOutside||!doorsOpen)return false;
        tickets.put(id,new Ticket(id,t.from(),t.to(),t.order(),Status.CANCELLED));
        return true;
    }
    /** Cancel waiting people at a stopped station, including passengers elsewhere
     * whose planned destination has ceased to accept arrivals. No rider is moved.
     * Queue order of everyone remaining is unchanged.
     */
    public List<UUID> cancelAffectedWaiting(int disabledFloor){
        ArrayList<UUID> cancelled=new ArrayList<>();
        for(Ticket t:List.copyOf(tickets.values()))if(t.status()==Status.WAITING
            &&(t.from()==disabledFloor||t.to()==disabledFloor)){
            if(cancelWaiting(t.rider()))cancelled.add(t.rider());
        }
        return List.copyOf(cancelled);
    }
    /** Reroute riders ONLY to the nearest still-enabled station. These riders
     * remain RIDING until physical exit is confirmed at their new destination.
     */
    public Map<UUID,Integer> divertRiders(int closedFloor,Collection<Integer> alternatives){
        LinkedHashMap<UUID,Integer> diverted=new LinkedHashMap<>();
        for(Ticket t:List.copyOf(tickets.values()))if(t.status()==Status.RIDING &&t.to()==closedFloor){
            int nearest=LiftStationPolicy.nearest(alternatives,closedFloor).orElseThrow(
                ()->new IllegalStateException("No safe station to evacuate occupied cabin"));
            tickets.put(t.rider(),new Ticket(t.rider(),t.from(),nearest,t.order(),Status.RIDING));
            diverted.put(t.rider(),nearest);
        }
        return Collections.unmodifiableMap(diverted);
    }
    /** Catastrophic shaft deregistration: no person remains controlled by an
     * elevator that no longer exists. This never moves a Minecraft entity.
     */
    public Set<UUID> abandonAll(){
        LinkedHashSet<UUID> affected=new LinkedHashSet<>();
        for(Ticket t:tickets.values())if(t.status()==Status.WAITING||t.status()==Status.RIDING)
            affected.add(t.rider());
        tickets.clear();
        direction=Direction.IDLE;
        return Collections.unmodifiableSet(affected);
    }
    /** Same order for all kinds of passenger. Stops are added by actual riders. */
    public SortedSet<Integer> requestedStops(){
        TreeSet<Integer> floors=new TreeSet<>();
        for(Ticket t:tickets.values()){
            if(t.status()==Status.WAITING)floors.add(t.from());
            if(t.status()==Status.RIDING)floors.add(t.to());
        }
        return Collections.unmodifiableSortedSet(floors);
    }
    /** LOOK/SCAN scheduling: continue in the current direction until that
     * direction is exhausted, then reverse. Each boarded destination is a stop,
     * not only destinations shared by the most recently boarded passengers.
     */
    public OptionalInt nextStop(int currentFloor){return nextStop(currentFloor,false);}
    /** When full, collect ONLY passenger destinations; waiting tickets stay
     * FIFO for the next trip rather than trapping a full car at this floor. */
    public OptionalInt nextStop(int currentFloor,boolean cabinFull){
        TreeSet<Integer> selectable=new TreeSet<>();
        for(Ticket t:tickets.values()){
            if(t.status()==Status.RIDING)selectable.add(t.to());
            if(t.status()==Status.WAITING&&!cabinFull)selectable.add(t.from());
        }
        SortedSet<Integer> requests=selectable;
        if(requests.isEmpty()){direction=Direction.IDLE;return OptionalInt.empty();}
        if(requests.contains(currentFloor))return OptionalInt.of(currentFloor);
        SortedSet<Integer> above=requests.tailSet(currentFloor+1);
        SortedSet<Integer> below=requests.headSet(currentFloor);
        int next;
        if(direction==Direction.UP && !above.isEmpty())next=above.first();
        else if(direction==Direction.DOWN && !below.isEmpty())next=below.last();
        else if(direction==Direction.UP && !below.isEmpty())next=below.last();
        else if(direction==Direction.DOWN && !above.isEmpty())next=above.first();
        else if(above.isEmpty())next=below.last();
        else if(below.isEmpty())next=above.first();
        else next=(above.first()-currentFloor<=currentFloor-below.last())?above.first():below.last();
        direction=next>currentFloor?Direction.UP:Direction.DOWN;
        return OptionalInt.of(next);
    }
    public void compact(){
        if(tickets.size()<=512)return;
        for(Iterator<Ticket> it=tickets.values().iterator();it.hasNext()&&tickets.size()>256;){
            Status state=it.next().status();if(state==Status.ARRIVED||state==Status.CANCELLED)it.remove();
        }
    }
    private Ticket require(UUID id){
        Ticket t=tickets.get(Objects.requireNonNull(id));
        if(t==null)throw new IllegalArgumentException("passenger not registered");
        return t;
    }
}
