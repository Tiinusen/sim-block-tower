package com.simblocktower.core;

import java.util.*;
/**
 * Minecraft-free, single-threaded, server-owned elevator traffic authority.
 * All state changes that have a physical consequence use an idempotent command/ack contract.
 * World adapters may refuse or delay ACK, never silently change domain ownership.
 * Not coupled to Entity, Level, chunk, Java UI or renderer.
 */
public final class LiftKernel {
    public enum Status { WAITING, RESERVED, BOARDING, ONBOARD, ALIGHTING, ARRIVED, CANCELLED }
    public enum Phase { IDLE, MOVING, DOORS_OPENING, ALIGHTING, BOARDING, DOORS_CLOSING, SUSPENDED }
    public enum ActionType { TRAVEL_FLOOR, OPEN_DOORS, ALIGHT_GROUP, BOARD_GROUP, CLOSE_DOORS }
    public record Request(long id, int from, int to, long issuedTick, String owner) {
        public int direction() { return Integer.compare(to,from); }
    }
    public record Action(long id, ActionType type, int carId, int from, int to, List<Long> people, long issuedTick) {
        public Action { people=List.copyOf(people); }
    }
    public record CarView(int id,int floor,int direction,Phase phase,int capacity,int occupied,
                          int reserved,int nextStop,boolean pending,boolean enabled) {}
    public record PersonView(long id,int origin,int destination,int carId,Status status,long requestTick,
                             long boardTick,long arrivedTick,String owner) {}
    public record Event(long tick,String type,String info) {}

    private static final class Person {
        final Request request; Status status=Status.WAITING; int car=-1;
        long boardTick=-1, arrivedTick=-1;
        Person(Request r){request=r;}
    }
    private static final class Car {
        final int id, capacity; int floor,direction=0,onboardCount,reservedCount; Phase phase=Phase.IDLE;
        boolean enabled=true;
        Action action;
        final TreeSet<Integer> stops=new TreeSet<>();
        Car(int id,int floor,int capacity){this.id=id;this.floor=floor;this.capacity=capacity;}
    }
    private final List<Car> cars=new ArrayList<>();
    private final LinkedHashMap<Long,Person> persons=new LinkedHashMap<>();
    private final List<Event> events=new ArrayList<>();
    private final int floors; private long tick, nextAction=1;
    private long totalStops, totalMoves, totalDoors, totalAssignments, totalAdaptiveAssignments;
    private long maxWait, stagnantTicks;
    private int maxOccupancy;
    private final TreeSet<Integer> blockedStops=new TreeSet<>();

