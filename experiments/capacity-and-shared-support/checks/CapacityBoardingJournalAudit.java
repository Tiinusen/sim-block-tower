import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.world.WorldMutationGateway;
import com.simblocktower.foundation.person.PersonRegistry.BodyState;
import java.nio.file.*;import java.util.*;
/** Independent exact native failure audit; only reads original via disposable replay copy. */
public final class CapacityBoardingJournalAudit {
 static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var j=Path.of(args[0]);var original=Files.readAllBytes(j);var cells=new LinkedHashSet<CellKey>();var counts=new TreeMap<String,Integer>();UUID save=null;long seq=0;var people=new LinkedHashSet<UUID>();var groups=new LinkedHashSet<OperationId>();var offers=new HashMap<UUID,Long>();int prematureReturn=0;List<String> seal=null;var clocks=new ArrayList<String>();
  try(var f=new FileJournal(j)){for(var t:f.readAll()){seq=t.sequence();for(var e:t.events()){counts.merge(e.kind(),1,Integer::sum);var v=e.fields();switch(e.kind()){
    case "save.bind.v1" -> save=UUID.fromString(v.getFirst());
    case "cell.claim.v1" -> need(cells.add(new CellKey(v.get(0),Integer.parseInt(v.get(1)),Integer.parseInt(v.get(2)),Integer.parseInt(v.get(3)))),"duplicate claim");
    case "person.create.v1" -> need(people.add(UUID.fromString(v.getFirst())),"duplicate person");
    case "cell.group.attempt.v1" -> groups.add(new OperationId(UUID.fromString(v.getFirst())));
    case "save.world.seal.v1" -> seal=List.copyOf(v);
    case "calendar.cursor.v1" -> {if(seq<=190)clocks.add(seq+":"+v);}
    case "lift.car.step.v1" -> {if(seq<=190)clocks.add(seq+":"+v.get(5)+" due="+v.get(7));}
    case "lift.ticket.state.v1" -> {if(seq==181&&v.get(7).equals("OFFERED"))offers.put(UUID.fromString(v.getFirst()),Long.parseLong(v.get(6)));if(seq==184&&v.get(7).equals("WAITING")&&Objects.equals(offers.get(UUID.fromString(v.getFirst())),Long.parseLong(v.get(6))))prematureReturn++;}
  }}}}
  need(save!=null&&seq==237&&people.size()==21&&cells.size()==1673&&groups.size()==4,"exact observed journal prefix");
  need(seal!=null&&seal.get(0).equals(save.toString())&&seal.get(2).equals("237")&&offers.size()==21&&prematureReturn==21,"seal and original first offer/return");
  need(counts.keySet().stream().noneMatch(k->k.startsWith("lift.player.exit.")||k.startsWith("lift.ticket.exit.")||k.startsWith("lift.ticket.cancel.")),"no exits or cancellations");
  var car=UUID.fromString("00005342-544d-3132-0000-000000000005");var lower=UUID.fromString("00005342-544d-3132-0000-00000000000a");var upper=UUID.fromString("00005342-544d-3132-0000-00000000000b");var player=UUID.fromString(args[1]);
  try(var r=new SimulationRoot(new FileJournal(j),java.util.random.RandomGenerator.getDefault(),save)){
    need(r.people.size()==21&&r.lifts.activeTickets()==22&&r.lifts.manifest(car).size()==9,"21 active originals, 9 riding, 13 waiting");
    need(r.lifts.ticket(player).filter(t->t.player()&&t.state()==TicketState.RIDING&&t.order()==1&&t.car().equals(car)&&t.from().equals(lower)&&t.to().equals(upper)).isPresent(),"original player ticket");
    need(r.lifts.car(car).filter(c->c.phase()==Phase.MOVING&&c.station().equals(lower)&&c.target().equals(upper)&&c.revision()==33).isPresent(),"logical moving only");
    int writes=0;for(var op:groups){var g=r.world.group(op).orElseThrow();need(g.phase()==WorldMutationGateway.Phase.VERIFIED&&g.intent().command().equals("station-door-v1"),"verified door group only");writes+=g.intent().cells().stream().filter(c->c.changes()).count();}need(writes==16,"16 door writes");
    var bodies=new ArrayList<String>();var entityIds=new HashSet<UUID>();int queued=0,riding=0;var orders=new HashSet<Long>();orders.add(1L);
    for(var id:people){var p=r.people.require(id);need(p.body().state()==BodyState.ACTIVE&&p.body().generation()==1&&entityIds.add(p.body().entity()),"exact unique installed original");need(!r.people.authorizes(id,p.body().entity(),1),"replay alone is not session authority");
      var ticket=r.lifts.ticket(id).orElseThrow();need(!ticket.player()&&orders.add(ticket.order())&&ticket.from().equals(lower)&&ticket.to().equals(upper),"original ticket");if(ticket.state()==TicketState.WAITING){need(ticket.car()==null,"waiting custody");queued++;}else{need(ticket.state()==TicketState.RIDING&&ticket.car().equals(car),"riding custody");riding++;}
      need(r.trips.trip(id).filter(t->t.serial()==1&&t.destination().equals(upper)).isPresent(),"original trip");bodies.add(id+"\t"+p.body().entity()+"\t"+p.body().generation()+"\t"+ticket.state()+"\t"+ticket.order());}
    need(queued==13&&riding==8&&orders.size()==22,"eight NPCs riding, player riding, 13 NPC waiting");Files.write(Path.of(args[3]),bodies);
    var lines=new ArrayList<String>();for(var c:cells){var state=r.world.cellState(c).orElseThrow();need(!state.quarantined(),"unexpected quarantine");lines.add(c.x()+"\t"+c.y()+"\t"+c.z()+"\t"+state.expected());}Files.write(Path.of(args[2]),lines);
    System.out.println("NATIVE_ZI_BOARDING_JOURNAL_PASS sequence="+seq+" save="+save+" cells="+cells.size()+" door_groups=4 door_writes=16 carrier_steps=0 NPC_riding="+riding+" NPC_waiting="+queued+" player_riding=1 seal="+String.join(";",seal));
    System.out.println("STAGED_CLOCK_FIRST_OFFER_RETURN count="+prematureReturn+" chronology="+clocks);System.out.println("EVENT_COUNTS "+counts);
  }
  var after=Files.readAllBytes(j);need(after.length>=original.length&&Arrays.equals(original,Arrays.copyOf(after,original.length)),"original prefix altered by copy replay");
  try(var f=new FileJournal(j)){var frames=f.readAll();var boot=frames.getLast();need(boot.sequence()==seq+1&&boot.events().size()==1&&boot.events().getFirst().kind().equals("job.boot.v1"),"only ordinary boot frame appended to audit copy");}
  System.out.println("REPLAY_COPY_ONLY appended ordinary job.boot.v1; original prefix bytes preserved");
 }
}
