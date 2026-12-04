import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.person.PersonRegistry.BodyState;
import java.nio.file.*;import java.util.*;
/** Independent raw frame scan and normal root replay on a disposable copy. Root startup may append its ordinary job boot frame. Native ZH failed before dispatch;
 * neither an intact terminal crash snapshot nor a valid save seal is inferred. */
public final class CapacityCrashJournalAudit {
 static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var j=Path.of(args[0]);var original=Files.readAllBytes(j);var cells=new LinkedHashSet<CellKey>();var counts=new TreeMap<String,Integer>();UUID save=null;long seq=0;var people=new LinkedHashSet<UUID>();
  try(var f=new FileJournal(j)){for(var t:f.readAll()){seq=t.sequence();for(var e:t.events()){counts.merge(e.kind(),1,Integer::sum);var v=e.fields();switch(e.kind()){
    case "save.bind.v1" -> save=UUID.fromString(v.getFirst());
    case "cell.claim.v1" -> {need(cells.add(new CellKey(v.get(0),Integer.parseInt(v.get(1)),Integer.parseInt(v.get(2)),Integer.parseInt(v.get(3)))),"duplicate claim");}
    case "person.create.v1" -> {need(people.add(UUID.fromString(v.getFirst())),"duplicate person");}
  }}}}
  need(save!=null&&seq==159&&people.size()==18&&cells.size()==1673,"exact observed journal prefix");
  need(counts.keySet().stream().noneMatch(k->k.startsWith("cell.group.")||k.startsWith("cell.attempt.")||k.startsWith("lift.player.exit.")||k.equals("save.world.seal.v1")),"no movement or final save seal");
  var car=UUID.fromString("00005342-544d-3132-0000-000000000005");var lower=UUID.fromString("00005342-544d-3132-0000-00000000000a");var upper=UUID.fromString("00005342-544d-3132-0000-00000000000b");var player=UUID.fromString(args[1]);
  try(var r=new SimulationRoot(new FileJournal(j),java.util.random.RandomGenerator.getDefault(),save)){
    need(r.people.size()==18&&r.lifts.activeTickets()==18&&r.lifts.manifest(car).isEmpty(),"18 active bindings; 17 waiting NPCs and one waiting player; no custody");
    need(r.lifts.ticket(player).filter(t->t.player()&&t.state()==TicketState.WAITING&&t.order()==1&&t.car()==null&&t.from().equals(lower)&&t.to().equals(upper)).isPresent(),"original player ticket");
    need(r.lifts.car(car).filter(c->c.phase()==Phase.IDLE&&c.station().equals(lower)&&c.revision()==1).isPresent(),"unchanged initial car");
    var bodies=new ArrayList<String>();var entityIds=new HashSet<UUID>();int queued=0;
    for(var id:people){var p=r.people.require(id);need(p.body().state()==BodyState.ACTIVE&&p.body().generation()==1&&entityIds.add(p.body().entity()),"exact unique installed original");need(!r.people.authorizes(id,p.body().entity(),1),"replay alone is not session authority");
      var ticket=r.lifts.ticket(id);if(ticket.isPresent()){need(ticket.get().state()==TicketState.WAITING&&!ticket.get().player()&&ticket.get().car()==null,"waiting only");queued++;}
      need(r.trips.trip(id).filter(t->t.serial()==1&&t.destination().equals(upper)).isPresent(),"original trip");bodies.add(id+"\t"+p.body().entity()+"\t"+p.body().generation()+"\t"+ticket.isPresent());}
    need(queued==17,"18th NPC trip started but no queue admission");Files.write(Path.of(args[3]),bodies);
    var lines=new ArrayList<String>();for(var c:cells){var state=r.world.cellState(c).orElseThrow();need(!state.quarantined()&&state.revision()==0,"initial cell unchanged");lines.add(c.x()+"\t"+c.y()+"\t"+c.z()+"\t"+state.expected());}Files.write(Path.of(args[2]),lines);
    System.out.println("NATIVE_ZH_CRASH_JOURNAL_PREFIX_PASS sequence="+seq+" save="+save+" cells="+cells.size()+" groups=0 people=18 NPC_waiting=17 player_waiting=1 car=IDLE finalSeal=ABSENT counts="+counts);
  }
  var after=Files.readAllBytes(j);need(after.length>=original.length&&Arrays.equals(original,Arrays.copyOf(after,original.length)),"original crash prefix altered by copy replay");
  try(var f=new FileJournal(j)){var frames=f.readAll();var boot=frames.getLast();need(boot.sequence()==seq+1&&boot.events().size()==1&&boot.events().getFirst().kind().equals("job.boot.v1"),"only ordinary boot frame appended to audit copy");}
  System.out.println("REPLAY_COPY_ONLY appended ordinary job.boot.v1; original prefix bytes preserved");
 }
}
