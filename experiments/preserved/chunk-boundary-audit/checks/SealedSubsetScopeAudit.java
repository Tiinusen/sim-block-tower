import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.*;
import java.nio.file.*;import java.util.*;import java.util.random.RandomGenerator;
/** Offline scope export for incomplete historical runs. Only marker-declared profiles are eligible; unresolved non-sealed bindings are reported, never certified. */
public class SealedSubsetScopeAudit {
 public static void main(String[] args)throws Exception{
  var tmp=Files.createTempFile("sbt-sealscope-",".journal");try{Files.copy(Path.of(args[0]),tmp,StandardCopyOption.REPLACE_EXISTING);UUID save=null;
   try(var j=new FileJournal(tmp)){for(var frame:j.readAll())for(var e:frame.events()){
    if(e.kind().equals("save.bind.v1"))save=UUID.fromString(e.fields().getFirst());
    if(e.kind().equals("save.world.seal.v1"))System.out.println("SEAL\t"+String.join("\t",e.fields()));
   }}
   var port=new WorldCellsPort(){public Observation observe(CellKey c){throw new AssertionError("no world read during recipe replay");}public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("no write");}};
   try(var r=new SimulationRoot(new FileJournal(tmp),RandomGenerator.getDefault(),Objects.requireNonNull(save))){
    var wanted=new HashSet<String>(Arrays.asList(args).subList(1,args.length)); var found=new HashSet<String>();
    for(var binding:r.roomInputs.boundProfiles()){
     var section=binding.section();var state=r.roomInputs.profileState(section); if(state.isEmpty()){System.out.println("UNSEALED_UNRESOLVED\t"+binding.room());continue;} var g=state.orElseThrow();String key=g.identity()+":"+g.generation();if(!wanted.contains(key)){System.out.println("UNSEALED_PROFILE\t"+binding.room()+"\t"+key);continue;} if(!found.add(key))throw new AssertionError("duplicate sealed profile"); var profile=r.roomInputs.resolveBoundProfile(section,port).orElseThrow();
     System.out.println("PROFILE\t"+binding.room()+"\t"+key);
     for(var cell:profile.expected().keySet())System.out.println("CELL\t"+key+"\t"+cell.dimension()+"\t"+cell.x()+"\t"+cell.y()+"\t"+cell.z());
    }
    if(!found.equals(wanted))throw new AssertionError("marker scope not recovered");
   }
  }finally{Files.deleteIfExists(tmp);}
 }
}
