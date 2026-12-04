package com.simblocktower.foundation;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;
import java.util.random.RandomGenerator;
/** Independent offline audit, no claim of native save provenance or physical closure. */
public final class OperationalAuthorityJournalAudit {
 static UUID id(long n){return new UUID(0x5342544b33L,n);}
 static void ok(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
 public static void main(String[] args)throws Exception{
  byte[] first=Files.readAllBytes(Path.of(args[0])),second=Files.readAllBytes(Path.of(args[1]));ok(second.length>first.length&&Arrays.equals(first,Arrays.copyOf(second,first.length)),"exact sealed stage1 prefix");
  var copy=Files.createTempFile("sbt-authority-audit-",".journal");try{
   Files.write(copy,second);List<JournalStore.Transaction> frames;try(var j=new FileJournal(copy)){frames=j.readAll();}
   UUID save=null,session=null;int opens=0,seals=0,commissions=0,operational=0;boolean sealed=false;long cursor=0,bFirstRent=0,commissionSeq=0,firstSeal=0;
   var seen=new HashSet<UUID>();var rents=new HashMap<String,Event>();var builds=new HashMap<String,Event>();var closes=new HashSet<String>();
   for(var frame:frames)for(var e:frame.events()){var f=e.fields();switch(e.kind()){
    case "save.bind.v1" -> {ok(save==null,"one binding");save=UUID.fromString(f.getFirst());}
    case "save.world.open.v1" -> {ok(frame.events().size()==1&&Objects.equals(save,UUID.fromString(f.getFirst()))&&(opens==0||sealed),"open provenance");session=UUID.fromString(f.get(1));ok(seen.add(session),"unique session");opens++;sealed=false;}
    case "save.world.seal.v1" -> {ok(frame.events().size()==1&&!sealed&&Objects.equals(save,UUID.fromString(f.getFirst()))&&Objects.equals(session,UUID.fromString(f.get(1)))&&frame.sequence()==Long.parseLong(f.get(2))&&f.get(3).matches("[0-9a-f]{64}"),"exact seal sequence and scope manifest digest");seals++;if(seals==1)firstSeal=frame.sequence();sealed=true;}
    case "calendar.cursor.v1" -> {ok(!sealed,"no gameplay after seal");cursor=Long.parseLong(f.getFirst());}
    case "logical.build.v1" -> ok(!sealed&&builds.putIfAbsent(f.getFirst(),e)==null&&f.get(1).equals(id(204).toString()),"original B receipt");
    case "logical.close.v1" -> ok(!sealed&&bFirstRent>0&&frame.sequence()>bFirstRent&&builds.get(f.getFirst()).fields().equals(f)&&closes.add(f.getFirst()),"original closes after first rent");
    case "office.create.v1" -> {ok(!sealed&&frame.events().stream().anyMatch(x->x.kind().equals("commission.phase.v1"))&&frame.events().stream().anyMatch(x->x.kind().equals("room.input.bind-commission.v1")),"atomic commission");commissions++;}
    case "commission.operational.v1" -> {ok(!sealed&&++operational==1&&frame.events().size()==4&&f.getFirst().equals(id(204).toString())&&f.get(2).equals("1,2")&&builds.keySet().equals(Set.of("1","2"))&&closes.isEmpty(),"distinct logical receipt");commissionSeq=frame.sequence();}
    case "room.input.v1" -> ok(!sealed&&Long.parseLong(f.get(5))==cursor&&Long.parseLong(f.get(6))==cursor&&(!f.getFirst().equals(id(204).toString())||closes.size()==2),"no fictitious physical input");
    case "cash.earn.v1" -> {ok(!sealed&&cursor==Long.parseLong(f.get(12))&&rents.putIfAbsent(f.getFirst()+"/"+cursor,e)==null,"original occurrence once");ok(frame.events().stream().anyMatch(x->x.kind().equals("calendar.series.v1")&&x.fields().getFirst().equals("office-rent:"+f.getFirst())),"atomic original due");if(f.getFirst().equals(id(205).toString())&&cursor==20000){ok(commissionSeq>0&&closes.isEmpty(),"rent before materialization");bFirstRent=frame.sequence();}if(cursor==60000)ok(firstSeal>0&&opens==2,"restart occurrence");}
    default -> ok(!e.kind().startsWith("cash.")&&!e.kind().startsWith("logical."),"unexpected mutation "+e.kind());
   }}
   ok(opens==2&&seals==2&&sealed&&commissions==2&&operational==1&&closes.equals(Set.of("1","2"))&&rents.size()==10,"two sealed sessions and exact originals");
   for(long n:new long[]{105,205}){long total=0;for(int i=1;i<=5;i++){var f=rents.get(id(n)+"/"+(20000L*i)).fields();var status=n==105&&i==4?"NOT_OPERATING":"QUALIFIED";if(status.equals("QUALIFIED"))total+=1000;ok(f.get(11).equals(status)&&f.get(5).equals(Long.toString(total)),"income or status mismatch");}}
   try(var r=new SimulationRoot(new FileJournal(copy),RandomGenerator.getDefault(),save)){ok(r.saveIdentity.matchedStartupBoundary().isEmpty()&&r.logicalBuilds.activeCount()==0&&r.commissioning.operationalReceipt(id(204)).orElseThrow().originals().equals(Set.of(1L,2L)),"replay receipt without native authority");for(long n:new long[]{105,205}){var key=new SourceKey(id(n),1);ok(r.cash.source(key).orElseThrow().earned()==(n==105?4000:5000)&&r.cash.nextPeriod(key)==5,"replay totals");for(int i=0;i<5;i++)ok(r.cash.pending(new PendingKey(key,i)).isEmpty(),"no pending");}}
   System.out.println("OPERATIONAL_AUTHORITY_JOURNAL_PASS; two sessions, ten original dues; B rent before original closes; A4000/B5000; no fictitious input or retroactive money");
  }finally{Files.deleteIfExists(copy);}
 }
}
