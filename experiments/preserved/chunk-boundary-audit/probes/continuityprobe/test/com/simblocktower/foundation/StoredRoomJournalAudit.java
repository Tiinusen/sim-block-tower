package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;
/** Independent replay; storage samples remain outside the journal. */
public final class StoredRoomJournalAudit {
 static UUID id(long n){return new UUID(0x5342544b33L,n);}
 static void ok(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
 static List<JournalStore.Transaction> read(Path file)throws Exception{try(var store=new FileJournal(file)){return store.readAll();}}
 static void validate(Path file)throws Exception{
  var frames=read(file);long commissions=0;var kinds=new TreeMap<String,Integer>();
  for(var f:frames)for(var e:f.events()){
   kinds.merge(e.kind(),1,Integer::sum);
   ok(!e.kind().startsWith("cash.")&&!e.kind().equals("room.input.v1")&&!e.kind().startsWith("logical.")&&!e.kind().startsWith("cell.stage.")&&!e.kind().startsWith("cell.phase."),"unexpected authority event: "+e.kind());
   if(e.kind().equals("office.create.v1")){commissions++;ok(f.events().stream().map(Event::kind).toList().equals(List.of("office.create.v1","commission.phase.v1","room.input.bind-commission.v1")),"office and profile must be atomic");}
  }
  ok(commissions==1&&kinds.getOrDefault("room.input.bind-commission.v1",0)==1&&kinds.getOrDefault("room.input.bind.v1",0)==0,"one original physical commission, no separate storage authority");
  try(var r=new SimulationRoot(new FileJournal(file))){ok(r.builds.summary(id(104)).allSpecifiedCellsVerified()&&r.roomInputs.boundProfiles().size()==1&&r.roomInputs.retainedFacts()==0&&r.logicalBuilds.activeCount()==0&&r.world.inputWatchMetrics().scopes()==0,"replay no room input/authority");}
 }
 public static void main(String[] args)throws Exception{
  ok(args.length==2,"usage: StoredRoomJournalAudit stage1 stage2");var a=Files.createTempFile("sbt-stored-audit1-",".journal");var b=Files.createTempFile("sbt-stored-audit2-",".journal");
  try{Files.copy(Path.of(args[0]),a,StandardCopyOption.REPLACE_EXISTING);Files.copy(Path.of(args[1]),b,StandardCopyOption.REPLACE_EXISTING);var first=read(a);var second=read(b);ok(second.size()>first.size()&&second.subList(0,first.size()).equals(first),"journal prefix changed");validate(a);validate(b);System.out.println("STORED_ROOM_JOURNAL_PASS; original commission/profile; journal prefix; no authority, economic or physical mutation events");}finally{Files.deleteIfExists(a);Files.deleteIfExists(b);}
 }
}
