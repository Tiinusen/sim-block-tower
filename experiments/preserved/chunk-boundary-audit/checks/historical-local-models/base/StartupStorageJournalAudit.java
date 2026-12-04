package com.simblocktower.foundation;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;
import java.util.random.RandomGenerator;
/** Independent offline audit of simulated native startup authority, not physical provenance. */
public final class StartupStorageJournalAudit {
 static UUID id(long n){return new UUID(0x5342544b33L,n);}
 static void ok(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
 public static void main(String[] args)throws Exception{
  var copy=Files.createTempFile("sbt-startup-audit-",".journal");try{
   Files.copy(Path.of(args[0]),copy,StandardCopyOption.REPLACE_EXISTING);List<JournalStore.Transaction> frames;try(var j=new FileJournal(copy)){frames=j.readAll();}
   UUID save=null,session=null;int opens=0,seals=0;boolean sealed=false;long cursor=0;var seen=new HashSet<UUID>();var rents=new HashMap<String,Event>();var pending=new HashSet<Integer>();
   for(var frame:frames){for(var e:frame.events()){var f=e.fields();switch(e.kind()){
    case "save.bind.v1" -> {ok(save==null,"one binding");save=UUID.fromString(f.getFirst());}
    case "save.world.open.v1" -> {ok(frame.events().size()==1&&Objects.equals(save,UUID.fromString(f.getFirst()))&&(opens==0||sealed),"open provenance");session=UUID.fromString(f.get(1));ok(seen.add(session),"unique session");opens++;sealed=false;}
    case "save.world.seal.v1" -> {ok(frame.events().size()==1&&!sealed&&Objects.equals(save,UUID.fromString(f.getFirst()))&&Objects.equals(session,UUID.fromString(f.get(1)))&&frame.sequence()==Long.parseLong(f.get(2))&&f.get(3).matches("[0-9a-f]{64}"),"exact seal sequence and scope manifest digest");seals++;sealed=true;}
    case "calendar.cursor.v1" -> {ok(!sealed,"no gameplay after seal");cursor=Long.parseLong(f.getFirst());}
    case "room.input.v1" -> ok(!sealed&&Long.parseLong(f.get(5))==cursor&&Long.parseLong(f.get(6))==cursor,"actual input at original cursor");
    case "cash.earn.v1" -> {ok(!sealed&&cursor==Long.parseLong(f.get(12))&&rents.putIfAbsent(f.getFirst()+"/"+cursor,e)==null,"original occurrence once");ok(frame.events().stream().anyMatch(x->x.kind().equals("calendar.series.v1")&&x.fields().getFirst().equals("office-rent:"+f.getFirst())),"atomic original due");}
    case "cash.pending.v1" -> {int period=Integer.parseInt(f.get(2));ok(f.getFirst().equals(id(105).toString())&&f.get(1).equals("1")&&f.get(3).equals(Long.toString(20000L*(period+1)))&&f.get(4).equals("1000")&&pending.add(period),"original unknown only");}
    default -> ok(!e.kind().startsWith("cash.")&&!e.kind().startsWith("logical."),"unexpected mutation "+e.kind());
   }}}
   ok(opens==5&&seals==5&&sealed&&frames.getLast().events().getFirst().kind().equals("save.world.seal.v1"),"five sealed sessions");ok(rents.size()==14&&pending.equals(Set.of(2,4,6)),"original dues and unknown count");
   List<String> a=List.of("QUALIFIED","QUALIFIED","UNKNOWN","NOT_OPERATING","UNKNOWN","QUALIFIED","UNKNOWN");
   for(long n:new long[]{105,205}){long total=0;for(int i=0;i<7;i++){var f=rents.get(id(n)+"/"+(20000L*(i+1))).fields();var status=n==105?a.get(i):"QUALIFIED";if(status.equals("QUALIFIED"))total+=1000;ok(f.get(11).equals(status)&&f.get(5).equals(Long.toString(total)),"income or status mismatch");}}
   try(var r=new SimulationRoot(new FileJournal(copy),RandomGenerator.getDefault(),save)){ok(r.saveIdentity.matchedStartupBoundary().isEmpty(),"headless replay never grants native authority");for(long n:new long[]{105,205}){var key=new SourceKey(id(n),1);ok(r.cash.source(key).orElseThrow().earned()==(n==105?3000:7000)&&r.cash.nextPeriod(key)==7,"replay totals");for(int i=0;i<7;i++)ok(r.cash.pending(new PendingKey(key,i)).isPresent()==(n==105&&pending.contains(i)),"original pending on replay");}}
   System.out.println("STARTUP_STORAGE_JOURNAL_PASS; five exact seal sequences; 14 original dues; A3000/B7000; three original UNKNOWN preserved; no retroactive money");
  }finally{Files.deleteIfExists(copy);}
 }
}
