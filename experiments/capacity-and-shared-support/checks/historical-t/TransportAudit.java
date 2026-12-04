import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.world.WorldMutationGateway;
import java.nio.file.*;import java.util.*;
public final class TransportAudit {
 static void need(boolean b,String s){if(!b)throw new AssertionError(s);}
 public static void main(String[] args)throws Exception{
  var person=UUID.fromString("00005342-544d-3132-0000-00000000000c");var body=UUID.fromString("b081643a-1679-490d-b767-74c48859ba15");var car=UUID.fromString("00005342-544d-3132-0000-000000000005");var save=UUID.fromString("a27344eb-fa8b-446d-ba9b-e68d127e1705");
  var counts=new TreeMap<String,Integer>();var attempts=new LinkedHashMap<UUID,String>();var verified=new LinkedHashSet<UUID>();var cells=new LinkedHashSet<CellKey>();int reserved=0,activated=0,tripSteps=0;long last=0;
  try(var f=new FileJournal(Path.of(args[0]))){for(var t:f.readAll()){last=t.sequence();for(var e:t.events()){counts.merge(e.kind(),1,Integer::sum);var v=e.fields();switch(e.kind()){
    case "person.update.v1" -> {if(v.getFirst().equals(person.toString())){System.out.println("PERSON "+last+" "+v);if(v.get(8).equals(body.toString())&&v.get(9).equals("RESERVED"))reserved++;if(v.get(8).equals(body.toString())&&v.get(9).equals("ACTIVE")&&v.get(10).equals("3"))activated++;}}
    case "trip.step.v1" -> {if(v.getFirst().equals(person.toString()))tripSteps++;}
    case "cell.claim.v1" -> {need(cells.add(new CellKey(v.get(0),Integer.parseInt(v.get(1)),Integer.parseInt(v.get(2)),Integer.parseInt(v.get(3)))),"duplicate claim");}
    case "cell.group.attempt.v1" -> {var id=UUID.fromString(v.getFirst());need(attempts.putIfAbsent(id,v.get(6))==null,"duplicate attempt");System.out.println("ATTEMPT\t"+id+"\t"+v.get(6));}
    case "cell.group.phase.v1" -> {var id=UUID.fromString(v.getFirst());need(attempts.containsKey(id)&&v.get(1).equals("VERIFIED")&&verified.add(id),"unverified/duplicate phase");}
  }}}}
  System.out.println("COUNTS "+counts+" last="+last+" reserved="+reserved+" activated="+activated+" tripSteps="+tripSteps+" groups="+attempts.size()+" cells="+cells.size());
  need(reserved==1&&activated==1&&attempts.size()==42&&attempts.keySet().equals(verified),"unexpected original counts");
  // Reopen a disposable copy using the actual production reducers; do not touch the exported original.
  Files.copy(Path.of(args[0]),Path.of(args[1]),StandardCopyOption.REPLACE_EXISTING);
  try(var root=new SimulationRoot(new FileJournal(Path.of(args[1])),new Random(1),save)){
    var p=root.people.require(person);var c=root.lifts.car(car).orElseThrow();System.out.println("FINAL_PERSON "+p);System.out.println("FINAL_CAR "+c);
    need(p.body().entity().equals(body)&&p.body().generation()==1&&p.body().state().name().equals("ACTIVE")&&p.anchor().toString().endsWith("00000000000a"),"final body");
    need(root.trips.trip(person).isEmpty()&&root.lifts.ticket(person).isEmpty()&&root.lifts.manifest(car).isEmpty()&&c.phase().name().equals("IDLE")&&c.station().equals(p.anchor()),"final trip/custody");
    for(var id:verified){var g=root.world.group(new OperationId(id)).orElseThrow();need(g.phase()==WorldMutationGateway.Phase.VERIFIED,"replay receipt");}
    for(var k:cells){var s=root.world.cellState(k).orElseThrow();need(!s.quarantined()&&root.world.activeOperation(k).isEmpty(),"remaining fence");System.out.println("CELL\t"+k.x()+"\t"+k.y()+"\t"+k.z()+"\t"+s.expected());}
  }
  System.out.println("JOURNAL_AND_REDUCERS_PASS");
 }
}
