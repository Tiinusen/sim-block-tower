package com.simblocktower.foundation;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;
/** Independent raw journal and replay audit; no assertion of physical acceptance. */
public final class AutomaticCoverageJournalAudit {
 static UUID id(long n){return new UUID(0x5342544b33L,n);}
 static void ok(boolean b,String why){if(!b)throw new AssertionError(why);}
 static final List<String> EXPECTED_A=List.of("QUALIFIED","NOT_OPERATING","UNKNOWN","QUALIFIED","UNKNOWN","QUALIFIED","UNKNOWN","UNKNOWN","QUALIFIED");
 public static void main(String[] args)throws Exception{
  var src=Path.of(args[0]);var path=Files.createTempFile("sbt-auto-coverage-audit-",".journal");Files.copy(src,path,StandardCopyOption.REPLACE_EXISTING);
  try{
   var rents=new HashMap<UUID,Map<Long,Event>>();var active=new HashMap<UUID,String>();var offices=new HashSet<UUID>();var unknown=new TreeSet<Integer>();int pause=0,review=0;long cursor=0;
   try(var j=new FileJournal(path)){for(var tx:j.readAll())for(var e:tx.events()){
    var f=e.fields();switch(e.kind()){
     case "calendar.cursor.v1" -> cursor=Long.parseLong(f.getFirst());
     case "office.create.v1" -> ok(offices.add(UUID.fromString(f.getFirst())),"duplicate office");
     case "room.input.bind.v1" -> ok(active.putIfAbsent(UUID.fromString(f.getFirst()),f.get(3))==null,"duplicate bind");
     case "room.input.suspend.v1" -> {ok(f.getFirst().equals(id(104).toString())&&f.get(4).equals("2")&&Objects.equals(active.remove(id(104)),f.get(3)),"wrong pause");pause++;}
     case "room.input.review.v1" -> {ok(f.getFirst().equals("3")&&f.get(1).equals(id(104).toString())&&active.putIfAbsent(id(104),f.get(4))==null,"wrong review");review++;}
     case "room.input.v1" -> ok(Objects.equals(active.get(UUID.fromString(f.getFirst())),f.get(3))&&Long.parseLong(f.get(5))==cursor&&Long.parseLong(f.get(6))==cursor,"actual input at original cursor and exact active profile");
     case "cash.earn.v1" -> {var r=UUID.fromString(f.getFirst());ok(cursor==Long.parseLong(f.get(12))&&rents.computeIfAbsent(r,k->new TreeMap<>()).putIfAbsent(cursor,e)==null,"duplicate or wrong occurrence");ok(tx.events().stream().anyMatch(a->a.kind().equals("calendar.series.v1")&&a.fields().getFirst().equals("office-rent:"+r)),"atomic original agenda");}
     case "cash.pending.v1" -> {int period=Integer.parseInt(f.get(2));ok(f.getFirst().equals(id(105).toString())&&f.get(1).equals("1")&&Long.parseLong(f.get(3))==1000L*(period+1)&&f.get(4).equals("1000")&&unknown.add(period),"duplicate or foreign pending");}
     default -> ok(!e.kind().startsWith("cash.")&&!e.kind().startsWith("logical."),"unexpected economic or projection event "+e.kind());
    }
   }}
   ok(offices.equals(Set.of(id(105),id(205)))&&rents.keySet().equals(offices)&&pause==1&&review==1&&active.size()==2,"office/profile counts");
   ok(unknown.equals(Set.of(2,4,6,7)),"exact original unknowns");
   for(long n:new long[]{105,205}){var rows=rents.get(id(n));ok(rows.size()==9,"nine original periods");long total=0;for(int i=0;i<9;i++){var f=rows.get(1000L*(i+1)).fields();String expected=n==105?EXPECTED_A.get(i):"QUALIFIED";if(expected.equals("QUALIFIED"))total+=1000;ok(f.get(11).equals(expected)&&f.get(5).equals(Long.toString(total)),"outcome at original tick");}}
   try(var r=new SimulationRoot(new FileJournal(path))){ok(r.roomInputs.boundProfiles().size()==2&&r.roomInputs.profileState(id(104)).orElseThrow().generation()==3&&r.world.inputWatchMetrics().scopes()==0,"durable generation and no session proof after reopen");for(long n:new long[]{105,205}){var k=new SourceKey(id(n),1);ok(r.cash.source(k).orElseThrow().earned()==(n==105?4000:9000)&&r.cash.nextPeriod(k)==9,"replay totals");for(int i=0;i<9;i++)ok(r.cash.pending(new PendingKey(k,i)).isPresent()==(n==105&&unknown.contains(i)),"replay original pending");}}
   System.out.println("AUTOMATIC_COVERAGE_JOURNAL_PASS; 18 original occurrences; A4000/B9000; four UNKNOWN; two exact bindings, one pause/review; no retrospective revenue or session witness after replay");
  }finally{Files.deleteIfExists(path);}
 }
}
