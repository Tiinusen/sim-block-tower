import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.world.WorldMutationGateway;
import com.simblocktower.foundation.construction.ScaffoldSupportRegistry.State;
import com.simblocktower.foundation.construction.CellWorkDriver.*;
import java.nio.file.*;import java.util.*;
public final class ScaffoldZCJournalAudit {
 static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  var original=Path.of(args[0]);var j=Files.createTempFile("sbt-zc-audit-", ".journal");Files.copy(original,j,StandardCopyOption.REPLACE_EXISTING);try{var cells=new LinkedHashSet<CellKey>();var supports=new LinkedHashMap<UUID,CellKey>();var phases=new HashMap<UUID,List<String>>();var ops=new HashSet<OperationId>();var counts=new TreeMap<String,Integer>();UUID save=null,session=null;long sealed=0,last=0;String digest=null;
  var builder=UUID.fromString("00005342-544d-3132-0000-000000000029");var body=UUID.fromString("ad0aa940-a1be-4609-88d0-5ae460e4bee7");var dest=UUID.fromString("00005342-544d-3132-0000-00000000002c");
  try(var f=new FileJournal(j)){for(var t:f.readAll()){last=t.sequence();for(var e:t.events()){counts.merge(e.kind(),1,Integer::sum);var v=e.fields();switch(e.kind()){
    case "save.bind.v1" -> save=UUID.fromString(v.getFirst());
    case "save.world.seal.v1" -> {session=UUID.fromString(v.get(1));sealed=Long.parseLong(v.get(2));digest=v.get(3);}
    case "cell.claim.v1" -> cells.add(new CellKey(v.get(0),Integer.parseInt(v.get(1)),Integer.parseInt(v.get(2)),Integer.parseInt(v.get(3))));
    case "scaffold.register.v1" -> {var id=UUID.fromString(v.getFirst());need(supports.put(id,new CellKey(v.get(2),Integer.parseInt(v.get(3)),Integer.parseInt(v.get(4)),Integer.parseInt(v.get(5))))==null,"duplicate support");phases.put(id,new ArrayList<>());}
    case "scaffold.phase.v1" -> phases.get(UUID.fromString(v.getFirst())).add(v.get(1));
    case "scaffold.join.v1","scaffold.release.v1" -> need(v.get(1).equals(builder.toString()),"unexpected support user");
    case "cell.stage.v1" -> need(ops.add(new OperationId(UUID.fromString(v.getFirst()))),"duplicate stage");
  }}}}
  need(save!=null&&sealed==last&&supports.size()==10&&ops.size()==20,"seal/original count "+counts);
  need(counts.getOrDefault("scaffold.join.v1",0)==10&&counts.getOrDefault("scaffold.release.v1",0)==10,"lease counts");
  try(var root=new SimulationRoot(new FileJournal(j),java.util.random.RandomGenerator.getDefault(),save)){
    var p=root.people.require(builder);need(p.body().generation()==1&&p.body().entity().equals(body)&&p.anchor().equals(dest),"original builder at upper platform");
    need(root.trips.trip(builder).isEmpty()&&root.worksites.activeCount()==0&&root.scaffolds.activeCount()==0&&root.lifts.activeCarCount()==0&&root.lifts.activeTickets()==0,"residual custody");
    for(var e:supports.entrySet()){
      var v=root.scaffolds.view(e.getKey()).orElseThrow();need(v.state()==State.CLOSED&&v.users().isEmpty()&&!root.resources.fenced(e.getValue()),"closed support/fence");
      need(phases.get(e.getKey()).equals(List.of("SUPPORTED","RETIRING","CLOSED")),"phase order");
      System.out.println("SUPPORT_ORIGINAL "+e.getKey()+" "+e.getValue()+" VERIFIED_CREATE_RETIRE CLOSED");
      for(var source:List.of(Source.SCAFFOLD,Source.SCAFFOLD_RETIREMENT)){
        var work=new Work(source,e.getKey(),v.spec().tower(),v.spec().cell(),source==Source.SCAFFOLD?"scaffold":"air");var op=root.world.operation(work.operation()).orElseThrow();need(ops.remove(work.operation())&&op.phase()==WorldMutationGateway.Phase.VERIFIED&&op.intent().after().equals(work.target()),"original physical receipt");
      }
      need(root.world.cellState(e.getValue()).orElseThrow().expected().equals("air"),"support not cleaned");
    }
    need(ops.isEmpty(),"extra operations");var lines=new ArrayList<String>();for(var c:cells){var state=root.world.cellState(c).orElseThrow();need(!state.quarantined()&&root.world.activeOperation(c).isEmpty(),"residual cell scope "+c);lines.add(c.x()+"\t"+c.y()+"\t"+c.z()+"\t"+state.expected());}Files.write(Path.of(args[1]),lines);
    System.out.println("NATIVE_ZC_SCAFFOLD_JOURNAL_PASS sequence="+last+" sealed="+sealed+" save="+save+" session="+session+" digest="+digest+" cells="+cells.size()+" originalSupports=10 verifiedOperations=20 closedLeases=10; counts="+counts);
  }
  }finally{Files.deleteIfExists(j);}
 }
}
