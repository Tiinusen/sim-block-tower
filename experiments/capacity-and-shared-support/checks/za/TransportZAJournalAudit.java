import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.LiftTypes.Phase;
import com.simblocktower.foundation.world.WorldMutationGateway;
import java.nio.file.*;import java.util.*;import java.util.regex.*;
public final class TransportZAJournalAudit {
 static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var j=Path.of(args[0]);var trace=Files.readAllLines(Path.of(args[1]));var cells=new LinkedHashSet<CellKey>();var groups=new LinkedHashSet<OperationId>();var counts=new TreeMap<String,Integer>();UUID save=null,session=null;long sealed=0,last=0;String digest=null;
  try(var f=new FileJournal(j)){for(var t:f.readAll()){last=t.sequence();for(var e:t.events()){counts.merge(e.kind(),1,Integer::sum);var v=e.fields();switch(e.kind()){
    case "save.bind.v1" -> save=UUID.fromString(v.getFirst());
    case "save.world.seal.v1" -> {session=UUID.fromString(v.get(1));sealed=Long.parseLong(v.get(2));digest=v.get(3);}
    case "cell.claim.v1" -> cells.add(new CellKey(v.get(0),Integer.parseInt(v.get(1)),Integer.parseInt(v.get(2)),Integer.parseInt(v.get(3))));
    case "cell.group.attempt.v1" -> groups.add(new OperationId(UUID.fromString(v.getFirst())));
  }}}}
  need(save!=null&&sealed==last,"save binding and terminal seal");
  var person=UUID.fromString("00005342-544d-3132-0000-00000000000c");var car=UUID.fromString("00005342-544d-3132-0000-000000000005");var second=UUID.fromString("00005342-544d-3132-0000-000000000006");var lower=UUID.fromString("00005342-544d-3132-0000-00000000000a");var upper=UUID.fromString("00005342-544d-3132-0000-00000000000b");
  var receipts=new LinkedHashSet<OperationId>();OperationId park=null,restore=null;
  for(var line:trace){var r=line.split("\t",4);if(r[2].equals("CARRIER_RECEIPT")||r[2].equals("PARK_VERIFIED")||r[2].equals("RESTORE_VERIFIED")){var m=Pattern.compile("op=([0-9a-f-]{36})").matcher(r[3]);need(m.find(),"receipt ID");var id=new OperationId(UUID.fromString(m.group(1)));if(r[2].equals("PARK_VERIFIED")){need(park==null,"duplicate park");park=id;}else if(r[2].equals("RESTORE_VERIFIED")){need(restore==null,"duplicate restore");restore=id;}else need(receipts.add(id),"duplicate receipt");}}
  need(receipts.size()==34&&park!=null&&restore!=null,"34 movement and one parking receipt");
  try(var root=new SimulationRoot(new FileJournal(j),java.util.random.RandomGenerator.getDefault(),save)){
    var p=root.people.require(person);need(p.body().generation()==1&&p.body().entity().toString().equals("844705b2-b04d-4d85-87d8-8a825bef61fa")&&p.anchor().equals(lower),"same original body at lower logical anchor");
    need(root.trips.trip(person).isEmpty()&&root.lifts.activeTickets()==1,"one original player ticket, no NPC trip");
    var player=UUID.fromString("380df991-f603-344c-a090-369bad2a924a");var t=root.lifts.ticket(player).orElseThrow();need(t.player()&&t.state()==com.simblocktower.foundation.lift.LiftTypes.TicketState.OFFERED&&t.car().equals(second),"original offered player custody retained");
    need(root.lifts.car(car).filter(c->c.phase()==Phase.IDLE&&c.station().equals(lower)).isPresent(),"primary idle at lower");
    need(root.lifts.car(second).filter(c->c.phase()==Phase.BOARD&&c.station().equals(upper)).isPresent()&&!root.lifts.envelope(second).isEmpty(),"same second restored at upper dock");
    need(root.scaffolds.activeCount()==0,"scaffold never started");
    for(var id:receipts)need(root.world.group(id).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED&&g.intent().subject().equals(car)).isPresent(),"carrier receipt "+id);
    need(root.world.group(park).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED&&g.intent().subject().equals(second)).isPresent(),"park receipt");
    need(root.world.group(restore).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED&&g.intent().subject().equals(second)).isPresent(),"restore receipt");
    for(var id:groups){var g=root.world.group(id).orElseThrow();need(g.phase()==WorldMutationGateway.Phase.VERIFIED,"nonverified group "+id);cells.addAll(g.intent().keys());}
    var lines=new ArrayList<String>();for(var c:cells){var state=root.world.cellState(c).orElseThrow();need(!state.quarantined(),"quarantine "+c);lines.add(c.x()+"\t"+c.y()+"\t"+c.z()+"\t"+state.expected());}Files.write(Path.of(args[2]),lines);
    System.out.println("NATIVE_ZA_PARTIAL_JOURNAL_PASS sequence="+last+" sealed="+sealed+" save="+save+" session="+session+" digest="+digest+" cells="+cells.size()+" groups="+groups.size()+" carrier=34 park=1 restore=1; NPC same body; original offered player ticket; second BOARD. counts="+counts);
  }
 }
}
