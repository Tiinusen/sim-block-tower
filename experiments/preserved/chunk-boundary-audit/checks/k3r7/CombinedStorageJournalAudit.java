package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;
/** Independent replay; storage samples remain outside the journal. */
public final class CombinedStorageJournalAudit {
 static UUID id(long n){return new UUID(0x5342544b33L,n);}
 static void ok(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
 static List<JournalStore.Transaction> read(Path file)throws Exception{try(var store=new FileJournal(file)){return store.readAll();}}
 static void validate(Path file)throws Exception{
  var frames=read(file);long commissions=0;var kinds=new TreeMap<String,Integer>();var receipts=new HashMap<com.simblocktower.foundation.core.Ids.CellKey,Long>();
  for(var f:frames)for(var e:f.events()){
   kinds.merge(e.kind(),1,Integer::sum);
   ok(!e.kind().startsWith("cash.")&&!e.kind().equals("room.input.v1")&&!e.kind().startsWith("cell.stage.")&&!e.kind().startsWith("cell.phase."),"unexpected authority event: "+e.kind());
   if(e.kind().startsWith("logical.")){var fields=e.fields();ok(e.kind().equals("logical.build.v1")&&fields.get(1).equals(id(204).toString())&&fields.get(11).equals("air")&&fields.get(12).equals("false"),"unexpected logical receipt");var cell=new com.simblocktower.foundation.core.Ids.CellKey(fields.get(2),Integer.parseInt(fields.get(3)),Integer.parseInt(fields.get(4)),Integer.parseInt(fields.get(5)));ok(receipts.putIfAbsent(cell,Long.parseLong(fields.getFirst()))==null,"duplicate receipt");}
   if(e.kind().equals("office.create.v1")){commissions++;ok(e.fields().getFirst().equals(id(105).toString()),"unfinished room commissioned");ok(f.events().stream().map(Event::kind).toList().equals(List.of("office.create.v1","commission.phase.v1","room.input.bind-commission.v1")),"office and profile must be atomic");}
  }
  ok(receipts.size()==2&&new HashSet<>(receipts.values()).equals(Set.of(1L,2L))&&receipts.keySet().stream().map(c->c.x()).collect(java.util.stream.Collectors.toSet()).equals(Set.of(1103,1104)),"exact two original roof receipts");
  ok(kinds.getOrDefault("safety.fence.v1",0)==1&&kinds.getOrDefault("safety.release.v1",0)==1,"one deliberate fence ABA");
  ok(commissions==1&&kinds.getOrDefault("room.input.bind-commission.v1",0)==1&&kinds.getOrDefault("room.input.bind.v1",0)==0,"one original physical commission, no separate storage authority");
  try(var r=new SimulationRoot(new FileJournal(file))){ok(r.builds.summary(id(104)).allSpecifiedCellsVerified()&&r.roomInputs.boundProfiles().size()==1&&r.roomInputs.retainedFacts()==0&&r.logicalBuilds.activeCount()==2&&r.builds.summary(id(204)).verified()==78&&r.builds.summary(id(204)).pending()==2&&r.offices.office(id(205)).isEmpty()&&r.world.inputWatchMetrics().scopes()==0,"replay no room input/authority");for(var e:receipts.entrySet())ok(r.logicalBuilds.receipt(id(204),e.getKey()).orElseThrow().serial()==e.getValue(),"receipt identity changed");}
 }
 public static void main(String[] args)throws Exception{
  ok(args.length==2,"usage: CombinedStorageJournalAudit stage1 stage2");var a=Files.createTempFile("sbt-stored-audit1-",".journal");var b=Files.createTempFile("sbt-stored-audit2-",".journal");
  try{Files.copy(Path.of(args[0]),a,StandardCopyOption.REPLACE_EXISTING);Files.copy(Path.of(args[1]),b,StandardCopyOption.REPLACE_EXISTING);var first=read(a);var second=read(b);ok(second.size()>first.size()&&second.subList(0,first.size()).equals(first),"journal prefix changed");validate(a);validate(b);System.out.println("COMBINED_STORAGE_JOURNAL_PASS; original commission/profile A; B two original receipts 78/80; fence ABA; journal prefix; no new authority, economic or physical mutation events");}finally{Files.deleteIfExists(a);Files.deleteIfExists(b);}
 }
}
