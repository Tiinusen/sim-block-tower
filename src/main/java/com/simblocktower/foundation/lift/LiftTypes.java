package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.core.Ids.TowerId;
import java.util.*;

/** Logical lift configuration and state. No defaults for production geometry, speed or capacity. */
public final class LiftTypes {
    private LiftTypes(){}
    public enum Profile { STANDARD, SERVICE, EXPRESS }
    public enum Direction { UP, DOWN, NONE;
        public static Direction between(int a,int b){return a<b?UP:a>b?DOWN:NONE;}
    }
    public enum Phase { IDLE, MOVING, OPENING, ALIGHT, BOARD, CLOSING, PARKING, DORMANT, RESTORING }
    public enum TicketState { WAITING, OFFERED, RIDING }
    public enum Proof { DENIED, PHYSICAL, OFFSCREEN }
    public record Station(UUID node,int height){public Station{Objects.requireNonNull(node);}}
    public record Service(UUID id,TowerId tower,Profile profile,int capacity,long ticksPerBlock,long boardingWindowTicks,List<Station> stations){
        public Service {
            Objects.requireNonNull(id);Objects.requireNonNull(tower);Objects.requireNonNull(profile);
            stations=List.copyOf(stations);
            if(capacity<1||capacity>64||ticksPerBlock<1||boardingWindowTicks<1||stations.size()<2||stations.size()>128)throw new IllegalArgumentException("service limits");
            var ids=new HashSet<UUID>();int prior=0;boolean first=true;
            for(var station:stations){if(!ids.add(station.node())||!first&&station.height()<=prior)throw new IllegalArgumentException("ordered distinct stops");first=false;prior=station.height();}
        }
        public Station station(UUID id){return stations.stream().filter(s->s.node().equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("unregistered stop"));}
        public Direction direction(UUID from,UUID to){return Direction.between(station(from).height(),station(to).height());}
    }
    public record Car(UUID id,UUID service,UUID station,UUID target,Direction direction,Phase phase,long revision,long due,UUID parkingFor){
        public Car{Objects.requireNonNull(id);Objects.requireNonNull(service);Objects.requireNonNull(station);Objects.requireNonNull(direction);Objects.requireNonNull(phase);if(revision<1||due<0||(phase==Phase.MOVING)!=(target!=null))throw new IllegalArgumentException("car state");if((phase==Phase.PARKING)!=(parkingFor!=null)||id.equals(parkingFor))throw new IllegalArgumentException("parking demand identity");}
        public Car(UUID id,UUID service,UUID station,UUID target,Direction direction,Phase phase,long revision,long due){this(id,service,station,target,direction,phase,revision,due,null);}
    }
    public enum PassengerKind { NPC, PLAYER }
    /** NPC identity derives from active trip/leg; player identity from server UUID and original FIFO order. No terminal history. */
    public record Ticket(UUID person,long trip,int leg,UUID service,UUID from,UUID to,long order,TicketState state,UUID car,PassengerKind kind){
        public Ticket{Objects.requireNonNull(kind);Objects.requireNonNull(person);Objects.requireNonNull(service);Objects.requireNonNull(from);Objects.requireNonNull(to);Objects.requireNonNull(state);if(trip<1||leg<0||order<1||from.equals(to)||kind==PassengerKind.PLAYER&&(trip!=order||leg!=0))throw new IllegalArgumentException("ticket state");}
        public Ticket(UUID person,long trip,int leg,UUID service,UUID from,UUID to,long order,TicketState state,UUID car){this(person,trip,leg,service,from,to,order,state,car,PassengerKind.NPC);}
        public boolean player(){return kind==PassengerKind.PLAYER;}
        public Ticket(UUID person,long trip,int leg,UUID service,UUID from,UUID to,long order,TicketState state){this(person,trip,leg,service,from,to,order,state,null);}
        public Ticket withState(TicketState s){return new Ticket(person,trip,leg,service,from,to,order,s,s==TicketState.WAITING?null:car,kind);}
        public Ticket offerTo(UUID cabin){return new Ticket(person,trip,leg,service,from,to,order,TicketState.OFFERED,Objects.requireNonNull(cabin),kind);}
        public Ticket withCar(UUID cabin){return new Ticket(person,trip,leg,service,from,to,order,state,cabin,kind);}

    }
    public record Action(UUID car,long revision,UUID session,long observationEpoch,Phase phase){}
}
