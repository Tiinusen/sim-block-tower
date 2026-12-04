import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.world.WorldMutationGateway;
import java.nio.file.*;import java.util.*;
/** Independent terminal replay on copy. Export expectations for raw saved-data audit. */
public final class CapacitySavedAudit {
 static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var j=Path.of(args[0]);byte[] prefix=Files.readAllBytes(j);var cells=new LinkedHashSet<CellKey>();var groups=new LinkedHashSet<OperationId>();var people=new LinkedHashSet<UUID>();var counts=new TreeMap<String,Integer>();UUID save=null;long seq=0;List<String> seal=null;var clocks=new ArrayList<Long>();
  try(var f=new FileJournal(j)){for(var t:f.readAll()){seq=t.sequence();for(var e:t.events()){counts.merge(e.kind(),1,Integer::sum);var v=e.fields();switch(e.kind()){
   case "save.bind.v1" -> save=UUID.fromString(v.getFirst());
   case "cell.claim.v1" -> need(cells.add(new CellKey(v.get(0),Integer.parseInt(v.get(1)),Integer.parseInt(v.get(2)),Integer.parseInt(v.get(3)))),"duplicate claim");
   case "person.create.v1" -> need(people.add(UUID.fromString(v.getFirst())),"duplicate person");
   case "cell.group.attempt.v1" -> groups.add(new OperationId(UUID.fromString(v.getFirst())));
   case "save.world.seal.v1" -> seal=List.copyOf(v);
   case "calendar.cursor.v1" -> clocks.add(seq);
  }}}}
  need(save!=null&&seal!=null&&people.size()==21&&cells.size()==1673,"original scope");need(seal.get(0).equals(save.toString())&&seal.get(2).equals(Long.toString(seq)),"seal");
  try(var root=new SimulationRoot(new FileJournal(j),java.util.random.RandomGenerator.getDefault(),save)){
    var bodies=new ArrayList<String>();var unique=new HashSet<UUID>();int waiting=0;for(var id:people){var p=root.people.require(id);need(p.body().generation()==1&&unique.add(p.body().entity()),"original body");var ticket=root.lifts.ticket(id);if(ticket.isPresent()){need(ticket.get().state()==TicketState.WAITING&&ticket.get().order()==22,"overflow ticket");waiting++;}else need(root.trips.trip(id).isEmpty(),"terminal trip");bodies.add(id+"\t"+p.body().entity()+"\t"+p.body().generation()+"\t"+(ticket.isPresent()?"WAITING":"ARRIVED"));}
    need(waiting==1&&root.lifts.activeTickets()==1,"one original overflow");Files.write(Path.of(args[2]),bodies);
    var lines=new ArrayList<String>();for(var c:cells){var s=root.world.cellState(c).orElseThrow();need(!s.quarantined(),"unexpected quarantine");lines.add(c.x()+"\t"+c.y()+"\t"+c.z()+"\t"+s.expected());}Files.write(Path.of(args[1]),lines);
    int verified=0,writes=0;for(var op:groups){var g=root.world.group(op).orElseThrow();if(g.phase()==WorldMutationGateway.Phase.VERIFIED){verified++;writes+=g.intent().cells().stream().filter(c->c.changes()).count();}else System.out.println("OTHER_GROUP "+op+" "+g.phase());}
    System.out.println("CAPACITY_SAVED_REPLAY_PASS sequence="+seq+" save="+save+" cells="+cells.size()+" bodies="+people.size()+" groups="+groups.size()+" verified="+verified+" writes="+writes+" seal="+String.join(";",seal));System.out.println("EVENT_COUNTS "+counts);
  }
  byte[] after=Files.readAllBytes(j);need(after.length>=prefix.length&&Arrays.equals(prefix,Arrays.copyOf(after,prefix.length)),"original prefix");
 }
}
