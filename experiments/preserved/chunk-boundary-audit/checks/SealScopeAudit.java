import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.*;
import java.nio.file.*;import java.util.*;import java.util.random.RandomGenerator;
/** Offline read-only scope export: canonical profile recipe replay, no actual world read. */
public class SealScopeAudit {
 public static void main(String[] args)throws Exception{
  var tmp=Files.createTempFile("sbt-sealscope-",".journal");try{Files.copy(Path.of(args[0]),tmp,StandardCopyOption.REPLACE_EXISTING);UUID save=null;
   try(var j=new FileJournal(tmp)){for(var frame:j.readAll())for(var e:frame.events()){
    if(e.kind().equals("save.bind.v1"))save=UUID.fromString(e.fields().getFirst());
    if(e.kind().equals("save.world.seal.v1"))System.out.println("SEAL\t"+String.join("\t",e.fields()));
   }}
   var port=new WorldCellsPort(){public Observation observe(CellKey c){throw new AssertionError("no world read during recipe replay");}public WriteResult compareWrite(MutationIntent i,Observation o){throw new AssertionError("no write");}};
   try(var r=new SimulationRoot(new FileJournal(tmp),RandomGenerator.getDefault(),Objects.requireNonNull(save))){
    for(var binding:r.roomInputs.boundProfiles()){
     var section=binding.section();var g=r.roomInputs.profileState(section).orElseThrow();var profile=r.roomInputs.resolveBoundProfile(section,port).orElseThrow();String key=g.identity()+":"+g.generation();
     System.out.println("PROFILE\t"+binding.room()+"\t"+key);
     for(var cell:profile.expected().keySet())System.out.println("CELL\t"+key+"\t"+cell.dimension()+"\t"+cell.x()+"\t"+cell.y()+"\t"+cell.z());
    }
   }
  }finally{Files.deleteIfExists(tmp);}
 }
}
