import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.construction.ScaffoldSupportRegistry.State;
import com.simblocktower.foundation.world.WorldMutationGateway;
import java.nio.file.*;import java.util.*;
/** Independent replay of copied model journal; no model world observations inferred. */
public final class SharedFloorJournalAudit {
 static UUID id(long v){return new UUID(5300,v);}static UUID id(String s){return UUID.fromString(s);}static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var j=Path.of(args[0]);UUID save=null,first=null;long seq=0;boolean permanentWithBoth=false;var supportIds=new HashSet<UUID>();var users=new HashMap<UUID,Map<UUID,String>>();var ops=new LinkedHashMap<OperationId,List<String>>();var byCell=new HashMap<Integer,List<String>>();
  try(var f=new FileJournal(j)){for(var t:f.readAll()){seq=t.sequence();for(var e:t.events()){var v=e.fields();switch(e.kind()){
    case "save.bind.v1" -> save=id(v.getFirst());
    case "scaffold.register.v1" -> {var u=id(v.get(0));need(supportIds.add(u),"duplicate support");users.put(u,new HashMap<>());if(v.get(3).equals("2003")){need(first==null,"duplicate first support");first=u;}}
    case "scaffold.join.v1" -> need(users.get(id(v.get(0))).putIfAbsent(id(v.get(1)),v.get(2))==null,"duplicate join");
    case "scaffold.release.v1" -> need(users.get(id(v.get(0))).remove(id(v.get(1)),v.get(2)),"release original generation");
    case "scaffold.phase.v1" -> {if(id(v.get(0)).equals(first)&&v.get(1).equals("PERMANENT")){need(!permanentWithBoth&&users.get(first).keySet().equals(Set.of(id(601),id(602))),"permanent with both original users");permanentWithBoth=true;}}
    case "cell.stage.v1" -> {if(v.get(4).equals("68")&&v.get(5).equals("2022")){int x=Integer.parseInt(v.get(3));if(x>=2003&&x<=2007){need(ops.putIfAbsent(new OperationId(id(v.get(0))),List.copyOf(v))==null,"duplicate operation");byCell.computeIfAbsent(x,k->new ArrayList<>()).add(v.get(7)+"->"+v.get(8));}}}
  }}}}
  need(save!=null&&supportIds.size()==5&&ops.size()==10&&permanentWithBoth&&users.values().stream().allMatch(Map::isEmpty),"shared handoff and release scope");for(int x=2003;x<=2007;x++)need(byCell.get(x).equals(List.of("air->scaffold",x==2003?"scaffold->stone":"scaffold->air")),"exact effects at "+x+": "+byCell);
  try(var root=new SimulationRoot(new FileJournal(j),java.util.random.RandomGenerator.getDefault(),save)){
    need(root.scaffolds.activeCount()==0,"no active supports");for(var s:supportIds)need(root.scaffolds.view(s).orElseThrow().state()==State.CLOSED,"support closed");for(var op:ops.keySet())need(root.world.operation(op).filter(o->o.phase()==WorldMutationGateway.Phase.VERIFIED).isPresent(),"verified operation "+op);
    var bodies=new HashSet<UUID>();long[] people={601,602,603},anchors={612,613,614};for(int i=0;i<people.length;i++){var p=root.people.require(id(people[i]));need(p.body().generation()==1&&bodies.add(p.body().entity())&&p.anchor().equals(id(anchors[i]))&&root.trips.trip(p.id()).isEmpty()&&root.worksites.mandate(p.id()).isEmpty(),"original body and final anchor/clearance");}
    for(int x=2003;x<=2007;x++){var c=new CellKey("minecraft:overworld",x,68,2022);need(root.world.cellState(c).filter(s->!s.quarantined()&&s.expected().equals(c.x()==2003?"stone":"air")).isPresent()&&!root.resources.fenced(c)&&root.world.activeOperation(c).isEmpty(),"final floor/fence");}
    System.out.println("SHARED_FLOOR_JOURNAL_REPLAY_PASS sequence="+seq+" supports=5 effects=10 permanentOriginal="+first+" bothOriginalUsesAtHandoff=true finalBodies=3 pendingSupports=0 pendingMandates=0");
  }
 }
}
