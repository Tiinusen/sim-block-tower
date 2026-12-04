package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.core.Ids.CellKey;
import java.nio.file.*;
import java.util.*;
/** Independent replay; detached structural projection never becomes a durable room authority. */
public final class StoredProjectionJournalAudit {
 static UUID id(long n){return new UUID(0x5342544b33L,n);}
 static void ok(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
 public static void main(String[] args)throws Exception{
  var p=Files.createTempFile("sbt-stored-projection-audit-",".journal");Files.copy(Path.of(args[0]),p,StandardCopyOption.REPLACE_EXISTING);
  try{var receipts=new HashMap<CellKey,Long>();int declarations=0;try(var journal=new FileJournal(p)){for(var tx:journal.readAll())for(var e:tx.events()){
   var f=e.fields();var kind=e.kind();ok(!kind.startsWith("cash.")&&!kind.startsWith("room.input.")&&!kind.startsWith("office.create.")&&!kind.startsWith("commission.phase.")&&!kind.startsWith("cell.stage.")&&!kind.startsWith("cell.phase."),"unproved authority or mutation event: "+kind);
   if(kind.startsWith("logical.")){ok(kind.equals("logical.build.v1"),"unexpected receipt event "+kind);var c=new CellKey(f.get(2),Integer.parseInt(f.get(3)),Integer.parseInt(f.get(4)),Integer.parseInt(f.get(5)));ok(f.get(1).equals(id(104).toString())&&f.get(11).equals("air")&&f.get(12).equals("false")&&receipts.putIfAbsent(c,Long.parseLong(f.getFirst()))==null,"unexpected logical receipt");}
   if(kind.equals("commission.declare.v1")){declarations++;ok(f.getFirst().equals(id(104).toString()),"wrong commission declaration");}
  }}ok(receipts.size()==2&&declarations==1,"two original receipts, one waiting declaration");
  try(var r=new SimulationRoot(new FileJournal(p))){var section=id(104);ok(r.builds.summary(section).verified()==78&&r.builds.summary(section).pending()==2&&r.logicalBuilds.activeCount()==2&&r.offices.office(id(105)).isEmpty()&&r.roomInputs.retainedFacts()==0&&r.roomInputs.boundProfiles().isEmpty()&&r.world.inputWatchMetrics().scopes()==0,"no operational state after replay");
   for(var e:receipts.entrySet())ok(r.logicalBuilds.receipt(section,e.getKey()).orElseThrow().serial()==e.getValue(),"original receipt identity changed");}
  System.out.println("STORED_PROJECTION_JOURNAL_PASS; two original logical receipts; 78/80 verified; no room commission, fact, rent, world mutation or persisted review");
  }finally{Files.deleteIfExists(p);}
 }
}
