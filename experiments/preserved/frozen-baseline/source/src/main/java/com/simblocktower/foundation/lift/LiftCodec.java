package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.journal.Event;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import java.util.*;

/** Version-one durable event codec. No domain decisions. */
final class LiftCodec {
    private LiftCodec(){}
    static UUID uuid(List<String> f,int i){return UUID.fromString(f.get(i));}
    static Event terminal(String kind,Ticket t){return Event.of(kind,t.person(),t.trip(),t.leg(),t.to());}
    static Event ticketEvent(String kind,Ticket t){return t.player()?Event.of(kind,t.person(),t.trip(),t.leg(),t.service(),t.from(),t.to(),t.order(),t.state(),t.car()==null?"":t.car(),t.kind()):Event.of(kind,t.person(),t.trip(),t.leg(),t.service(),t.from(),t.to(),t.order(),t.state(),t.car()==null?"":t.car());}
    static Ticket decodeTicket(Event e){var f=e.fields();return new Ticket(uuid(f,0),Long.parseLong(f.get(1)),Integer.parseInt(f.get(2)),uuid(f,3),uuid(f,4),uuid(f,5),Long.parseLong(f.get(6)),TicketState.valueOf(f.get(7)),f.size()>8&&!f.get(8).isEmpty()?uuid(f,8):null,f.size()>9?PassengerKind.valueOf(f.get(9)):PassengerKind.NPC);}
    static Event serviceEvent(String kind,Service s){return Event.of(kind,s.id(),s.tower().value(),s.profile(),s.capacity(),s.ticksPerBlock(),s.boardingWindowTicks(),s.stations().stream().map(t->t.node()+","+t.height()).collect(java.util.stream.Collectors.joining(";")));}
    static Service decodeService(Event e){var f=e.fields();var stops=Arrays.stream(f.get(6).split(";")).map(x->{var a=x.split(",");return new Station(UUID.fromString(a[0]),Integer.parseInt(a[1]));}).toList();return new Service(uuid(f,0),new com.simblocktower.foundation.core.Ids.TowerId(uuid(f,1)),Profile.valueOf(f.get(2)),Integer.parseInt(f.get(3)),Long.parseLong(f.get(4)),Long.parseLong(f.get(5)),stops);}
    static Event carEvent(String kind,Car c){return Event.of(kind,c.id(),c.service(),c.station(),c.target()==null?"":c.target(),c.direction(),c.phase(),c.revision(),c.due(),c.parkingFor()==null?"":c.parkingFor());}
    static Car decodeCar(Event e){var f=e.fields();return new Car(uuid(f,0),uuid(f,1),uuid(f,2),f.get(3).isEmpty()?null:uuid(f,3),Direction.valueOf(f.get(4)),Phase.valueOf(f.get(5)),Long.parseLong(f.get(6)),Long.parseLong(f.get(7)),f.size()>8&&!f.get(8).isEmpty()?uuid(f,8):null);}
}
