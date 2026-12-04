import com.simblocktower.foundation.journal.FileJournal;
import java.nio.file.*;import java.util.*;
public final class TransportJournalAudit {
 public static void main(String[] args)throws Exception{
  var counts=new TreeMap<String,Integer>();var person="00005342-544d-3132-0000-00000000000c";var binding="30c994f4-6b8e-49a1-993d-c130ed3a68c0";int reserved=0,active=0,tripSteps=0;long last=0;
  try(var f=new FileJournal(Path.of(args[0]))){for(var t:f.readAll()){last=t.sequence();for(var e:t.events()){counts.merge(e.kind(),1,Integer::sum);if(e.kind().equals("person.update.v1")&&e.fields().getFirst().equals(person)){System.out.println("PERSON_UPDATE seq="+last+" "+e.fields());if(e.fields().get(8).equals(binding)&&e.fields().get(9).equals("RESERVED"))reserved++;if(e.fields().get(8).equals(binding)&&e.fields().get(9).equals("ACTIVE")&&e.fields().get(10).equals("3"))active++;}if(e.kind().equals("trip.step.v1")&&e.fields().getFirst().equals(person))tripSteps++;}}}
  if(reserved!=1||active!=1||tripSteps!=1||counts.getOrDefault("cell.group.attempt.v1",0)!=0)throw new AssertionError("unexpected body/trip state");
  System.out.println("TRANSPORT_JOURNAL_TIMEOUT_VERIFIED last="+last+" reserved="+reserved+" active="+active+" tripSteps="+tripSteps+" counts="+counts);
 }
}
