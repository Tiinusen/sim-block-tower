package com.simblocktower.foundation;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;
/** Independent raw event review and replay, not a physical test. */
public final class LiveProfileAttachmentJournalAudit {
 public static void main(String[] args)throws Exception{
  var file=Path.of(args[0]);var a=new UUID(0x5342544b33L,105);var b=new UUID(0x5342544b33L,205);var aSection=new UUID(0x5342544b33L,104);var bSection=new UUID(0x5342544b33L,204);
  var bindings=new HashMap<UUID,String>();var incomeA=new ArrayList<String>();var incomeB=new ArrayList<String>();var facts=new HashMap<UUID,List<String>>();int pending=0,suspensions=0,reviews=0;
  try(var store=new FileJournal(file)){for(var tx:store.readAll())for(var e:tx.events()){
    var f=e.fields();switch(e.kind()){
      case "room.input.bind.v1" -> {if(bindings.putIfAbsent(UUID.fromString(f.get(0)),f.get(3))!=null||tx.events().size()!=1)throw new AssertionError("duplicate bind");}
      case "room.input.suspend.v1" -> {if(tx.events().size()!=1||!f.getFirst().equals(aSection.toString())||!f.get(4).equals("2")||!f.get(5).equals("false")||!Objects.equals(bindings.remove(aSection),f.get(3)))throw new AssertionError("wrong suspension");suspensions++;}
      case "room.input.review.v1" -> {if(tx.events().size()!=1||!f.getFirst().equals("3")||!f.get(1).equals(aSection.toString())||bindings.putIfAbsent(aSection,f.get(4))!=null)throw new AssertionError("wrong review");reviews++;}
      case "room.input.v1" -> {var section=UUID.fromString(f.get(0));if(!Objects.equals(bindings.get(section),f.get(3)))throw new AssertionError("fact not bound to active exact review");facts.computeIfAbsent(section,x->new ArrayList<>()).add(f.get(5)+":"+f.get(7));}
      case "cash.earn.v1" -> {var room=UUID.fromString(f.get(0));if(!room.equals(a)&&!room.equals(b))throw new AssertionError("foreign office");(room.equals(a)?incomeA:incomeB).add(f.get(12)+":"+f.get(11));}
      case "cash.pending.v1" -> pending++;
      default -> {}
    }
  }}
  var expectedA=List.of("1000:QUALIFIED","2000:QUALIFIED","3000:QUALIFIED");var expectedB=List.of("1000:QUALIFIED","2000:UNKNOWN","3000:QUALIFIED");
  if(bindings.size()!=2||suspensions!=1||reviews!=1||!incomeA.equals(expectedA)||!incomeB.equals(expectedB)||pending!=1||facts.size()!=2||facts.get(aSection).size()!=2)throw new AssertionError("A="+incomeA+" B="+incomeB+" pending="+pending+" facts="+facts);
  try(var r=new SimulationRoot(new FileJournal(file))){
    if(r.roomInputs.boundProfiles().size()!=2||r.roomInputs.retainedFacts()!=2||r.roomInputs.profileState(aSection).orElseThrow().generation()!=3||r.roomInputs.profileState(bSection).orElseThrow().generation()!=1||r.world.inputWatchMetrics().scopes()!=0||r.cash.source(new SourceKey(a,1)).orElseThrow().earned()!=3000||r.cash.source(new SourceKey(b,1)).orElseThrow().earned()!=2000||r.cash.pending(new PendingKey(new SourceKey(b,1),1)).isEmpty()||r.cash.pending(new PendingKey(new SourceKey(a,1),1)).isPresent())throw new AssertionError("replay projection");
  }
  System.out.println("LIVE_PROFILE_ATTACHMENT_JOURNAL_AUDIT_PASS A="+incomeA+" B="+incomeB+" facts="+facts+"; one suspend/review; replay=3000/2000; pending=1; no session witnesses");
 }
}
