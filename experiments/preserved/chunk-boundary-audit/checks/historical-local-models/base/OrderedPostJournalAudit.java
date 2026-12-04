package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import java.nio.file.*;
import java.util.*;
public final class OrderedPostJournalAudit {
 public static void main(String[] args)throws Exception{
  var file=Path.of(args[0]);var expected=List.of("input:1000:BLOCKED","rent:1000:NOT_OPERATING","input:1500:FUNCTIONAL","rent:2000:QUALIFIED");var actual=new ArrayList<String>();
  try(var store=new FileJournal(file)){for(var tx:store.readAll())for(var e:tx.events()){
    if(e.kind().equals("room.input.v1"))actual.add("input:"+e.fields().get(5)+":"+e.fields().get(7));
    if(e.kind().equals("cash.earn.v1"))actual.add("rent:"+e.fields().get(12)+":"+e.fields().get(11));
    if(e.kind().equals("cash.pending.v1"))throw new AssertionError("unexpected pending");
  }}
  if(!actual.equals(expected))throw new AssertionError(actual);
  try(var root=new SimulationRoot(new FileJournal(file))){var key=new SourceKey(new UUID(0x5342544b33L,105),1);if(root.cash.source(key).orElseThrow().earned()!=1000||root.calendar.state().orElseThrow().cursor()!=2000||root.roomInputs.retainedFacts()!=1||root.world.inputWatchMetrics().scopes()!=0)throw new AssertionError("replayed projection");}
  System.out.println("ORDERED_POST_JOURNAL_AUDIT_PASS "+actual+"; replay=1000; no session witness");
 }
}
