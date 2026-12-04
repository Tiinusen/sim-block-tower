package com.simblocktower.foundation;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;
/** Independent offline review; never proof of physical observation or production authority. */
public final class ActualInputJournalAudit {
 private static UUID id(long n){return new UUID(0x5342544b33L,n);}
 private static void require(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
 public static void main(String[] args)throws Exception{
  require(args.length==1,"usage: ActualInputJournalAudit journal");var src=Path.of(args[0]);require(Files.size(src)>0,"empty journal");var copy=Files.createTempFile("sbt-k3-actual-review-",".journal");
  try{Files.copy(src,copy,StandardCopyOption.REPLACE_EXISTING);List<JournalStore.Transaction> frames;try(var j=new FileJournal(copy)){frames=j.readAll();}
   var rent=new HashMap<String,Event>();var logical=new ArrayList<String>();long cursor=0;var offices=new HashSet<String>();
   for(var f:frames)for(var e:f.events())switch(e.kind()){
    case "calendar.cursor.v1" -> cursor=Long.parseLong(e.fields().getFirst());
    case "office.create.v1" -> require(offices.add(e.fields().getFirst()),"duplicate room");
    case "cash.earn.v1" -> {var x=e.fields();require(cursor==Long.parseLong(x.get(12)),"wrong occurrence cursor");require(rent.putIfAbsent(x.getFirst()+"/"+cursor,e)==null,"duplicate rent");require(f.events().stream().anyMatch(a->a.kind().equals("calendar.series.v1")&&a.fields().getFirst().equals("office-rent:"+x.getFirst())),"agenda not atomic");}
    default -> {if(e.kind().startsWith("cash."))throw new IllegalArgumentException("unexpected cash event "+e.kind());if(e.kind().startsWith("logical."))logical.add(e.kind()+"/"+e.fields().getFirst());}
   }
   require(offices.equals(Set.of(id(105).toString(),id(205).toString()))&&rent.size()==8,"room or rent count");
   for(int i=0;i<4;i++)for(long n:List.of(105L,205L)){var e=rent.get(id(n)+"/"+(1000L*(i+1)));require(e!=null,"missing original occurrence");boolean allowed=i==0||i==3||n==205&&i==2;long total=(i==3?(n==105?2000:3000):i==2&&n==205?2000:1000);require(e.fields().get(11).equals(allowed?"QUALIFIED":"NOT_OPERATING")&&e.fields().get(5).equals(Long.toString(total)),"unexpected occurrence outcome");}
   require(logical.equals(List.of("logical.build.v1/1","logical.build.v1/2","logical.close.v1/1","logical.conflict.v1/2","logical.rebase.v1/2","logical.close.v1/2")),"unexpected logical receipt history");
   try(var r=new SimulationRoot(new FileJournal(copy))){require(r.towers.activeCount()==2&&r.logicalBuilds.activeCount()==0,"active state");for(long n:List.of(105L,205L)){var key=new SourceKey(id(n),1);var cash=r.cash.source(key).orElseThrow();require(cash.nextPeriod()==4&&cash.earned()==(n==105?2000:3000),"replay cash");for(int i=0;i<4;i++)require(r.cash.pending(new PendingKey(key,i)).isEmpty(),"unexpected pending");var room=r.offices.office(id(n)).orElseThrow();require(room.phase()==OfficeBook.Phase.ACTIVE,"room identity");var section=UUID.nameUUIDFromBytes((id(n)+"/K3-projection/section").getBytes(java.nio.charset.StandardCharsets.UTF_8));require(r.builds.summary(section).verified()==1,"projection not verified");}}
   System.out.println("K3_ACTUAL_INPUT_JOURNAL_CONSISTENT; 8 original rent occurrences; A=2000 B=3000; two receipt closures; conflict/rebase; no pending; physical evidence and production authority separate");
  }finally{Files.deleteIfExists(copy);}
 }
}
