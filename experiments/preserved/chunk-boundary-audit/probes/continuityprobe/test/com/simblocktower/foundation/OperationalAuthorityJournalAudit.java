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
  boolean preflightWait=args.length==2&&args[0].equals("--preflight-wait");boolean bodyWait=args.length==2&&args[0].equals("--body-wait");if(bodyWait||preflightWait)args=new String[]{args[1]};
  ok(args.length==1||args.length==2,"one K3r9 journal, --body-wait journal, --preflight-wait journal, or two K3r8 journals required");boolean barrier=args.length==1;int periods=barrier?2:5,sessions=barrier?1:2;
  byte[] first=Files.readAllBytes(Path.of(args[0])),second=barrier?first:Files.readAllBytes(Path.of(args[1]));if(!barrier)ok(second.length>first.length&&Arrays.equals(first,Arrays.copyOf(second,first.length)),"exact sealed stage1 prefix");
  var copy=Files.createTempFile("sbt-authority-audit-",".journal");try{
   Files.write(copy,second);List<JournalStore.Transaction> frames;try(var j=new FileJournal(copy)){frames=j.readAll();}
   UUID save=null,session=null;int opens=0,seals=0,commissions=0,operational=0;boolean sealed=false;long cursor=0,bFirstRent=0,commissionSeq=0,firstSeal=0;
   var seen=new HashSet<UUID>();var rents=new HashMap<String,Event>();var builds=new HashMap<String,Event>();var closes=new HashSet<String>();var operations=new HashSet<String>();var verified=new HashSet<String>();var phases=new HashMap<String,String>();int refused=0;
   for(var frame:frames)for(var e:frame.events()){var f=e.fields();switch(e.kind()){
    case "save.bind.v1" -> {ok(save==null,"one binding");save=UUID.fromString(f.getFirst());}
    case "save.world.open.v1" -> {ok(frame.events().size()==1&&Objects.equals(save,UUID.fromString(f.getFirst()))&&(opens==0||sealed),"open provenance");session=UUID.fromString(f.get(1));ok(seen.add(session),"unique session");opens++;sealed=false;}
    case "save.world.seal.v1" -> {ok(frame.events().size()==1&&!sealed&&Objects.equals(save,UUID.fromString(f.getFirst()))&&Objects.equals(session,UUID.fromString(f.get(1)))&&frame.sequence()==Long.parseLong(f.get(2))&&f.get(3).matches("[0-9a-f]{64}"),"exact seal sequence and scope manifest digest");seals++;if(seals==1)firstSeal=frame.sequence();sealed=true;}
    case "calendar.cursor.v1" -> {ok(!sealed,"no gameplay after seal");cursor=Long.parseLong(f.getFirst());}
    case "logical.build.v1" -> ok(!sealed&&builds.putIfAbsent(f.getFirst(),e)==null&&f.get(1).equals(id(204).toString()),"original B receipt");
    case "logical.close.v1" -> ok(!sealed&&bFirstRent>0&&frame.sequence()>bFirstRent&&builds.get(f.getFirst()).fields().equals(f)&&closes.add(f.getFirst()),"original closes after first rent");
    case "cell.stage.v1" -> ok(!sealed&&bFirstRent>0&&frame.sequence()>bFirstRent&&f.get(1).equals(id(201).toString())&&f.get(7).equals("air")&&f.get(8).equals("stone")&&operations.add(f.getFirst())&&phases.putIfAbsent(f.getFirst(),"PREPARED")==null,"only original B roof operations after rent");
    case "cell.phase.v1" -> {ok(!sealed&&operations.contains(f.getFirst())&&f.size()==3,"known original operation");String id=f.getFirst(),prior=phases.get(id),next=f.get(1),reason=f.get(2);
        switch(next){case "ATTEMPTED" -> ok(prior.equals("PREPARED")&&reason.equals("ATTEMPT_DURABLE"),"durable original attempt");case "PREPARED" -> {ok(bodyWait&&prior.equals("ATTEMPTED")&&reason.equals("REFUSED_NO_WRITE"),"only explicit no-write refusal may retry");refused++;}case "VERIFIED" -> ok(prior.equals("ATTEMPTED")&&reason.equals("PHYSICAL_READBACK_CONFIRMED")&&verified.add(id),"one durable physical verification");default -> throw new IllegalArgumentException("unexpected physical phase");}phases.put(id,next);}
    case "office.create.v1" -> {ok(!sealed&&frame.events().stream().anyMatch(x->x.kind().equals("commission.phase.v1"))&&frame.events().stream().anyMatch(x->x.kind().equals("room.input.bind-commission.v1")),"atomic commission");commissions++;}
    case "commission.operational.v1" -> {ok(!sealed&&++operational==1&&frame.events().size()==4&&f.getFirst().equals(id(204).toString())&&f.get(2).equals("1,2")&&builds.keySet().equals(Set.of("1","2"))&&closes.isEmpty(),"distinct logical receipt");commissionSeq=frame.sequence();}
    case "room.input.v1" -> ok(!sealed&&Long.parseLong(f.get(5))==cursor&&Long.parseLong(f.get(6))==cursor&&(!f.getFirst().equals(id(204).toString())||closes.size()==2),"no fictitious physical input");
    case "cash.earn.v1" -> {ok(!sealed&&cursor==Long.parseLong(f.get(12))&&rents.putIfAbsent(f.getFirst()+"/"+cursor,e)==null,"original occurrence once");ok(frame.events().stream().anyMatch(x->x.kind().equals("calendar.series.v1")&&x.fields().getFirst().equals("office-rent:"+f.getFirst())),"atomic original due");if(f.getFirst().equals(id(205).toString())&&cursor==20000){ok(commissionSeq>0&&closes.isEmpty(),"rent before materialization");bFirstRent=frame.sequence();}if(cursor==60000)ok(firstSeal>0&&opens==2,"restart occurrence");}
    default -> ok(!e.kind().startsWith("cash.")&&!e.kind().startsWith("logical."),"unexpected mutation "+e.kind());
   }}
   if(bodyWait)ok(refused>0,"historical body scenario must contain a durable no-write refusal");
   if(preflightWait)ok(refused==0,"stable preflight wait must not create durable no-write refusal");
   ok(opens==sessions&&seals==sessions&&sealed&&commissions==2&&operational==1&&closes.equals(Set.of("1","2"))&&operations.size()==2&&verified.equals(operations)&&rents.size()==2*periods,"sealed sessions and exact originals");
   for(long n:new long[]{105,205}){long total=0;for(int i=1;i<=periods;i++){var f=rents.get(id(n)+"/"+(20000L*i)).fields();var status=(barrier?n==205&&i==2:n==105&&i==4)?"NOT_OPERATING":"QUALIFIED";if(status.equals("QUALIFIED"))total+=1000;ok(f.get(11).equals(status)&&f.get(5).equals(Long.toString(total)),"income or status mismatch");}}
   try(var r=new SimulationRoot(new FileJournal(copy),RandomGenerator.getDefault(),save)){ok(r.saveIdentity.matchedStartupBoundary().isEmpty()&&r.logicalBuilds.activeCount()==0&&r.commissioning.operationalReceipt(id(204)).orElseThrow().originals().equals(Set.of(1L,2L)),"replay receipt without native authority");for(long n:new long[]{105,205}){var key=new SourceKey(id(n),1);ok(r.cash.source(key).orElseThrow().earned()==(barrier?(n==105?2000:1000):(n==105?4000:5000))&&r.cash.nextPeriod(key)==periods,"replay totals");for(int i=0;i<periods;i++)ok(r.cash.pending(new PendingKey(key,i)).isEmpty(),"no pending");}}
   if(bodyWait)System.out.println("BODY_WAIT_JOURNAL_PASS; "+refused+" no-write refusals on original operations, no additional operation IDs");
   if(preflightWait)System.out.println("PREFLIGHT_WAIT_JOURNAL_PASS; zero durable no-write retries; two original attempt/verified sequences");
   System.out.println(barrier?"MATERIALIZATION_BARRIER_JOURNAL_PASS; one sealed session, four original dues, two original physical operations, B rent before original closes, A2000/B1000; no fictitious input or retroactive money":"OPERATIONAL_AUTHORITY_JOURNAL_PASS; two sessions, ten original dues; B rent before original closes; A4000/B5000; no fictitious input or retroactive money");
  }finally{Files.deleteIfExists(copy);}
 }
}
