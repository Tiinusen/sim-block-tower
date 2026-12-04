package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import java.nio.file.*;
import java.util.*;
/** Independent replay + original event comparison, API-doubles journal, not physical evidence. */
public final class ProducerLifecycleJournalAudit {
 public static void main(String[] args)throws Exception{
  var file=Path.of(args[0]);var a=new UUID(0x5342544b33L,105);var b=new UUID(0x5342544b33L,205);
  var ar=new ArrayList<String>();var br=new ArrayList<String>();var ai=new ArrayList<String>();var bi=new ArrayList<String>();int pending=0;
  try(var store=new FileJournal(file)){for(var tx:store.readAll())for(var e:tx.events()){
    var f=e.fields();if(e.kind().equals("cash.earn.v1")){var room=UUID.fromString(f.getFirst());if(!room.equals(a)&&!room.equals(b))throw new AssertionError("foreign rent source");(room.equals(a)?ar:br).add(f.get(12)+":"+f.get(11));}
    if(e.kind().equals("room.input.v1")){var room=UUID.fromString(f.get(1));if(!room.equals(a)&&!room.equals(b))throw new AssertionError("foreign input");(room.equals(a)?ai:bi).add(f.get(5)+":"+f.get(7));}
    if(e.kind().equals("cash.pending.v1"))pending++;
  }}
  var ea=List.of("1000:UNKNOWN","2000:QUALIFIED","3000:UNKNOWN");var eb=List.of("1000:QUALIFIED","2000:QUALIFIED","3000:QUALIFIED");
  if(!ar.equals(ea)||!br.equals(eb)||!ai.equals(List.of("1100:FUNCTIONAL"))||!bi.equals(List.of("1000:FUNCTIONAL"))||pending!=2)throw new AssertionError(ar+" / "+br+" / "+ai+" / "+bi+" / pending="+pending);
  try(var root=new SimulationRoot(new FileJournal(file))){var ka=new SourceKey(a,1);var kb=new SourceKey(b,1);
    if(root.cash.source(ka).orElseThrow().earned()!=1000||root.cash.source(kb).orElseThrow().earned()!=3000||root.calendar.state().orElseThrow().cursor()!=3201||root.roomInputs.retainedFacts()!=2||root.world.inputWatchMetrics().scopes()!=0||root.cash.pending(new PendingKey(ka,0)).isEmpty()||root.cash.pending(new PendingKey(ka,2)).isEmpty())throw new AssertionError("replayed projection");}
  System.out.println("PRODUCER_LIFECYCLE_JOURNAL_AUDIT_PASS A="+ar+"; B="+br+"; A_inputs="+ai+"; B_inputs="+bi+"; replay=1000/3000; pending=2; no session witness");
 }
}
