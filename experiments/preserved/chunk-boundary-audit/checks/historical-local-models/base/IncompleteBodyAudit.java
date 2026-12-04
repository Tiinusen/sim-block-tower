import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.business.CashTypes.SourceKey;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;import java.util.*;import java.util.random.RandomGenerator;
/** Independent offline audit of incomplete K3r10b. Not a successful physical acceptance. */
public class IncompleteBodyAudit {
 static UUID id(long n){return new UUID(0x5342544b33L,n);}
 static void ok(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
 public static void main(String[] args)throws Exception{
  var tmp=Files.createTempFile("sbt-incomplete-",".journal");try{Files.copy(Path.of(args[0]),tmp,StandardCopyOption.REPLACE_EXISTING);UUID save=null;var originals=new HashSet<String>();var phase=new HashMap<String,String>();var refuses=new HashMap<String,Integer>();int rents=0;long seq=0,seal=0;
   try(var j=new FileJournal(tmp)){for(var frame:j.readAll()){seq=frame.sequence();for(var e:frame.events()){var f=e.fields();switch(e.kind()){
    case "save.bind.v1" -> save=UUID.fromString(f.getFirst());
    case "logical.build.v1" -> ok(originals.add(f.getFirst())&&f.get(1).equals(id(204).toString()),"original B receipt");
    case "logical.close.v1" -> throw new IllegalStateException("unexpected logical close");
    case "cell.stage.v1" -> ok(phase.putIfAbsent(f.getFirst(),"PREPARED")==null&&f.get(1).equals(id(201).toString())&&f.get(7).equals("air")&&f.get(8).equals("stone"),"original roof stage");
    case "cell.phase.v1" -> {String k=f.getFirst(),next=f.get(1);if(next.equals("ATTEMPTED"))ok("PREPARED".equals(phase.get(k))&&f.get(2).equals("ATTEMPT_DURABLE"),"durable attempt");else {ok(next.equals("PREPARED")&&"ATTEMPTED".equals(phase.get(k))&&f.get(2).equals("REFUSED_NO_WRITE"),"explicit no write");refuses.merge(k,1,Integer::sum);}phase.put(k,next);}
    case "cash.earn.v1" -> {ok(f.get(11).equals("QUALIFIED")&&f.get(12).equals("20000")&&f.get(5).equals("1000"),"first original rent");rents++;}
    case "room.input.v1" -> ok(!f.getFirst().equals(id(204).toString()),"no fabricated B input");
    case "save.world.seal.v1" -> {seal=seq;ok(Long.parseLong(f.get(2))==seq,"terminal seal");}
   }}}}
   ok(seq==seal&&seq==1171&&rents==2&&originals.equals(Set.of("1","2"))&&phase.size()==2&&phase.values().stream().allMatch("PREPARED"::equals)&&refuses.size()==2&&refuses.values().stream().allMatch(n->n==128),"actual terminal state");
   try(var root=new SimulationRoot(new FileJournal(tmp),RandomGenerator.getDefault(),Objects.requireNonNull(save))){ok(root.logicalBuilds.activeCount()==2&&root.builds.summary(id(204)).verified()==78&&root.roomInputs.lastFact(id(204)).isEmpty(),"replay pending originals and no physical fact");for(long n:new long[]{105,205}){var k=new SourceKey(id(n),1);ok(root.cash.source(k).orElseThrow().earned()==1000&&root.cash.nextPeriod(k)==1,"exact first rent");}}
   System.out.println("INCOMPLETE_JOURNAL_AUDIT_PASS; 1171 frames; 2 original operations; 128+128 no-write refusals; 0 physical verifications; 2 open logical receipts; 78/80 verified; A1000/B1000; no B actual fact");
  }finally{Files.deleteIfExists(tmp);}
 }
}
