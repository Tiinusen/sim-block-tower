import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.LiftTypes.TicketState;
import com.simblocktower.foundation.world.WorldMutationGateway;
import java.nio.file.*;import java.util.*;import java.util.regex.*;
/** Independent replay, equally applicable to exported native trace and model trace. */
public final class CapacityJournalAudit {
 static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
 static UUID id(String s){return UUID.fromString(s);}
 static Matcher match(String s,String regex){var m=Pattern.compile(regex).matcher(s);need(m.find(),"trace schema "+s);return m;}
 public static void main(String[] args)throws Exception{
  var j=Path.of(args[0]);var bodies=new HashMap<UUID,UUID>();var orders=new HashMap<UUID,Long>();var ranks=new HashMap<Integer,UUID>();var exit=new HashSet<UUID>();var egress=new HashSet<String>();var receipts=new LinkedHashSet<OperationId>();UUID player=null,save=null;OperationId blocked=null;long wait=-1,writes=-1;boolean resumed=false;int prior=-1;var posts=new ArrayList<Long>();
  for(String l:Files.readAllLines(Path.of(args[1]))){var f=l.split("\t",4);need(f.length==4,"trace row");var s=f[3];switch(f[2]){
   case "CAPACITY_PLAYER_INITIAL" -> {need(player==null,"duplicate player");player=id(match(s,"^entity=([0-9a-f-]{36});").group(1));}
   case "CAPACITY_BODY" -> {var m=match(s,"^person=([0-9a-f-]{36}); generation=1; entity=([0-9a-f-]{36});");need(bodies.putIfAbsent(id(m.group(1)),id(m.group(2)))==null,"duplicate NPC");}
   case "CAPACITY_READY" -> {var m=match(s,"^person=([0-9a-f-]{36}); order=(\\d+); rank=(\\d+); entity=([0-9a-f-]{36});");UUID p=id(m.group(1));need(Objects.equals(id(m.group(4)),p.equals(player)?player:bodies.get(p)),"queue body");need(orders.putIfAbsent(p,Long.parseLong(m.group(2)))==null&&ranks.putIfAbsent(Integer.parseInt(m.group(3)),p)==null,"duplicate queue");}
   case "CAPACITY_BLOCK" -> prior=Integer.parseInt(match(s,"priorSteps=(\\d+)$").group(1));
   case "CAPACITY_WAIT" -> {var m=match(s,"^op=([0-9a-f-]{36}); post=(\\d+); writes=(\\d+); riders=21$");need(blocked==null&&receipts.size()==prior,"unexpected blocked position");blocked=new OperationId(id(m.group(1)));wait=Long.parseLong(m.group(2));writes=Long.parseLong(m.group(3));}
   case "CAPACITY_UNBLOCK" -> {var m=match(s,"^op=([0-9a-f-]{36}); post=(\\d+); waitPosts=(\\d+); writes=(\\d+)$");need(blocked!=null&&blocked.value().equals(id(m.group(1)))&&Long.parseLong(m.group(4))==writes&&Long.parseLong(m.group(3))>=20&&Long.parseLong(m.group(2))-wait==Long.parseLong(m.group(3)),"blocked original/writes/timing");resumed=true;}
   case "CAPACITY_STEP" -> {var m=match(s,"^op=([0-9a-f-]{36}); .*; post=(\\d+)$");var op=new OperationId(id(m.group(1)));if(receipts.size()==prior)need(resumed&&op.equals(blocked),"wrong resumed step");need(receipts.add(op),"duplicate receipt");posts.add(Long.parseLong(m.group(2)));}
   case "CAPACITY_EXIT" -> {var m=match(s,"^person=([0-9a-f-]{36}); order=(\\d+); cell=(CellKey\\[[^\\]]+\\]); entity=([0-9a-f-]{36});");var p=id(m.group(1));need(Objects.equals(orders.get(p),Long.parseLong(m.group(2)))&&Objects.equals(id(m.group(4)),p.equals(player)?player:bodies.get(p))&&exit.add(p)&&egress.add(m.group(3)),"exit order/body/landing");}
  }}
  need(player!=null&&bodies.size()==21&&new HashSet<>(bodies.values()).size()==21&&orders.size()==22&&new HashSet<>(orders.values()).size()==22&&ranks.size()==22&&player.equals(ranks.get(0))&&exit.size()==21&&exit.contains(player)&&!exit.contains(ranks.get(21))&&receipts.size()==21&&resumed&&receipts.contains(blocked),"trace scope");for(int i=1;i<22;i++)need(orders.get(ranks.get(i))>orders.get(ranks.get(i-1)),"FIFO rank");
  var durableExit=new HashSet<UUID>();var allGroups=new HashSet<OperationId>();int playerExits=0;long last=0;
  try(var f=new FileJournal(j)){for(var t:f.readAll()){last=t.sequence();for(var e:t.events()){var v=e.fields();switch(e.kind()){
   case "save.bind.v1" -> save=id(v.getFirst());
   case "lift.ticket.exit.v1","lift.player.exit.v1" -> {var p=id(v.getFirst());need(durableExit.add(p),"duplicate durable exit");if(e.kind().equals("lift.player.exit.v1")){need(p.equals(player),"wrong player exit");playerExits++;}}
   case "lift.ticket.cancel.v1","lift.player.cancel.v1","lift.ticket.withdraw.v1" -> throw new AssertionError("cancel/withdraw instead of exit");
   case "cell.group.attempt.v1" -> allGroups.add(new OperationId(id(v.getFirst())));
  }}}}
  need(save!=null&&durableExit.equals(exit)&&playerExits==1,"durable exits");
  try(var root=new SimulationRoot(new FileJournal(j),java.util.random.RandomGenerator.getDefault(),save)){
    var over=ranks.get(21);var car=id("00005342-544d-3132-0000-000000000005");var target=id("00005342-544d-3132-0000-00000000000b");
    need(root.lifts.activeTickets()==1&&root.lifts.manifest(car).isEmpty()&&root.lifts.ticket(over).filter(t->t.state()==TicketState.WAITING&&t.order()==orders.get(over)).isPresent(),"overflow retained");
    for(var e:bodies.entrySet()){var p=root.people.require(e.getKey());need(p.body().generation()==1&&p.body().entity().equals(e.getValue()),"body changed");if(!e.getKey().equals(over))need(p.anchor().equals(target)&&root.trips.trip(p.id()).isEmpty(),"NPC destination");}
    for(var op:receipts)need(root.world.group(op).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent(),"carrier receipt "+op);
    var pending=allGroups.stream().filter(op->root.world.group(op).filter(g->g.phase()==WorldMutationGateway.Phase.VERIFIED).isEmpty()).toList();
    System.out.println("CAPACITY_JOURNAL_REPLAY_PASS sequence="+last+" bodies="+bodies.size()+" arrivals="+exit.size()+" unique_landings="+egress.size()+" originals="+receipts.size()+" overflow=1 resumed="+blocked+" total_groups="+allGroups.size()+" other_pending="+pending+" posts="+posts);
  }
 }
}
