import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import java.nio.file.*;import java.util.*;
/** Independent read-only audit on a copy of the ZG timeout journal. No successful ride asserted. */
public final class CapacityTimeoutJournalAudit {
 static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var j=Path.of(args[0]);var cells=new LinkedHashSet<CellKey>();var counts=new TreeMap<String,Integer>();UUID save=null,session=null;long sealed=0,last=0;String digest=null;
  try(var f=new FileJournal(j)){for(var t:f.readAll()){last=t.sequence();for(var e:t.events()){counts.merge(e.kind(),1,Integer::sum);var v=e.fields();switch(e.kind()){
    case "save.bind.v1" -> save=UUID.fromString(v.getFirst());
    case "save.world.seal.v1" -> {session=UUID.fromString(v.get(1));sealed=Long.parseLong(v.get(2));digest=v.get(3);}
    case "cell.claim.v1" -> cells.add(new CellKey(v.get(0),Integer.parseInt(v.get(1)),Integer.parseInt(v.get(2)),Integer.parseInt(v.get(3))));
  }}}}
  need(save!=null&&sealed==last,"save binding and terminal seal");
  var car=UUID.fromString("00005342-544d-3132-0000-000000000005");var lower=UUID.fromString("00005342-544d-3132-0000-00000000000a");var upper=UUID.fromString("00005342-544d-3132-0000-00000000000b");var player=UUID.fromString(args[1]);
  need(counts.keySet().stream().noneMatch(k->k.startsWith("cell.group.")||k.startsWith("cell.attempt.")||k.startsWith("lift.player.exit.")),"no movement or exit operations");
  try(var root=new SimulationRoot(new FileJournal(j),java.util.random.RandomGenerator.getDefault(),save)){
    need(root.people.size()==0&&root.lifts.activeTickets()==1&&root.lifts.manifest(car).isEmpty(),"no NPC materialization; exactly one waiting player; no custody");
    need(root.lifts.ticket(player).filter(t->t.player()&&t.state()==TicketState.WAITING&&t.order()==1&&t.car()==null&&t.from().equals(lower)&&t.to().equals(upper)).isPresent(),"exact original waiting ticket");
    need(root.lifts.car(car).filter(c->c.phase()==Phase.IDLE&&c.station().equals(lower)&&c.revision()==1).isPresent(),"initial car unchanged");
    var lines=new ArrayList<String>();for(var c:cells){var state=root.world.cellState(c).orElseThrow();need(!state.quarantined(),"quarantine "+c);lines.add(c.x()+"\t"+c.y()+"\t"+c.z()+"\t"+state.expected());}Files.write(Path.of(args[2]),lines);
    System.out.println("NATIVE_ZG_TIMEOUT_JOURNAL_AUDIT_PASS sequence="+last+" sealed="+sealed+" save="+save+" session="+session+" digest="+digest+" cells="+cells.size()+" groups=0 people=0 player=WAITING car=IDLE counts="+counts);
  }
 }
}