    public LiftKernel(int floors,int[] initialFloors,int capacity){
        if(floors<2||floors>100||capacity<1||capacity>100||initialFloors.length<1||initialFloors.length>20)
            throw new IllegalArgumentException("invalid lift geometry");
        this.floors=floors;
        for(int i=0;i<initialFloors.length;i++){
            if(initialFloors[i]<0||initialFloors[i]>=floors)throw new IllegalArgumentException("start floor");
            cars.add(new Car(i,initialFloors[i],capacity));
        }
    }
    public long tickCount(){return tick;}
    public int floors(){return floors;}
    public long moves(){return totalMoves;}
    public long stops(){return totalStops;}
    public long assignments(){return totalAssignments;}
    public long adaptiveAssignments(){return totalAdaptiveAssignments;}
    public long maxWaitTicks(){return maxWait;}
    public long stagnantTicks(){return stagnantTicks;}
    public int maxOccupancy(){return maxOccupancy;}
    public Collection<Event> events(){return List.copyOf(events);}
    public void clearEvents(){events.clear();}
    public int requestCount(){return persons.size();}
    public long completed(){return persons.values().stream().filter(p->p.status==Status.ARRIVED).count();}
    public long waiting(){return persons.values().stream().filter(p->p.status==Status.WAITING||p.status==Status.RESERVED).count();}
    public boolean complete(){return !persons.isEmpty()&&persons.values().stream().allMatch(p->p.status==Status.ARRIVED||p.status==Status.CANCELLED)&&cars.stream().allMatch(c->c.action==null);}
    public List<PersonView> people(){return persons.values().stream().map(p->new PersonView(p.request.id,p.request.from,p.request.to,p.car,p.status,p.request.issuedTick,p.boardTick,p.arrivedTick,p.request.owner)).toList();}
    public List<CarView> cars(){return cars.stream().map(c->new CarView(c.id,c.floor,c.direction,c.phase,c.capacity,occupied(c),reserved(c),nextStop(c),c.action!=null,c.enabled)).toList();}
    public List<Action> awaiting(){return cars.stream().map(c->c.action).filter(Objects::nonNull).toList();}
    public void call(long id,int origin,int destination,String owner){
        if(persons.containsKey(id)){
            Person old=persons.get(id);
            if(old.request.from!=origin||old.request.to!=destination||!old.request.owner.equals(owner))
                throw new IllegalStateException("same PersonId, different request");
            return; // idempotent replay
        }
        if(origin<0||origin>=floors||destination<0||destination>=floors||origin==destination||owner==null)
            throw new IllegalArgumentException("invalid request");
        persons.put(id,new Person(new Request(id,origin,destination,tick,owner)));
        record("REQUEST",id+":"+origin+">"+destination+":"+owner);
    }
    /** PoC-proven cancel window: waiting or reserved, but NEVER during boarding
     * or inside the moving cabin. Releases the exact car reservation without
     * impacting any other rider's pickups or destinations.
     */
    public boolean cancelWaiting(long personId,String owner){
        Person p=persons.get(personId);
        if(p==null||!p.request.owner.equals(owner)||
           !(p.status==Status.WAITING||p.status==Status.RESERVED))return false;
        if(p.status==Status.RESERVED){
            Car car=cars.get(p.car);
            car.reservedCount--;
            boolean stillNeeded=false;
            for(Person other:persons.values())if(other!=p&&other.car==car.id&&
                ((other.request.from==p.request.from&&
                    (other.status==Status.RESERVED||other.status==Status.BOARDING))||
                 (other.request.to==p.request.from&&
                    (other.status==Status.ONBOARD||other.status==Status.ALIGHTING)))){
                stillNeeded=true;break;
            }
            if(!stillNeeded)car.stops.remove(p.request.from);
            p.car=-1;
        }
        p.status=Status.CANCELLED;
        record("PLAYER_CANCEL",personId+":"+owner);
        assertInvariants();return true;
    }
    public PersonView person(long id){
        Person p=persons.get(id);
        return p==null?null:new PersonView(p.request.id,p.request.from,p.request.to,p.car,
            p.status,p.request.issuedTick,p.boardTick,p.arrivedTick,p.request.owner);
    }
    /** Disabling a stop rejects new service there; existing trips must be handled by the caller via a safe reroute/maintenance plan. */
    public boolean disableStop(int floor){
        if(floor<0||floor>=floors)return false;
        for(Person p:persons.values())if(p.status!=Status.ARRIVED&&p.status!=Status.CANCELLED&&
            (p.request.from==floor||p.request.to==floor))return false;
        blockedStops.add(floor);record("STOP_DISABLED",Integer.toString(floor));return true;
    }
    public void enableStop(int floor){blockedStops.remove(floor);record("STOP_ENABLED",Integer.toString(floor));}
    public boolean availableStop(int floor){return !blockedStops.contains(floor);}
    public boolean setCarEnabled(int id,boolean enabled){
        Car c=cars.get(id);
        if(!enabled&&(c.action!=null||occupied(c)>0||reserved(c)>0||c.phase!=Phase.IDLE))return false;
        c.enabled=enabled;record("CAR_ENABLED",id+":"+enabled);return true;
    }
    private int occupied(Car c){return c.onboardCount;}
    private int reserved(Car c){return c.reservedCount;}
    private int nextStop(Car c){
        if(c.stops.isEmpty())return -1;
        if(c.stops.contains(c.floor))return c.floor;
        Integer f=c.direction>0?c.stops.ceiling(c.floor):c.direction<0?c.stops.floor(c.floor):null;
        if(f!=null)return f;
        return c.stops.first();
    }
    private void record(String type,String data){if(events.size()>50000)events.remove(0);events.add(new Event(tick,type,data));}
    private Action command(Car c,ActionType type,int to,List<Long> ids){
        Action a=new Action(nextAction++,type,c.id,c.floor,to,ids,tick);
        c.action=a;record("INTENT",a.id+":"+type+":"+c.id+":"+c.floor+":"+to+":"+ids);
        return a;
    }
    private boolean onRoute(Car c,Person p){
        if(!c.enabled||c.phase==Phase.SUSPENDED)return false;
        int d=p.request.direction();
        if(c.direction==0)return true;
        if(c.direction!=d||d*(p.request.from-c.floor)<0)return false;
        if(c.action!=null&&c.action.type==ActionType.TRAVEL_FLOOR&&c.action.to==p.request.from)return false; // commitment fence
        // Once a moving cabin has passed the floor-commit boundary, a newly
        // appearing passenger at that SAME floor cannot retroactively require
        // a dock. The world projection may still be in the direction lane.
        if(c.phase==Phase.MOVING&&c.action==null&&c.floor==p.request.from&&
            !c.stops.contains(c.floor))return false;
        return true;
    }
    private int score(Car c,Person p){
        if(!onRoute(c,p)||occupied(c)+reserved(c)>=c.capacity)return Integer.MAX_VALUE;
        int score=Math.abs(c.floor-p.request.from)*8;
        if(c.direction!=0)score+=3;
        if(c.phase==Phase.IDLE)score-=8;
        score+=reserved(c)*5;
        return score;
    }
    private void assign(){
        // Deterministic FIFO with starvation-friendly oldest-first and bounded operations.
        for(Person p:persons.values()){
            if(p.status!=Status.WAITING||blockedStops.contains(p.request.from)||blockedStops.contains(p.request.to))continue;
            Car best=null;int min=Integer.MAX_VALUE;
            for(Car c:cars){int cost=score(c,p);if(cost<min){best=c;min=cost;}}
            if(best==null||min==Integer.MAX_VALUE)continue;
            boolean inFlight=best.phase==Phase.MOVING&&occupied(best)>0;
            p.status=Status.RESERVED;p.car=best.id;best.reservedCount++;
            if(best.direction==0)best.direction=p.request.from==best.floor?p.request.direction():Integer.compare(p.request.from,best.floor);
            best.stops.add(p.request.from);
            totalAssignments++;
            if(inFlight){totalAdaptiveAssignments++;record("ADAPTIVE_ASSIGNMENT",p.request.id+":"+best.id+":"+p.request.from+">"+p.request.to);}
            record("ASSIGN",p.request.id+":"+best.id);
        }
    }
    private int selectNext(Car c){
        if(c.stops.isEmpty())return -1;
        if(c.stops.contains(c.floor))return c.floor;
        Integer target=c.direction>0?c.stops.ceiling(c.floor):c.direction<0?c.stops.floor(c.floor):null;
        if(target!=null)return target;
        if(c.direction!=0){c.direction=-c.direction;record("REVERSE",Integer.toString(c.id));}
        target=c.direction>0?c.stops.ceiling(c.floor):c.direction<0?c.stops.floor(c.floor):null;
        if(target==null)target=c.stops.first();
        return target;
    }
    /** Domain time moves only once per server simulation tick, regardless of render activity. */
    public List<Action> tick(){
        tick++;
        assign();
        ArrayList<Action> issued=new ArrayList<>();
        for(Car c:cars){
            if(!c.enabled||c.action!=null)continue;
            int next=selectNext(c);
            if(next<0){c.phase=Phase.IDLE;c.direction=0;continue;}
            if(next!=c.floor){
                c.phase=Phase.MOVING;
                int step=Integer.compare(next,c.floor);
                c.direction=step;
                issued.add(command(c,ActionType.TRAVEL_FLOOR,c.floor+step,List.of()));
            }else if(c.phase!=Phase.DOORS_OPENING&&c.phase!=Phase.ALIGHTING&&c.phase!=Phase.BOARDING&&c.phase!=Phase.DOORS_CLOSING){
                c.phase=Phase.DOORS_OPENING;
                issued.add(command(c,ActionType.OPEN_DOORS,c.floor,List.of()));
            }else if(c.phase==Phase.ALIGHTING){
                var list=persons.values().stream().filter(p->p.car==c.id&&p.status==Status.ONBOARD&&p.request.to==c.floor).map(p->p.request.id).toList();
                if(list.isEmpty()){c.phase=Phase.BOARDING;}
                else {list.forEach(id->persons.get(id).status=Status.ALIGHTING);issued.add(command(c,ActionType.ALIGHT_GROUP,c.floor,list));}
            }else if(c.phase==Phase.BOARDING){
                int room=c.capacity-occupied(c);
                var list=new ArrayList<Long>();
                for(Person p:persons.values())if(p.car==c.id&&p.status==Status.RESERVED&&p.request.from==c.floor&&list.size()<room)list.add(p.request.id);
                if(list.isEmpty()){c.phase=Phase.DOORS_CLOSING;issued.add(command(c,ActionType.CLOSE_DOORS,c.floor,List.of()));}
                else {list.forEach(id->persons.get(id).status=Status.BOARDING);issued.add(command(c,ActionType.BOARD_GROUP,c.floor,list));}
            }
        }
        if(issued.isEmpty()&&cars.stream().anyMatch(c->c.action!=null))stagnantTicks++;else stagnantTicks=0;
        assertInvariants();return issued;
    }
    /** Only the matching action owner can commit a physical side effect; duplicate acknowledgement is harmless. */
    public boolean acknowledge(long actionId,boolean success,String reason){
        Car c=null;for(Car x:cars)if(x.action!=null&&x.action.id==actionId){c=x;break;}
        if(c==null)return false;
        Action a=c.action;
        if(!success){record("BLOCKED",a.id+":"+reason);return false;}
        switch(a.type){
            case TRAVEL_FLOOR -> {c.floor=a.to;totalMoves++;}
            case OPEN_DOORS -> {c.phase=Phase.ALIGHTING;totalStops++;totalDoors++;record("STOP",c.id+":"+c.floor);}
            case ALIGHT_GROUP -> {
                for(long id:a.people){Person p=persons.get(id);if(p==null||p.car!=c.id||p.request.to!=c.floor||p.status!=Status.ALIGHTING)throw new IllegalStateException("alight ownership");p.status=Status.ARRIVED;p.arrivedTick=tick;c.onboardCount--;record("ALIGHT",id+":"+c.floor);}
                c.phase=Phase.BOARDING;
            }
            case BOARD_GROUP -> {
                for(long id:a.people){Person p=persons.get(id);if(p==null||p.car!=c.id||p.request.from!=c.floor||p.status!=Status.BOARDING)throw new IllegalStateException("board ownership");p.status=Status.ONBOARD;p.boardTick=tick;c.onboardCount++;c.reservedCount--;c.stops.add(p.request.to);maxWait=Math.max(maxWait,tick-p.request.issuedTick);record("BOARD",id+":"+c.floor);}
                maxOccupancy=Math.max(maxOccupancy,occupied(c));
            }
            case CLOSE_DOORS -> {
                c.stops.remove(c.floor);c.phase=Phase.IDLE;
                // A request can be released while the doors are open. Do not erase its pickup stop.
                for(Person p:persons.values())if(p.car==c.id&&p.status==Status.RESERVED&&p.request.from==c.floor){c.stops.add(c.floor);break;}
            }
        }
        c.action=null;record("ACK",a.id+":"+a.type);assertInvariants();return true;
    }
    public void assertInvariants(){
        for(Car c:cars){
            if(c.floor<0||c.floor>=floors||occupied(c)>c.capacity||occupied(c)<0||reserved(c)<0)throw new IllegalStateException("car capacity/position");
            if(c.action!=null&&c.action.carId!=c.id)throw new IllegalStateException("alien command");
        }
        for(Person p:persons.values()){
            if((p.status==Status.ONBOARD||p.status==Status.ALIGHTING||p.status==Status.BOARDING||p.status==Status.RESERVED)&&p.car<0)
                throw new IllegalStateException("rider has no owner");
            if(p.status==Status.ARRIVED&&p.arrivedTick<0)throw new IllegalStateException("arrival not committed");
        }
    }
    /** Stable logical digest (no world coordinates, rendering IDs, client FPS or wall-clock). */
    public String digest(){
        StringBuilder b=new StringBuilder("T=").append(tick).append(";A=").append(nextAction).append(';');
        for(Car c:cars)b.append("C").append(c.id).append(':').append(c.floor).append(':').append(c.direction).append(':').append(c.phase).append(':').append(c.stops).append(':').append(c.action==null?"-":c.action.id).append(';');
        for(Person p:persons.values())b.append("P").append(p.request.id).append(':').append(p.status).append(':').append(p.car).append(':').append(p.boardTick).append(':').append(p.arrivedTick).append(';');
        return b.toString();
    }

