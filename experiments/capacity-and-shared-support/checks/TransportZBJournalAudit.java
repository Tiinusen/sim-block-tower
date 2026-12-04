import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.LiftTypes.Phase;
import com.simblocktower.foundation.world.WorldMutationGateway;
import java.nio.file.*;import java.util.*;import java.util.regex.*;
public final class TransportZBJournalAudit {
 static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var j=Path.of(args[0]);var log=Files.readString(Path.of(args[1]));var cells=new LinkedHashSet<CellKey>();var groups=new LinkedHashSet<OperationId>();var counts=new TreeMap<String,Integer>();UUID save=null,session=null;long sealed=0,last=0;String digest=null;
  var player=UUID.fromString("380df991-f603-344c-a090-369bad2a924a");var person=UUID.fromString("00005342-544d-3132-0000-00000000000c");var car=UUID.fromString("00005342-544d-3132-0000-000000000005");var second=UUID.fromString("00005342-544d-3132-0000-000000000006");var lower=UUID.fromString("00005342-544d-3132-0000-00000000000a");
  long exit=0;int playerExit=0;try(var f=new FileJournal(j)){for(var t:f.readAll()){last=t.sequence();for(var e:t.events()){counts.merge(e.kind(),1,Integer::sum);var v=e.fields();switch(e.kind()){
    case "save.bind.v1" -> save=UUID.fromString(v.getFirst());
    case "save.world.seal.v1" -> {session=UUID.fromString(v.get(1));sealed=Long.parseLong(v.get(2));digest=v.get(3);}
    case "cell.claim.v1" -> cells.add(new CellKey(v.get(0),Integer.parseInt(v.get(1)),Integer.parseInt(v.get(2)),Integer.parseInt(v.get(3))));
    case "cell.group.attempt.v1" -> groups.add(new OperationId(UUID.fromString(v.getFirst())));
    case "lift.player.exit.v1" -> {need(v.getFirst().equals(player.toString()),"wrong player");playerExit++;exit=t.sequence();System.out.println("PLAYER_EXIT_FRAME "+exit+" "+t.events());}
    case "lift.player.cancel.v1" -> throw new AssertionError("player cancellation");
  }}}}
  need(save!=null&&sealed==last&&playerExit==1,"save seal and one original exit");
  var writes=new LinkedHashSet<OperationId>();int npc=0,playerSteps=0;var m=Pattern.compile("SBT_CARRIER_STEP operation=([0-9a-f-]{36}) car=([0-9a-f-]{36}) revision=(\\d+).*?riders=\\[([^\\]]+)\\] result=APPLIED post=(\\d+)").matcher(log);
  while(m.find()){need(writes.add(new OperationId(UUID.fromString(m.group(1)))),"duplicate carrier");if(m.group(2).equals(car.toString())){need(m.group(4).startsWith(person.toString()),"wrong NPC");npc++;}else{need(m.group(2).equals(second.toString())&&m.group(4).equals(player+":"+player+":3:0"),"wrong player carrier");playerSteps++;}}
  need(npc==34&&playerSteps==13,"movement count");
  try(var root=new SimulationRoot(new FileJournal(j),java.util.random.RandomGenerator.getDefault(),save)){
    var p=root.people.require(person);need(p.body().generation()==1&&p.body().entity().toString().equals("a4651766-072d-4065-9741-071d31274357")&&p.anchor().equals(lower),"original NPC");
    need(root.trips.trip(person).isEmpty()&&root.lifts.activeTickets()==0,"no retained custody");
    need(root.lifts.car(car).filter(c->c.phase()==Phase.DORMANT&&c.station().equals(lower)).isPresent()&&root.lifts.envelope(car).isEmpty(),"primary parked");
    need(root.lifts.car(second).filter(c->c.phase()==Phase.IDLE&&c.station().equals(lower)).isPresent()&&!root.lifts.envelope(second).isEmpty(),"second at lower");
    need(root.scaffolds.activeCount()==0,"scaffold never started");
    for(var id:writes)need(root.world.group(id).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent(),"carrier receipt "+id);
    for(var id:groups){var g=root.world.group(id).orElseThrow();need(g.phase()==WorldMutationGateway.Phase.VERIFIED,"nonverified group "+id);cells.addAll(g.intent().keys());}
    var lines=new ArrayList<String>();for(var c:cells){var state=root.world.cellState(c).orElseThrow();need(!state.quarantined(),"quarantine "+c);lines.add(c.x()+"\t"+c.y()+"\t"+c.z()+"\t"+state.expected());}Files.write(Path.of(args[2]),lines);
    System.out.println("NATIVE_ZB_SCOPED_JOURNAL_PASS sequence="+last+" sealed="+sealed+" save="+save+" session="+session+" digest="+digest+" cells="+cells.size()+" groups="+groups.size()+" NPC=34 player=13; exit="+exit+"; zero custody; scaffold NOT_RUN. counts="+counts);
  }
 }
}
