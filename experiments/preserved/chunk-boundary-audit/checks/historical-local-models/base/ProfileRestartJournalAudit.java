package com.simblocktower.foundation;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;
/** Independent raw event and projection review for the API-doubles profile-restart run. */
public final class ProfileRestartJournalAudit {
 public static void main(String[] args)throws Exception{
  var file=Path.of(args[0]);var a=new UUID(0x5342544b33L,105);var b=new UUID(0x5342544b33L,205);var aSection=new UUID(0x5342544b33L,104);var bSection=new UUID(0x5342544b33L,204);
  var bindings=new HashMap<UUID,String>();var incomeA=new ArrayList<String>();var incomeB=new ArrayList<String>();var facts=new HashMap<UUID,List<String>>();int pending=0;boolean seenInput=false;
  try(var store=new FileJournal(file)){for(var tx:store.readAll())for(var e:tx.events()){
    var f=e.fields();switch(e.kind()){
      case "room.input.bind.v1" -> {if(seenInput||bindings.putIfAbsent(UUID.fromString(f.get(0)),f.get(3))!=null||tx.events().size()!=1)throw new AssertionError("binding not unique before initial facts");}
      case "room.input.v1" -> {seenInput=true;var section=UUID.fromString(f.get(0));if(!Objects.equals(bindings.get(section),f.get(3)))throw new AssertionError("fact not bound to exact durable review");facts.computeIfAbsent(section,x->new ArrayList<>()).add(f.get(5)+":"+f.get(7));}
      case "cash.earn.v1" -> {var room=UUID.fromString(f.get(0));if(!room.equals(a)&&!room.equals(b))throw new AssertionError("foreign office");(room.equals(a)?incomeA:incomeB).add(f.get(12)+":"+f.get(11));}
      case "cash.pending.v1" -> pending++;
      default -> {}
    }
  }}
  var expectedA=List.of("1000:UNKNOWN","2000:QUALIFIED","3000:UNKNOWN");var expectedB=List.of("1000:QUALIFIED","2000:QUALIFIED","3000:QUALIFIED");
  if(bindings.size()!=2||!incomeA.equals(expectedA)||!incomeB.equals(expectedB)||pending!=2||facts.size()!=2||!facts.get(aSection).equals(List.of("1101:FUNCTIONAL"))||!facts.get(bSection).equals(List.of("11:FUNCTIONAL")))throw new AssertionError("A="+incomeA+" B="+incomeB+" pending="+pending+" facts="+facts);
  try(var r=new SimulationRoot(new FileJournal(file))){
    if(r.roomInputs.boundProfiles().size()!=2||r.roomInputs.retainedFacts()!=2||r.world.inputWatchMetrics().scopes()!=0||r.cash.source(new SourceKey(a,1)).orElseThrow().earned()!=1000||r.cash.source(new SourceKey(b,1)).orElseThrow().earned()!=3000||r.cash.pending(new PendingKey(new SourceKey(a,1),0)).isEmpty()||r.cash.pending(new PendingKey(new SourceKey(a,1),2)).isEmpty()||r.calendar.state().orElseThrow().cursor()!=3000)throw new AssertionError("replay projection");
  }
  System.out.println("PROFILE_RESTART_JOURNAL_AUDIT_PASS A="+incomeA+" B="+incomeB+" facts="+facts+" bindings="+bindings.size()+"; replay=1000/3000; pending=2; no session witnesses");
 }
}