    /** Pure domain checkpoint; caller must durably journal and reconcile physical world separately. */
    public String checkpoint(){
        StringBuilder out=new StringBuilder();
        out.append("V1|").append(floors).append('|').append(tick).append('|').append(nextAction).append('|')
           .append(totalMoves).append('|').append(totalStops).append('|').append(totalDoors).append('|')
           .append(totalAssignments).append('|').append(totalAdaptiveAssignments).append('|')
           .append(maxWait).append('|').append(maxOccupancy).append('\n');
        for(Car c:cars){
            out.append("C|").append(c.id).append('|').append(c.floor).append('|').append(c.capacity).append('|')
                .append(c.direction).append('|').append(c.phase).append('|').append(c.enabled).append('|')
                .append(c.stops.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","))).append('|');
            if(c.action!=null){Action a=c.action;out.append(a.id).append(',').append(a.type).append(',').append(a.from).append(',')
                .append(a.to).append(',').append(a.issuedTick).append(',')
                .append(a.people.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(";")));}
            out.append('\n');
        }
        for(Person p:persons.values())out.append("P|").append(p.request.id).append('|').append(p.request.from).append('|')
            .append(p.request.to).append('|').append(p.request.issuedTick).append('|')
            .append(java.util.Base64.getUrlEncoder().encodeToString(p.request.owner.getBytes(java.nio.charset.StandardCharsets.UTF_8))).append('|')
            .append(p.status).append('|').append(p.car).append('|').append(p.boardTick).append('|').append(p.arrivedTick).append('\n');
        for(int f:blockedStops)out.append("D|").append(f).append('\n');
        return out.toString();
    }
    public static LiftKernel restore(String checkpoint){
        if(checkpoint==null||checkpoint.length()>100_000_000)throw new IllegalArgumentException("checkpoint bounds");
        String[] lines=checkpoint.split("\\n");
        if(lines.length<2)throw new IllegalArgumentException("empty checkpoint");
        String[] head=lines[0].split("\\|",-1);
        if(head.length!=11||!head[0].equals("V1"))throw new IllegalArgumentException("checkpoint version");
        int nCars=0;for(String line:lines)if(line.startsWith("C|"))nCars++;
        int[] initial=new int[nCars];int[] capacities=new int[nCars];
        for(String line:lines)if(line.startsWith("C|")){
            String[] f=line.split("\\|",-1);int id=Integer.parseInt(f[1]);
            if(id<0||id>=nCars||capacities[id]!=0)throw new IllegalArgumentException("duplicate car");
            initial[id]=Integer.parseInt(f[2]);capacities[id]=Integer.parseInt(f[3]);
        }
        // Constructor accepts one capacity; restore individual car capacities are verified equal.
        if(nCars==0)throw new IllegalArgumentException("no cars");
        for(int capacity:capacities)if(capacity!=capacities[0])throw new IllegalArgumentException("mixed capacity unsupported");
        LiftKernel s=new LiftKernel(Integer.parseInt(head[1]),initial,capacities[0]);
        s.tick=Long.parseLong(head[2]);s.nextAction=Long.parseLong(head[3]);
        s.totalMoves=Long.parseLong(head[4]);s.totalStops=Long.parseLong(head[5]);s.totalDoors=Long.parseLong(head[6]);
        s.totalAssignments=Long.parseLong(head[7]);s.totalAdaptiveAssignments=Long.parseLong(head[8]);
        s.maxWait=Long.parseLong(head[9]);s.maxOccupancy=Integer.parseInt(head[10]);
        for(String line:lines){
            if(line.startsWith("C|")){
                String[] f=line.split("\\|",-1);Car c=s.cars.get(Integer.parseInt(f[1]));
                c.direction=Integer.parseInt(f[4]);c.phase=Phase.valueOf(f[5]);c.enabled=Boolean.parseBoolean(f[6]);
                if(!f[7].isEmpty())for(String st:f[7].split(","))c.stops.add(Integer.parseInt(st));
                if(f.length>8&&!f[8].isEmpty()){
                    String[] a=f[8].split(",",-1);List<Long> ids=new ArrayList<>();
                    if(a.length>5&&!a[5].isEmpty())for(String id:a[5].split(";"))ids.add(Long.parseLong(id));
                    c.action=new Action(Long.parseLong(a[0]),ActionType.valueOf(a[1]),c.id,
                        Integer.parseInt(a[2]),Integer.parseInt(a[3]),ids,Long.parseLong(a[4]));
                }
            }else if(line.startsWith("P|")){
                String[] f=line.split("\\|",-1);
                String owner=new String(java.util.Base64.getUrlDecoder().decode(f[5]),java.nio.charset.StandardCharsets.UTF_8);
                Request r=new Request(Long.parseLong(f[1]),Integer.parseInt(f[2]),Integer.parseInt(f[3]),Long.parseLong(f[4]),owner);
                if(s.persons.containsKey(r.id))throw new IllegalArgumentException("duplicate person");
                Person p=new Person(r);p.status=Status.valueOf(f[6]);p.car=Integer.parseInt(f[7]);
                p.boardTick=Long.parseLong(f[8]);p.arrivedTick=Long.parseLong(f[9]);s.persons.put(r.id,p);
            }else if(line.startsWith("D|"))s.blockedStops.add(Integer.parseInt(line.substring(2)));
        }
        for(Person p:s.persons.values())if(p.car>=0){
            Car c=s.cars.get(p.car);
            if(p.status==Status.ONBOARD||p.status==Status.ALIGHTING)c.onboardCount++;
            if(p.status==Status.RESERVED||p.status==Status.BOARDING)c.reservedCount++;
        }
        s.assertInvariants();return s;
    }

}
